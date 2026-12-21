package com.aether.app.ui.chat.components

import com.aether.app.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aether.app.agent.CheckStatus
import com.aether.app.agent.VerificationCheck
import com.aether.app.ui.theme.defaultEffectsSpec
import com.aether.app.ui.theme.expressiveSpatialSpec
import com.aether.app.ui.theme.fastEffectsSpec

private fun CheckStatus.work(): WorkState = when (this) {
    CheckStatus.PASSED -> WorkState.Done
    CheckStatus.FAILED -> WorkState.Failed
    CheckStatus.UNKNOWN -> WorkState.Idle
    CheckStatus.STALE -> WorkState.Waiting
}

/** Build, test and lint receipt; each recorded command opens as its own terminal panel. */
@Composable
internal fun VerificationCard(
    checks: List<VerificationCheck>,
    onPrepare: ((String) -> Unit)? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(checks) { mutableStateOf(false) }
    val failed = checks.count { it.status == CheckStatus.FAILED }
    val count = checks.count { it.status == CheckStatus.PASSED }
    val passed = checks.isNotEmpty() && count == checks.size
    val staleCount = checks.count { it.status == CheckStatus.STALE }
    val unknown = checks.count { it.status == CheckStatus.UNKNOWN }
    val stale = staleCount > 0
    val state = when {
        failed > 0 -> WorkState.Failed
        passed -> WorkState.Done
        stale -> WorkState.Waiting
        else -> WorkState.Idle
    }
    val label = { status: CheckStatus ->
        when (status) {
            CheckStatus.PASSED -> uiContext.getString(R.string.ui_passed)
            CheckStatus.FAILED -> uiContext.getString(R.string.ui_failed_64)
            CheckStatus.UNKNOWN -> uiContext.getString(R.string.ui_unconfirmed)
            CheckStatus.STALE -> uiContext.getString(R.string.ui_recheck_needed)
        }
    }
    CodeCard(
        onClick = { expanded = !expanded },
        expanded = expanded,
        accent = state.takeIf { it == WorkState.Failed || it == WorkState.Waiting },
        modifier = Modifier.padding(top = 8.dp),
    ) {
        CodeCardHeader(
            badge = {
                MorphingStatusBadge(
                    state,
                    when (state) {
                        WorkState.Failed -> Icons.Outlined.ErrorOutline
                        WorkState.Done -> Icons.Outlined.Verified
                        else -> Icons.Outlined.HelpOutline
                    },
                    showOutcome = false,
                )
            },
            title = uiContext.getString(when {
                checks.isEmpty() -> R.string.aether_verification_no_tests
                failed > 0 -> R.string.work_failed
                stale -> R.string.work_stale
                passed -> R.string.work_verified
                else -> R.string.work_unknown
            }),
            subtitle = when {
                checks.isEmpty() -> null
                else -> uiContext.getString(R.string.aether_verification_breakdown, count, failed, staleCount, unknown)
            },
            trailing = { ExpandChevron(expanded, null) },
        )
        if (checks.isNotEmpty()) OutcomeStrip(checks.map { it.status.work() },
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
        AnimatedVisibility(
            expanded,
            enter = expandVertically(animationSpec = bouncySpec()) + fadeIn(defaultEffectsSpec()),
            exit = shrinkVertically(animationSpec = expressiveSpatialSpec()) + fadeOut(fastEffectsSpec()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            ) {
                if (checks.isEmpty()) Text(
                    uiContext.getString(R.string.work_empty_detail),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
                if (stale) Text(uiContext.getString(R.string.work_recheck),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp))
                checks.sortedBy { it.status != CheckStatus.FAILED }.forEach { check ->
                    CodePanel(
                        check.command,
                        label = label(check.status),
                        prompt = "$",
                        tone = if (check.status == CheckStatus.FAILED) WorkState.Failed else null,
                    )
                    check.diagnostic?.let { diagnostic ->
                        Text(diagnostic, style = MaterialTheme.typography.bodySmall, color = scheme.error,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                if (onPrepare != null && !passed) {
                    com.aether.app.ui.common.TextButton(onClick = {
                        onPrepare(uiContext.getString(if (failed > 0) R.string.work_fail_request else R.string.work_check_request))
                    }) {
                        Text(uiContext.getString(if (failed > 0) R.string.work_detail_action else R.string.work_check_action))
                    }
                }
            }
        }
    }
}
