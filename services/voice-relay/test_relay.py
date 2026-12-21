import io
import json
import sqlite3
import tempfile
import unittest
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from relay import DAY, MAX_BYTES, ProviderError, Quota, make_app

MP4 = b"\x00\x00\x00\x18ftypM4A \x00\x00\x00\x00m4a "
SALT = b"test-only-do-not-use-for-real-salt" * 2


class VoiceTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / "quota.sqlite"
        self.now = DAY + 10
        self.q = Quota(self.path, SALT, per_ip=2, total=4, burst=2, clock=lambda: self.now)
        self.seen = []
        def transcribe(audio, mime):
            self.seen.append((audio, mime))
            return "привет"
        self.app = make_app(self.q, transcribe, "192.0.2.10")

    def req(self, app=None, body=MP4, **override):
        app = app or self.app
        info = {}
        env = {"REMOTE_ADDR": "198.51.100.10", "PATH_INFO": "/v1/voice/transcribe",
               "REQUEST_METHOD": "POST", "CONTENT_TYPE": "audio/mp4",
               "CONTENT_LENGTH": str(len(body)), "wsgi.input": io.BytesIO(body)}
        env.update(override)
        def start(status, headers):
            info.update(status=int(status[:3]), headers=dict(headers))
        raw = b"".join(app(env, start))
        return info["status"], json.loads(raw), info["headers"]

    def test_transcription_and_nostore(self):
        status, result, headers = self.req()
        self.assertEqual(status, 200)
        self.assertEqual(result, {"text": "привет"})
        self.assertEqual(headers["Cache-Control"], "no-store")
        self.assertEqual(self.seen, [(MP4, "audio/mp4")])

    def test_daily_ip_and_utc_reset(self):
        self.assertEqual(self.req()[0], 200)
        self.assertEqual(self.req()[0], 200)
        self.now += 60
        status, _, headers = self.req()
        self.assertEqual(status, 429)
        self.assertGreater(int(headers["Retry-After"]), 60)
        self.now = 2 * DAY
        self.assertEqual(self.req()[0], 200)

    def test_service_cap_and_ipv6_prefix(self):
        for ip in ("2001:db8:3::1", "2001:db8:3::2"):
            self.assertEqual(self.req(REMOTE_ADDR=ip)[0], 200)
        self.assertEqual(self.req(REMOTE_ADDR="2001:db8:3::ffff")[0], 429)
        for ip in ("198.51.100.1", "198.51.100.2"):
            self.assertEqual(self.req(REMOTE_ADDR=ip)[0], 200)
        self.assertEqual(self.req(REMOTE_ADDR="198.51.100.3")[0], 429)

    def test_proxy_and_no_ip_spoof(self):
        for _ in range(2):
            self.assertEqual(self.req(HTTP_X_AETHER_CLIENT_IP="198.51.100.8")[0], 200)
        self.assertEqual(self.req(HTTP_X_AETHER_CLIENT_IP="198.51.100.99")[0], 429)
        self.assertEqual(self.req(REMOTE_ADDR="192.0.2.10", HTTP_X_AETHER_CLIENT_IP="198.51.100.9")[0], 200)
        self.assertEqual(self.req(REMOTE_ADDR="192.0.2.10", HTTP_X_AETHER_CLIENT_IP="198.51.100.8,198.51.100.9")[0], 400)

    def test_bad_request_not_sent(self):
        cases = [(405, {"REQUEST_METHOD":"GET"}),
                 (404, {"QUERY_STRING":"url=https://example.invalid"}),
                 (411, {"CONTENT_LENGTH":""}),
                 (413, {"CONTENT_LENGTH":str(MAX_BYTES + 1)}),
                 (415, {"CONTENT_TYPE":"application/json"}),
                 (400, {"CONTENT_LENGTH":str(len(MP4)+1)})]
        for expected, args in cases:
            with self.subTest(args=args):
                self.assertEqual(self.req(**args)[0], expected)
        self.assertEqual(self.seen, [])

    def test_provider_429_does_not_expose_details(self):
        def limited(*_):
            raise ProviderError(429, 17)
        stat, body, headers = self.req(app=make_app(self.q, limited))
        self.assertEqual((stat, body, headers["Retry-After"]), (429, {"error":"transcription_unavailable"}, "17"))

    def test_atomic_quota_and_no_raw_ip_persisted(self):
        ip = "203.0.113.44"
        with ThreadPoolExecutor(max_workers=6) as workers:
            results = list(workers.map(self.q.take, [ip] * 20))
        self.assertEqual(results.count(0), 2)
        with sqlite3.connect(self.path) as db:
            self.assertNotIn(ip, repr(db.execute("SELECT * FROM quota").fetchall()))

    def test_service_burst_resets_next_minute(self):
        q = Quota(self.path, SALT, per_ip=5, total=20, burst=5, total_burst=1, clock=lambda:self.now)
        self.assertEqual(q.take("198.51.100.2"), 0)
        self.assertEqual(q.take("198.51.100.3"), 50)
        self.now += 50
        self.assertEqual(q.take("198.51.100.3"), 0)


if __name__ == "__main__":
    unittest.main()
