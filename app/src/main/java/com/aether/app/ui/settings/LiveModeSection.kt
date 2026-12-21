@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.aether.app.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.graphicsLayer
import com.aether.app.ui.common.FilledTonalButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.app.AppContainer
import com.aether.app.R
import com.aether.app.data.AppSettings
import com.aether.app.data.LiveModeAccess
import com.aether.app.data.LiveModeSettings
import com.aether.app.data.OfflineVoicePreset
import com.aether.app.llm.ModelCatalog
import com.aether.app.llm.effectiveApiKey
import com.aether.app.ui.chat.ExperimentalTag
import com.aether.app.ui.chat.components.LiveGlyph
import com.aether.app.ui.chat.components.ModelPickerSheet
import com.aether.app.ui.common.RadioButton
import com.aether.app.ui.common.TextButton
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun LiveModeSection(container: AppContainer, settings: AppSettings, onOpenVoice: () -> Unit) {
    val live = settings.liveMode
    val scope = rememberCoroutineScope()
    var consentOpen by rememberSaveable { mutableStateOf(false) }
    val workersAiLabel = stringResource(R.string.aether_live_workers_ai_title)
    fun update(transform: (LiveModeSettings) -> LiveModeSettings) {
        scope.launch { container.settings.updateLiveMode(transform) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsAnchor(R.string.live_settings_enable) { LiveHeroToggle(live.enabled) { on -> update { it.copy(enabled = on) } } }
        Text(stringResource(R.string.live_settings_experimental_note), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))

        SettingsGroup {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.aether_live_workers_ai_title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.aether_live_workers_ai_info), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = live.workersAiCall, onCheckedChange = { enabled ->
                        if (enabled) consentOpen = true else update { it.copy(workersAiCall = false) }
                    }, modifier = Modifier.semantics { contentDescription = workersAiLabel })
                }
            }
        }
        if (consentOpen) AlertDialog(
            onDismissRequest = { consentOpen = false },
            title = { Text(stringResource(R.string.aether_live_workers_ai_title)) },
            text = { Text(stringResource(R.string.aether_live_workers_ai_info)) },
            confirmButton = {
                TextButton(onClick = {
                    consentOpen = false
                    update { it.copy(workersAiCall = true, silenceMs = 850, localConversation = false, offlineRecognition = false, voiceInterruptions = false) }
                }) { Text(stringResource(R.string.aether_live_workers_ai_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { consentOpen = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
        if (live.workersAiCall) {
            SettingsGroup {
                item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.aether_live_workers_ai_pause), style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = live.silenceMs <= 1_000, onClick = { update { it.copy(silenceMs = 850) } },
                                label = { Text(stringResource(R.string.aether_live_workers_ai_fast)) })
                            FilterChip(selected = live.silenceMs > 1_000, onClick = { update { it.copy(silenceMs = 2_000) } },
                                label = { Text(stringResource(R.string.aether_live_workers_ai_relaxed)) })
                        }
                        FilledTonalButton(onClick = onOpenVoice) {
                            Text(stringResource(R.string.aether_live_workers_ai_voice_settings))
                        }
                    }
                }
            }
            OfflineSynthesisPanel(
                container, enabled = true, forced = true, voice = live.offlineVoice,
                onSetEnabled = {}, onVoice = { voice -> update { it.copy(offlineVoice = voice) } },
            )
        } else {
            LocalConversationPanel(container, live.localConversation) { value ->
                update { it.copy(localConversation = value) }
            }
            if (!live.localConversation) LiveModelPanel(container, settings)
            OfflineRecognitionPanel(live.offlineRecognition, forced = live.localConversation) { enabled ->
                update { it.copy(offlineRecognition = enabled) }
            }
            OfflineSynthesisPanel(
                container,
                enabled = live.offlineSynthesis,
                forced = live.localConversation,
                voice = live.offlineVoice,
                onSetEnabled = { enabled -> update { it.copy(offlineSynthesis = enabled) } },
                onVoice = { voice -> update { it.copy(offlineVoice = voice) } },
            )
            if (!live.localConversation) LiveAccessPanel(live.access) { access -> update { it.copy(access = access) } }
            LiveVoicePanel(live, settings, onOpenVoice, update = ::update)
            val context = LocalContext.current
            val localRecognizer = remember(context) {
                android.os.Build.VERSION.SDK_INT >= 31 &&
                    runCatching { android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
            }
            SettingsGroup {
                item {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.aether_live_barge_in), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(if (localRecognizer) R.string.aether_live_barge_in_desc else R.string.aether_live_barge_in_unavailable),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = live.voiceInterruptions && localRecognizer, enabled = localRecognizer,
                            onCheckedChange = { on -> update { it.copy(voiceInterruptions = on) } },
                            modifier = Modifier.semantics { contentDescription = context.getString(R.string.aether_live_barge_in) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalConversationPanel(container: AppContainer, enabled: Boolean, onEnabled: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = container.localModels
    val id = com.aether.app.ui.chat.LiveModeSession.LOCAL_VOICE_MODEL
    val model = remember(id) { manager.find(id) } ?: return
    val installed by manager.installed.collectAsStateWithLifecycle()
    val ready = id in installed
    var supported by remember { mutableStateOf<Boolean?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    val work by remember(context, id) {
        androidx.work.WorkManager.getInstance(context).getWorkInfosByTagFlow("model:$id")
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val active = work.firstOrNull { !it.state.isFinished }
    val failed = work.any { it.state == androidx.work.WorkInfo.State.FAILED }
    LaunchedEffect(Unit) {
        supported = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.aether.app.local.nativeOrNull != null
        }
    }
    SettingsGroup {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.aether_live_local_title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.aether_live_local_desc), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = enabled, onCheckedChange = onEnabled,
                        modifier = Modifier.semantics { contentDescription = context.getString(R.string.aether_live_local_title) })
                }
                if (enabled) {
                    val reason = when {
                        supported == null -> R.string.aether_live_local_checking
                        supported != true -> R.string.aether_live_local_engine_required
                        ready -> R.string.aether_live_local_ready
                        else -> R.string.aether_live_local_weights_required
                    }
                    Text(stringResource(reason), style = MaterialTheme.typography.bodyMedium)
                    if (active != null && !ready) {
                        val total = active.progress.getLong("total", 0L)
                        if (total > 0L) {
                            val percent = (100L * active.progress.getLong("received", 0L) / total).toInt().coerceIn(0, 100)
                            Text(stringResource(R.string.aether_live_offline_progress, percent))
                        }
                        TextButton(onClick = { manager.cancelDownload(id) }) {
                            Text(stringResource(R.string.settings_action_cancel))
                        }
                    } else if (!ready && supported == true) {
                        if (failed) Text(stringResource(R.string.aether_live_offline_failed), color = MaterialTheme.colorScheme.error)
                        FilledTonalButton(onClick = { confirm = true }, enabled = !starting) {
                            Text(stringResource(R.string.aether_live_local_download))
                        }
                    }
                }
            }
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.aether_live_local_download)) },
        text = { Text(stringResource(R.string.aether_live_local_download_desc)) },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                starting = true
                scope.launch {
                    try {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            manager.confirmResources(model, downloading = true)
                            manager.download(id)
                        }
                    } finally { starting = false }
                }
            }) { Text(stringResource(R.string.settings_action_continue)) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.settings_action_cancel)) } },
    )
}

