# Aether Liquid Glass preview

Android Jetpack Compose implementation, not a mockup. Uses existing backdrop and device API guards (liquid on API 33+, frosted on 31–32, opaque fallback on older devices). Existing preferences are respected. Settings > Appearance can disable glass. Code and prose render received chunks without artificial word pacing; long live code previews show newest lines. Cache diagnostics moved to response details. The phone dock switches real Chat and Code sections. Agent task progress is computed from actual todo states, with a bounded expandable list. Settings tiles link to real pages.

## SSH full-server scope
Create an SSH workspace, authenticate, verify the host fingerprint, then select Whole server / and explicitly acknowledge the wider scope. An existing SSH workspace keeps its selected scope; create a new workspace to change it. With an account authorized for root access, /root and other directories are accessible within remote OS permissions. File-tool paths relative to / are supported, e.g. root/project; shell cwd may be absolute. No local Android root fallback. Preserve command approvals, destructive-command policy, memory limits, transfer limits, and host-key verification. Long commands use existing background jobs. Do not scan or modify unrelated system files. New SSH labels have Russian and English fallback.

No new APK or device verification yet. Preserve previous release and signing key.
