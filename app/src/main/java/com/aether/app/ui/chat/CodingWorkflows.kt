package com.aether.app.ui.chat

import com.aether.app.R

/** One catalog for prompt expansion, slash suggestions and the composer command palette. */
internal object CodingWorkflows {
    data class Entry(val command: String, val title: Int, val hint: Int, val instruction: String)
    val entries = listOf(
        Entry("/build", R.string.studio_wf_build, R.string.studio_wf_build_hint, "Detect the real project build entry point, inspect relevant prerequisites, run the smallest useful build or typecheck, diagnose failures and verify fixes. Do not invent a successful build or an APK. In ordinary chat, provide commands and explain that they were not run."),
        Entry("/debug", R.string.studio_wf_debug, R.string.studio_wf_debug_hint, "Reproduce the exact failure, inspect logs and relevant callers, isolate the cause, make a minimal correction and rerun the failing check. If execution is unavailable, give a specific diagnostic procedure."),
        Entry("/audit", R.string.studio_wf_audit, R.string.studio_wf_audit_hint, "Inspect architecture, changed files, tests, error handling, accessibility and performance. Prioritize concrete findings with file locations, impact and reproducible evidence. Make no changes unless the user asks."),
        Entry("/perf", R.string.studio_wf_perf, R.string.studio_wf_perf_hint, "Identify bottlenecks from actual traces or code, propose measurable changes, implement requested optimizations and compare before/after when measurement is available. Label estimates and do not claim unmeasured speedups."),
        Entry("/architecture", R.string.studio_wf_architecture, R.string.studio_wf_architecture_hint, "Map project boundaries, dependencies, state flow and API contracts. Produce a concise implementation plan and a useful diagram if appropriate. Implement only if asked."),
        Entry("/ui", R.string.studio_wf_ui, R.string.studio_wf_ui_hint, "Inspect the existing UI stack, implement the requested responsive accessible UI with dark/light states and keyboard handling, then run relevant checks. In chat, provide runnable code or an inline preview."),
        Entry("/api", R.string.studio_wf_api, R.string.studio_wf_api_hint, "Inspect existing client and server contracts. Implement typed requests, timeouts, error handling, retries for safe operations and secret-safe configuration. Verify with mocks or the authorized endpoint."),
        Entry("/deps", R.string.studio_wf_deps, R.string.studio_wf_deps_hint, "Inspect lockfiles and package manifests, detect incompatible or obsolete dependencies using available evidence. Prefer minimal compatible updates, explain migrations and rerun relevant tests. Do not blindly upgrade everything."),
        Entry("/docs", R.string.studio_wf_docs, R.string.studio_wf_docs_hint, "Read the actual project and write accurate setup, usage, build and troubleshooting instructions with verified commands and limitations."),
        Entry("/gitcheck", R.string.studio_wf_gitcheck, R.string.studio_wf_gitcheck_hint, "Inspect the working tree and relevant diffs, summarize changes, identify regressions and propose tests. Do not commit, push or discard user work unless explicitly requested."),
        Entry("/android", R.string.studio_wf_android, R.string.studio_wf_android_hint, "Inspect Gradle modules, manifest, SDK and ABI requirements, signing configuration and existing build scripts. Implement the requested Android work, run available checks, and report APK path and signature verification only if they exist. Never expose signing credentials."),
        Entry("/testplan", R.string.studio_wf_testplan, R.string.studio_wf_testplan_hint, "Derive regression tests from requirements and recent changes, cover boundary and failure cases, and prioritize fast tests before expensive integration checks. Run only available tests when requested."),
        Entry("/explain", R.string.studio_wf_explain, R.string.studio_wf_explain_hint, "Trace the selected code and callers, explain data flow, invariants, tradeoffs and edge cases with precise references. Avoid editing unless requested."),
        Entry("/migrate", R.string.studio_wf_migrate, R.string.studio_wf_migrate_hint, "Inspect current versions and compatibility, plan a reversible incremental migration, preserve data and public behavior, and verify each requested step."),
        Entry("/release", R.string.studio_wf_release, R.string.studio_wf_release_hint, "Inspect version, changelog, tests, packaging and signing requirements. Prepare local release artifacts if requested and possible. Do not publish remotely or expose credentials without explicit authorization."),
        Entry("/accessibility", R.string.studio_wf_accessibility, R.string.studio_wf_accessibility_hint, "Inspect touch targets, contrast, content descriptions, navigation, font scaling and keyboard/IME behavior. Fix requested issues and distinguish static review from device testing.")
    )
    private val byCommand = entries.associateBy { it.command }
    fun instruction(command: String): String? = byCommand[command.trim().lowercase(java.util.Locale.ROOT)]?.instruction

    /** Switching workflows preserves the user text without nesting old commands. */
    fun prefill(command: String, draft: String): String {
        require(instruction(command) != null)
        val text = draft.trim()
        val first = text.takeWhile { !it.isWhitespace() }
        val argument = if (instruction(first) != null) text.drop(first.length).trimStart() else text
        return "$command $argument"
    }
}
