# Aether 3.3 bug-fix review

- #3: missing/incompatible inference libraries are handled as a local-only error; verify availability on supported ABI and missing-library fallback on device.
- #5: an Undo snackbar is tied to the observed completed turn after checkpoint refresh, never to old turns.
- #6: suppress successful ordinary completion notifications only for the currently resumed visible chat; keep errors, background notifications, approvals and special results.
- #7: new checkpoints use exact bytes with integrity/scope checks. Ambiguous legacy snapshots and unverifiable/nonempty directory changes fail closed; full recursive restore is not claimed. An I/O failure during rewind may still cause partial restoration and leaves failed checkpoints available.
- #10: select stable releases and stable APK assets, snooze dismissed version for 24 hours, and support skipping a version. Manual checks remain available.
- Preserve previously chosen approval modes and prevent the agent from loosening them. Keep tips opt-in and disabled experiments hidden.
- CI: review exact EN/RU-only extension keys as Android fallback rather than pretending those strings are translated. Other existing translations must remain complete; 476 extension strings still use English fallback across non-Russian locales.

Static source diff and XML/key coverage checks passed locally; Android/JVM CI and on-device regression checks are required before declaring the bugs resolved. This is a code-review branch only, not a published APK release. No change to install privileges, release metadata, or signing.