/** The master switch as the hero of the page: it fills with the primary tone and rounds off further while Live mode is on. */
@Composable
private fun LiveHeroToggle(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val fill by animateColorAsState(if (enabled) scheme.primaryContainer else scheme.surfaceContainer, motion.defaultEffectsSpec(), label = "liveHeroFill")
    val content by animateColorAsState(if (enabled) scheme.onPrimaryContainer else scheme.onSurface, motion.defaultEffectsSpec(), label = "liveHeroContent")
    val badge by animateColorAsState(if (enabled) scheme.primary else scheme.surfaceContainerHighest, motion.defaultEffectsSpec(), label = "liveHeroBadge")
    val glyph by animateColorAsState(if (enabled) scheme.onPrimary else scheme.onSurfaceVariant, motion.defaultEffectsSpec(), label = "liveHeroGlyph")
    val corner by animateDpAsState(if (enabled) 40.dp else 28.dp, motion.defaultSpatialSpec(), label = "liveHeroCorner")
    val turn by animateFloatAsState(if (enabled) 90f else 0f, motion.slowSpatialSpec(), label = "liveHeroTurn")
    Surface(
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)), color = fill, contentColor = content,
        border = if (enabled) null else settingsPanelBorder(), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().toggleable(enabled, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(56.dp).graphicsLayer { rotationZ = turn }.background(badge, MaterialShapes.Cookie9Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) { LiveGlyph(color = glyph, modifier = Modifier.graphicsLayer { rotationZ = -turn }, size = 26.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.live_settings_enable), style = MaterialTheme.typography.titleLargeEmphasized)
                ExperimentalTag()
                Text(stringResource(R.string.live_settings_enable_desc), style = MaterialTheme.typography.bodyMedium,
                    color = content.copy(alpha = 0.78f))
            }
            Switch(checked = enabled, onCheckedChange = null)
        }
    }
}

