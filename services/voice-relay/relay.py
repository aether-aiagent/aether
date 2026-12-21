"""Aether cloud speech relay; WSGI, single deployment and persistent SQLite quotas."""
import hashlib
import hmac
import ipaddress
import json
import os
import secrets
import sqlite3
import time
import urllib.error
import urllib.request

MAX_BYTES = 2 * 1024 * 1024
UPSTREAM = "https://api.groq.com/openai/v1/audio/transcriptions"
MODEL = "whisper-large-v3-turbo"
MEDIA = {"audio/mp4": "turn.m4a", "audio/wav": "turn.wav"}
DAY = 86_400


class RejectRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class ProviderError(Exception):
    def __init__(self, status=502, retry=0):
        self.status = status
        self.retry = retry


class Quota:
    def __init__(self, path, salt, per_ip=1000, total=100, burst=10, total_burst=10, clock=time.time):
        if not isinstance(salt, bytes) or len(salt) < 32:
            raise ValueError("At least 32 bytes of private quota salt are required")
        if not 1 <= per_ip <= 1000 or not 1 <= total <= 100_000 or not 1 <= burst <= 60 or not 1 <= total_burst <= 500:
            raise ValueError("Invalid voice relay quotas")
        self.path, self.salt, self.clock = path, salt, clock
        self.per_ip, self.total, self.burst, self.total_burst = per_ip, total, burst, total_burst
        with sqlite3.connect(path, timeout=2) as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.execute("CREATE TABLE IF NOT EXISTS quota ("
                       "kind TEXT, window INTEGER, bucket TEXT, n INTEGER NOT NULL,"
                       "PRIMARY KEY(kind,window,bucket))")

    def take(self, ip):
        now = int(self.clock())
        day, minute = now // DAY, now // 60
        address = ipaddress.ip_address(ip)
        if isinstance(address, ipaddress.IPv6Address) and address.ipv4_mapped:
            address = address.ipv4_mapped
        # Group rotating IPv6 privacy addresses by /64 for rate limiting.
        scope = str(ipaddress.ip_network((address, 64), strict=False)) if address.version == 6 else str(address)
        mark = hmac.new(self.salt, f"{day}:{scope}".encode("ascii"), hashlib.sha256).hexdigest()
        buckets = (
            ("daily-ip", day, mark, self.per_ip, DAY - now % DAY),
            ("daily-service", day, "-", self.total, DAY - now % DAY),
            ("minute-ip", minute, mark, self.burst, 60 - now % 60),
            ("minute-service", minute, "-", self.total_burst, 60 - now % 60),
        )
        with sqlite3.connect(self.path, timeout=2) as db:
            db.execute("BEGIN IMMEDIATE")
            db.execute("DELETE FROM quota WHERE (kind LIKE 'minute-%' AND window < ?) OR (kind LIKE 'daily-%' AND window < ?)",
                       (minute, day))
            for kind, window, bucket, limit, retry in buckets:
                row = db.execute("SELECT n FROM quota WHERE kind=? AND window=? AND bucket=?",
                                 (kind, window, bucket)).fetchone()
                if row and row[0] >= limit:
                    return retry
            for kind, window, bucket, _, _ in buckets:
                db.execute("INSERT INTO quota VALUES(?,?,?,1) ON CONFLICT DO UPDATE SET n=n+1",
                           (kind, window, bucket))
        return 0


def groq_transcriber(key):
    if not key or any(c in key for c in "\r\n"):
        raise ValueError("Set the server-side GROQ_API_KEY")
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), RejectRedirects())

    def transcribe(audio, mime):
        boundary = secrets.token_hex(24)
        body = (
            f'--{boundary}\r\nContent-Disposition: form-data; name="model"\r\n\r\n{MODEL}\r\n'
            f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{MEDIA[mime]}"\r\n'
            f'Content-Type: {mime}\r\n\r\n'
        ).encode("ascii") + audio + f"\r\n--{boundary}--\r\n".encode("ascii")
        request = urllib.request.Request(UPSTREAM, data=body, method="POST", headers={
            "Authorization": f"Bearer {key}",
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "Accept": "application/json",
        })
        try:
            with opener.open(request, timeout=12) as response:
                data = response.read(64 * 1024 + 1)
            if len(data) > 64 * 1024:
                raise ProviderError()
            parsed = json.loads(data)
            if not isinstance(parsed, dict) or not isinstance(parsed.get("text"), str):
                raise ProviderError()
            return parsed["text"].strip()[:4096]
        except urllib.error.HTTPError as exc:
            if exc.code == 429:
                raw = exc.headers.get("Retry-After", "")
                secs = int(raw) if raw.isascii() and raw.isdigit() and len(raw) < 7 else 60
                raise ProviderError(429, min(86_400, max(1, secs))) from None
            raise ProviderError() from None
        except (OSError, ValueError):
            raise ProviderError() from None
    return transcribe


