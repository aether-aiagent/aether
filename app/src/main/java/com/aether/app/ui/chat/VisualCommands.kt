package com.aether.app.ui.chat

/** Explicit presentation requests, not extra model permissions. */
object VisualCommands {
    private val instructions = mapOf(
        "/svg" to "Create a polished, scalable static SVG using a complete aether-svg fenced block. Include viewBox, labels and theme-aware styling. Render it inline, not just as source.",
        "/design" to "Create a mobile-first Android UI concept as a self-contained aether-html visual, with a realistic phone frame, status bar, navigation and working local interactions where relevant. Include light/dark or screen switching only if useful. This is a design preview, not a built APK.",
        "/interactive" to "Create a working, self-contained interactive aether-html preview, with accessible controls, local state and immediate results. Use the existing Aether theme tokens and no external network or native APIs.",
        "/diagram" to "Explain the requested system with a clear aether-svg diagram with labelled nodes, readable arrows and a viewBox. Add a short explanation if useful.",
        "/code" to "Solve the programming request directly. Use available reference tools when useful, provide complete runnable code or a focused patch, and distinguish reasoned examples from actually executed tests. For real project edits or builds, offer the Agent workflow.",
        "/research" to "Research the question using the available web, page-reading or GitHub tools as relevant. Verify sources, compare evidence and provide links. Respect the current tool and search settings.",
        "/fix" to "Diagnose the reported bug. Inspect relevant evidence and tools, reproduce when possible, make a minimal correction if workspace tools are available, and verify. In conversation-only mode provide an actionable patch without claiming execution.",
        "/tests" to "Identify normal, edge and failure cases. Add and run relevant regression tests when workspace tools are available; otherwise provide executable test examples. Report actual results and blockers.",
        "/refactor" to "Improve structure while preserving behavior. Inspect callers and tests, make incremental changes and verify them if workspace tools are available. In chat provide a concrete refactoring example.",
        "/chart" to "Create an appropriate interactive native aether-ui chart or a self-contained aether-html chart. Use supplied or verified data only; clearly label illustrative data. Include units and readable labels."
    )
    fun instruction(command: String): String? = instructions[command.lowercase()] ?: CodingWorkflows.instruction(command)
    fun defaultRequest(command: String): String = if (CodingWorkflows.instruction(command) != null)
        "Use the current project or the code supplied in this chat; do not assume files or execution access. Follow the workflow and report actual findings."
    else "Choose a useful example."
}