@Composable
private fun LiveModelPanel(container: AppContainer, settings: AppSettings) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val live = settings.liveMode
    val providers by container.providers.providers.collectAsStateWithLifecycle(initialValue = emptyList())
    val catalogs by container.providers.catalogs.collectAsStateWithLifecycle(initialValue = emptyMap())
    val scope = rememberCoroutineScope()
    var picking by rememberSaveable { mutableStateOf(false) }
    val selected = providers.firstOrNull { it.id == live.providerId }
    val groq = providers.firstOrNull {
        it.enabled && it.baseUrl.trimEnd('/') == "https://api.groq.com/openai/v1"
    }

    SettingsAnchor(R.string.live_settings_model) {
        SettingsGroup {
            item(onClick = { picking = true }) {
                SettingsItemRow(
                    title = stringResource(R.string.live_settings_model),
                    subtitle = when {
                        live.providerId == null -> uiContext.getString(R.string.live_settings_model_chat)
                        selected == null -> uiContext.getString(R.string.ui_selected_provider_unavailable)
                        else -> "${selected.name} · ${live.model ?: selected.model}"
                    },
                    leading = { SettingsIconBadge(Icons.Rounded.AutoAwesome, SettingsTone.TERTIARY) },
                    trailing = {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.live_settings_model_choose),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
            }
            item {
                Column(Modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
                    .padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.live_settings_model_desc), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (live.providerId != null) {
                        FilledTonalButton(onClick = { scope.launch { container.settings.updateLiveMode { it.copy(providerId = null, model = null) } } }) {
                            Text(stringResource(R.string.live_settings_model_chat))
                        }
                    }
                }
            }
        }
    }

    SettingsGroup {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.aether_live_groq_presets), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(if (groq == null) R.string.aether_live_groq_setup else R.string.aether_live_groq_plan),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (groq != null) {
                    for ((modelId, label) in listOf(
                        "openai/gpt-oss-20b" to "GPT-OSS 20B",
                        "openai/gpt-oss-120b" to "GPT-OSS 120B",
                    )) {
                        val applied = live.providerId == groq.id && live.model == modelId
                        FilledTonalButton(
                            onClick = { scope.launch { container.settings.updateLiveMode { it.copy(providerId = groq.id, model = modelId) } } },
                            enabled = !applied, modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(label + if (applied) " ✓" else "") }
                    }
                }
            }
        }
    }

    if (picking) ModelPickerSheet(
        providers = providers,
        activeProviderId = live.providerId ?: settings.activeProviderId ?: providers.firstOrNull()?.id,
        activeModel = if (live.providerId == null) settings.activeModel else live.model,
        catalogs = catalogs,
        onDismiss = { picking = false },
        onSelect = { providerId, model ->
            scope.launch { container.settings.updateLiveMode { it.copy(providerId = providerId, model = model) } }
            picking = false
        },
        onRefreshCatalog = { providerId ->
            val provider = providers.firstOrNull { it.id == providerId }
            val key = container.providers.apiKey(providerId)
            when {
                provider == null -> uiContext.getString(R.string.ui_unknown_provider)
                else -> {
                    val usable = provider.effectiveApiKey(key)
                    if (usable.isBlank()) uiContext.getString(R.string.ui_no_api_key_for_this_provider)
                    else when (val result = ModelCatalog.listModels(provider, usable)) {
                        is ModelCatalog.Result.Models -> {
                            container.providers.saveCatalog(providerId, result.models)
                            null
                        }
                        is ModelCatalog.Result.Failed -> result.message
                    }
                }
            }
        },
        onAddCustomModel = { providerId, model, reasoning ->
            scope.launch { container.providers.addCustomModel(providerId, model, reasoning) }
        },
        onDeleteCustomModel = { providerId, model ->
            scope.launch { container.providers.removeCustomModel(providerId, model) }
        },
        onEnableProvider = { id -> scope.launch { container.providers.setEnabled(id, true) } },
        onManageProviders = { picking = false },
    )
}

