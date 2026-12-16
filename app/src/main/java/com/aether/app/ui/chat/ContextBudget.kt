package com.aether.app.ui.chat

/** Remaining input space is not a guarantee of generated output capacity. */
internal class ContextBudget(limit: Long, estimate: Int?, lastInput: Long) {
    val capacity = limit.coerceAtLeast(1L)
    val estimated = estimate != null && estimate >= 0
    val used = if (estimated) requireNotNull(estimate).toLong() else lastInput.takeIf { it > 0 }
    val remaining = used?.let { (capacity - it).coerceAtLeast(0L) }
    val excess = used?.let { (it - capacity).coerceAtLeast(0L) }
    val fraction = used?.let { (it.toFloat() / capacity).coerceIn(0f, 1f) } ?: 0f
}