def make_app(quota, transcribe, trusted_proxy=None):
    proxy = ipaddress.ip_address(trusted_proxy) if trusted_proxy else None

    def answer(start, status, payload, retry=0):
        reasons = {200:"OK", 400:"Bad Request", 404:"Not Found", 405:"Method Not Allowed",
                   411:"Length Required", 413:"Payload Too Large", 415:"Unsupported Media Type",
                   429:"Too Many Requests", 502:"Bad Gateway", 503:"Service Unavailable"}
        response = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers = [("Content-Type", "application/json; charset=utf-8"),
                   ("Content-Length", str(len(response))), ("Cache-Control", "no-store"),
                   ("X-Content-Type-Options", "nosniff")]
        if retry:
            headers.append(("Retry-After", str(retry)))
        if status == 405:
            headers.append(("Allow", "POST"))
        start(f"{status} {reasons[status]}", headers)
        return [response]

    def app(env, start):
        def fail(status, code, retry=0):
            return answer(start, status, {"error": code}, retry)

        if env.get("PATH_INFO") != "/v1/voice/transcribe" or env.get("QUERY_STRING"):
            return fail(404, "not_found")
        if env.get("REQUEST_METHOD") != "POST":
            return fail(405, "method")
        mime = env.get("CONTENT_TYPE", "").strip().lower()
        if mime not in MEDIA or env.get("HTTP_CONTENT_ENCODING"):
            return fail(415, "audio_format")
        length = env.get("CONTENT_LENGTH", "")
        if not length or not length.isascii() or not length.isdecimal() or len(length) > 9:
            return fail(411, "length_required")
        n = int(length)
        if n > MAX_BYTES:
            return fail(413, "audio_too_large")
        if n < 12:
            return fail(400, "audio_invalid")
        try:
            peer = ipaddress.ip_address(env.get("REMOTE_ADDR", ""))
            # Only the explicitly trusted peer is permitted to set the real IP.
            # Its HTTPS reverse proxy must overwrite, not append, this header.
            ip = str(ipaddress.ip_address(env.get("HTTP_X_AETHER_CLIENT_IP", ""))) if peer == proxy else str(peer)
        except ValueError:
            return fail(400, "client_address")
        try:
            retry = quota.take(ip)
        except sqlite3.Error:
            return fail(503, "quota_unavailable", 5)
        if retry:
            return fail(429, "retry_later", retry)
        try:
            audio = env["wsgi.input"].read(n)
        except (OSError, ValueError):
            return fail(400, "audio_invalid")
        if len(audio) != n:
            return fail(400, "audio_incomplete")
        magic_ok = (audio[4:8] == b"ftyp") if mime == "audio/mp4" else (audio[:4] == b"RIFF" and audio[8:12] == b"WAVE")
        if not magic_ok:
            return fail(400, "audio_invalid")
        try:
            text = transcribe(audio, mime)
        except ProviderError as exc:
            return fail(exc.status, "transcription_unavailable", exc.retry)
        return answer(start, 200, {"text": text})

    return app


def from_environment():
    key = os.environ["GROQ_API_KEY"]
    salt = bytes.fromhex(os.environ["AETHER_VOICE_IP_SALT"])
    quota = Quota(os.environ["AETHER_VOICE_DB"], salt,
                  per_ip=int(os.environ.get("AETHER_VOICE_DAILY_PER_IP", "1000")),
                  total=int(os.environ.get("AETHER_VOICE_DAILY_TOTAL", "100")),
                  burst=int(os.environ.get("AETHER_VOICE_PER_MINUTE_PER_IP", "10")),
                  total_burst=int(os.environ.get("AETHER_VOICE_PER_MINUTE_TOTAL", "10")))
    return make_app(quota, groq_transcriber(key), os.environ.get("AETHER_VOICE_TRUSTED_PROXY"))
