package com.aether.app.agent

import com.aether.app.llm.ModelEntry
import com.aether.app.llm.ProviderConfig
import com.aether.app.llm.RequestOptions
import com.aether.app.tools.SecretRedactor

/** A target explicitly chosen in the call UI; never parsed from model-generated text. */
data class LiveDelegateTarget(
    val providerId: String,
    val modelId: String,
    val effort: ThinkingLevel? = null,
    val customEffort: String? = null,
)

data class LiveDelegateEffortOption(
    val label: String,
    val effort: ThinkingLevel? = null,
    val customEffort: String? = null,
) {
    fun matches(target: LiveDelegateTarget): Boolean =
        effort == target.effort && customEffort?.let(CustomReasoning::wire) == target.customEffort?.let(CustomReasoning::wire)
}

/** Distinguishes a stoppable voice relay from a normal same-chat subagent. */
fun SubagentRun.isLiveDelegate(): Boolean = call.name == LiveDelegatePolicy.CALL

enum class LiveDelegateError {
    INVALID_BRIEF, SESSION_UNAVAILABLE, DISABLED, BUSY, PROVIDER_UNAVAILABLE,
    MODEL_UNAVAILABLE, EFFORT_UNSUPPORTED, AUTH_REQUIRED, UNAVAILABLE,
}

sealed interface LiveDelegateStart {
    data class Started(val id: String) : LiveDelegateStart
    data class Rejected(val reason: LiveDelegateError) : LiveDelegateStart
}

/** An empty list means that there is no explicit effort to configure. */
fun liveDelegateEffortOptions(
    config: ProviderConfig,
    entry: ModelEntry? = null,
    custom: CustomReasoningConfig? = null,
): List<LiveDelegateEffortOption> {
    val resolved = CustomReasoning.resolve(config, ThinkingLevel.OFF, 4_096, entry, custom, null)
    return resolved.customConfig?.levels?.distinctBy(CustomReasoning::wire)?.map {
        LiveDelegateEffortOption(CustomReasoning.label(it), customEffort = it)
    } ?: resolved.spec.levels.distinct().map {
        val label = if (resolved.spec.style == ThinkingSpecs.Style.TOGGLE && it != ThinkingLevel.OFF) "On" else it.label
        LiveDelegateEffortOption(label, effort = it)
    }
}

internal object LiveDelegatePolicy {
    const val CALL = "live_delegate"
    const val MAX_BRIEF_CHARS = 6_000
    const val MAX_RESULT_CHARS = 12_000
    const val TIMEOUT_MS = 180_000L
    // A relay sends the text the user reviewed, not a silently transformed brief.
    // Refuse recognizable credentials instead of propagating them automatically.
    fun approvedBrief(raw: String): String? = raw.trim().takeIf {
        it.isNotEmpty() && it.length <= MAX_BRIEF_CHARS &&
            it.none { c -> c.isISOControl() && c !in "\t\r\n" } && SecretRedactor.redact(it) == it &&
            !Regex("""\bsk-ak-[A-Za-z0-9_-]{16,}""").containsMatchIn(it)
    }

    fun options(config: ProviderConfig, entry: ModelEntry?, custom: CustomReasoningConfig?, target: LiveDelegateTarget): RequestOptions? {
        if (target.effort != null || target.customEffort != null) {
            if (liveDelegateEffortOptions(config, entry, custom).none { it.matches(target) }) return null
        }
        val key = CustomReasoning.key(config)
        val spec = ThinkingSpecs.forProvider(config, entry)
        return RequestOptions(
            maxOutputTokens = 4_096,
            thinking = target.effort ?: spec.defaultLevel ?: ThinkingLevel.OFF,
            modelCatalogs = if (entry == null) emptyMap() else mapOf(config.id to listOf(entry)),
            customReasoning = if (custom == null) emptyMap() else mapOf(key to custom),
            customThinkingLevels = target.customEffort?.let { mapOf(key to it) }.orEmpty(),
        )
    }

    val prompt =
        "You are a text-only specialist called from Aether's voice session. Answer the given task in the user's language. " +
            "You have no tools, files, internet search, prior messages, or other agents. Never claim to have inspected " +
            "something outside the given brief, run commands, or taken an action. If details are missing, say what is needed."
}