@Composable
private fun LiveAccessPanel(access: LiveModeAccess, onSelect: (LiveModeAccess) -> Unit) {
    val choices = listOf(
        Triple(LiveModeAccess.TALK, R.string.live_access_talk, R.string.live_access_talk_desc),
        Triple(LiveModeAccess.READ, R.string.live_access_read, R.string.live_access_read_desc),
        Triple(LiveModeAccess.START_TASKS, R.string.live_access_tasks, R.string.live_access_tasks_desc),
    )
    SettingsAnchor(R.string.live_settings_access) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.live_settings_access), style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.live_settings_access_desc), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // The chosen level fills with the secondary tone and takes the full radius.
            SettingsGroup(Modifier.selectableGroup()) {
                choices.forEach { (value, title, description) ->
                    val isSelected = value == access
                    item(selected = isSelected) {
                        Row(
                            Modifier.fillMaxWidth().selectable(isSelected, role = Role.RadioButton) { onSelect(value) }
                                .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(description), style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoicePanel(
    live: LiveModeSettings,
    settings: AppSettings,
    onOpenVoice: () -> Unit,
    update: ((LiveModeSettings) -> LiveModeSettings) -> Unit,
) {
    var silence by remember { mutableFloatStateOf(live.silenceMs.toFloat()) }
    LaunchedEffect(live.silenceMs) { silence = live.silenceMs.toFloat() }
    SettingsGroup {
        item(onClick = { update { it.copy(speakReplies = !live.speakReplies) } }) {
            SettingsItemRow(
                title = stringResource(R.string.live_settings_speak),
                subtitle = stringResource(R.string.live_settings_speak_desc),
                modifier = Modifier.settingsAnchor(R.string.live_settings_speak),
                leading = { SettingsIconBadge(Icons.Rounded.VolumeUp, SettingsTone.SECONDARY) },
                trailing = { Switch(checked = live.speakReplies, onCheckedChange = { on -> update { it.copy(speakReplies = on) } }) },
            )
        }
        item {
            val label = stringResource(R.string.live_settings_silence)
            Column(Modifier.fillMaxWidth().settingsAnchor(R.string.live_settings_silence).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingsIconBadge(Icons.Rounded.Timer, SettingsTone.SECONDARY)
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    SettingsStatusPill(stringResource(R.string.live_settings_seconds, String.format(Locale.getDefault(), "%.1f", silence / 1000f)), ok = false)
                }
                Slider(
                    value = silence,
                    onValueChange = { silence = (it / 100f).roundToInt() * 100f },
                    valueRange = LiveModeSettings.MIN_SILENCE_MS.toFloat()..LiveModeSettings.MAX_SILENCE_MS.toFloat(),
                    onValueChangeFinished = { update { it.copy(silenceMs = silence.roundToInt()) } },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                )
                Text(stringResource(R.string.live_settings_silence_desc), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(onClick = onOpenVoice) {
            SettingsItemRow(
                title = stringResource(R.string.live_settings_open_voice),
                subtitle = stringResource(
                    R.string.live_settings_engines,
                    stringResource(when {
                        live.localConversation || live.offlineRecognition -> R.string.aether_speech_whisper_offline
                        settings.voiceEngine != AppSettings.VOICE_ENGINE_INBUILT -> R.string.live_engine_groq
                        else -> R.string.live_engine_system
                    }),
                ),
                leading = { SettingsIconBadge(Icons.Rounded.Mic, SettingsTone.SECONDARY) },
                trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
        }
    }
}

/** Downloading is explicit and does not change the selected chat or TTS provider. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OfflineRecognitionPanel(enabled: Boolean, forced: Boolean = false, onSetEnabled: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(true) }
    var supported by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var preview by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var previewText by remember { mutableStateOf("") }
    var previewLanguage by rememberSaveable { mutableStateOf("") }
    fun testMicrophone() {
        if (preview != null || !supported || !ready) return
        previewText = context.getString(R.string.aether_asr_test_recording)
        val language = previewLanguage
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                val pcm = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.aether.app.data.audio.OfflineMic.capture(3_000, null, fixedDurationMs = 5_000) { _, _ -> }
                }
                try {
                    val level = com.aether.app.data.audio.OfflineSpeechSignal.rms(pcm)
                    if (level < .0008f) {
                        previewText = context.getString(R.string.aether_asr_test_quiet)
                    } else {
                        previewText = context.getString(R.string.aether_asr_test_decoding)
                        val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            val runtime = com.aether.app.data.audio.OfflineSpeechRuntime()
                            try { runtime.decode(com.aether.app.data.audio.OfflineSpeechModels.folder(context), pcm, language) }
                            finally { runtime.release() }
                        }
                        previewText = text.ifBlank { context.getString(R.string.aether_asr_test_empty) }
                    }
                } finally { pcm.fill(0f) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { previewText = context.getString(R.string.aether_live_offline_unavailable) }
            catch (_: LinkageError) { previewText = context.getString(R.string.aether_live_offline_unavailable) }
            finally { preview = null }
        }
        preview = job
        job.start()
    }
    val requestMic = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) testMicrophone() else previewText = context.getString(R.string.live_error_permission)
    }
    LaunchedEffect(context) {
        val (enginePresent, filesReady) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val engine = com.aether.app.data.audio.OfflineSpeechRuntime.available
            engine to (engine && com.aether.app.data.audio.OfflineSpeechModels.ready(context))
        }
        ready = filesReady
        supported = enginePresent
        checking = false
    }
    SettingsGroup {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.aether_live_offline_title), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall)
                    Switch(checked = enabled || forced, enabled = !forced && (enabled || (supported && ready)),
                        onCheckedChange = onSetEnabled,
                        modifier = Modifier.semantics { contentDescription = context.getString(R.string.aether_live_offline_title) })
                }
                Text(stringResource(when {
                    checking -> R.string.ui_checking
                    !supported -> R.string.aether_speech_engine_required
                    ready -> R.string.aether_live_offline_ready
                    else -> R.string.aether_live_offline_download_desc
                }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (supported && !ready) {
                    if (download != null) {
                        val percent = (100L * done / com.aether.app.data.audio.OfflineSpeechModels.totalBytes).toInt()
                        Text(stringResource(R.string.aether_live_offline_progress, percent))
                        TextButton(onClick = { download?.cancel() }) { Text(stringResource(R.string.settings_action_cancel)) }
                    } else FilledTonalButton(onClick = {
                        error = false
                        done = 0
                        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                            try {
                                com.aether.app.data.audio.OfflineSpeechModels.download(context) { bytes ->
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { done = bytes }
                                }
                                ready = true
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { error = true }
                            finally { download = null }
                        }
                        download = job
                        job.start()
                    }) { Text(stringResource(R.string.aether_live_offline_download)) }
                }
                if (supported && ready) {
                    if (preview == null) FlowRow(
                        modifier = Modifier.selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((code, title) in listOf(
                            "" to R.string.aether_speech_language_auto,
                            "ru" to R.string.aether_speech_language_ru,
                            "en" to R.string.aether_speech_language_en,
                        )) {
                            FilterChip(
                                selected = previewLanguage == code,
                                onClick = { previewLanguage = code },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(stringResource(title)) },
                            )
                        }
                    }
                    TextButton(onClick = {
                        if (preview != null) { preview?.cancel(); previewText = "" }
                        else requestMic.launch(android.Manifest.permission.RECORD_AUDIO)
                    }) {
                        Text(stringResource(if (preview == null) R.string.aether_live_offline_test else R.string.settings_action_stop))
                    }
                    if (previewText.isNotBlank()) Text(previewText, style = MaterialTheme.typography.bodyMedium)
                }
                if (error) Text(stringResource(R.string.aether_live_offline_failed), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun OfflineSynthesisPanel(
    container: AppContainer,
    enabled: Boolean,
    forced: Boolean = false,
    voice: OfflineVoicePreset,
    onSetEnabled: (Boolean) -> Unit,
    onVoice: (OfflineVoicePreset) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pack = com.aether.app.data.audio.OfflineTtsModels
    var checking by remember { mutableStateOf(true) }
    var supported by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(0L) }
    var failed by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    LaunchedEffect(context) {
        val (enginePresent, filesReady) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val engine = com.aether.app.data.audio.OfflineSpeechRuntime.available
            engine to (engine && pack.ready(context))
        }
        ready = filesReady
        supported = enginePresent
        checking = false
    }
    SettingsGroup {
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.aether_local_tts_title), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall)
                    Switch(checked = enabled || forced, enabled = !forced && (enabled || (supported && ready)),
                        onCheckedChange = onSetEnabled,
                        modifier = Modifier.semantics { contentDescription = context.getString(R.string.aether_local_tts_title) })
                }
                Text(stringResource(when {
                    checking -> R.string.ui_checking
                    !supported -> R.string.aether_speech_engine_required
                    ready -> R.string.aether_local_tts_ready
                    else -> R.string.aether_local_tts_download_desc
                }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (supported && !ready) {
                    if (download != null) {
                        val percent = (100L * done / pack.totalBytes).toInt()
                        Text(stringResource(R.string.aether_live_offline_progress, percent))
                        TextButton(onClick = { download?.cancel() }) { Text(stringResource(R.string.settings_action_cancel)) }
                    } else {
                        val opener = androidx.compose.ui.platform.LocalUriHandler.current
                        TextButton(onClick = {
                            runCatching { opener.openUri("https://huggingface.co/supertone-oss-archive/supertonic-3") }
                        }) { Text(stringResource(R.string.aether_local_tts_model_terms)) }
                        FilledTonalButton(onClick = {
                            done = 0
                            failed = false
                            val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                                try {
                                    pack.download(context) { bytes ->
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { done = bytes }
                                    }
                                    ready = true
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: Exception) { failed = true }
                                finally { download = null }
                            }
                            download = job
                            job.start()
                        }) { Text(stringResource(R.string.aether_local_tts_download)) }
                    }
                }
                if (supported && ready) {
                    Text(stringResource(R.string.aether_local_tts_voice_title), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        modifier = Modifier.selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((preset, label) in listOf(
                            OfflineVoicePreset.NATURAL to R.string.aether_local_tts_voice_natural,
                            OfflineVoicePreset.WARM to R.string.aether_local_tts_voice_warm,
                            OfflineVoicePreset.LOW to R.string.aether_local_tts_voice_low,
                            OfflineVoicePreset.ORIGINAL to R.string.aether_local_tts_voice_original,
                        )) {
                            FilterChip(
                                selected = voice == preset,
                                onClick = { onVoice(preset) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    val playback by container.tts.state.collectAsStateWithLifecycle()
                    val playing = playback.phase != com.aether.app.data.audio.TtsPhase.IDLE
                    TextButton(onClick = {
                        if (playing) container.tts.stop()
                        else container.tts.previewOffline(context.getString(R.string.aether_local_tts_sample), voice)
                    }) { Text(stringResource(if (playing) R.string.settings_action_stop else R.string.aether_local_tts_test)) }
                }
                if (failed) Text(stringResource(R.string.aether_live_offline_failed), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
