package com.aether.app.ui.chat.components

import androidx.compose.runtime.CompositionLocalProvider

import com.aether.app.R
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import com.aether.app.ui.common.expressivePressFeedback
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aether.app.core.ImageRef
import com.aether.app.core.LocalPortProbe
import com.aether.app.core.WebPreviewTarget
import com.aether.app.core.WebResourceExtractor
import com.aether.app.core.WebTargetType
import com.aether.app.ui.chat.MarkdownText
import com.aether.app.ui.chat.responseMotionEnabled
import com.aether.app.ui.theme.LocalLiteEffects
import com.aether.app.ui.theme.AetherMono
import com.aether.app.ui.theme.LocalStatusColors
import com.aether.app.ui.common.IconButton

/**
 * User messages use high-contrast white text on a deep blue-teal fill.
 * On a phone, outgoing messages share one trailing edge in Chat, Aether and Code.
 * The desktop coding view keeps its terminal alignment.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UserBubble(
    text: String,
    images: List<ImageRef> = emptyList(),
    fileChips: List<com.aether.app.ui.chat.FileAttachments.Block> = emptyList(),
    imageDir: java.io.File? = null,
    onOpenImage: ((Int) -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    terminalStyle: Boolean = false,
    task: com.aether.app.ui.chat.CodingAction? = null,
) {
    val press = remember { MutableInteractionSource() }
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val bubbleShape = if (terminalStyle) RoundedCornerShape(20.dp, 20.dp, 20.dp, 7.dp)
        else RoundedCornerShape(24.dp)
    val hasBubble = text.isNotBlank() || fileChips.isNotEmpty() || (images.isNotEmpty() && imageDir == null)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Leave a visible incoming gutter, but do not spend 16% of a narrow screen
        // on empty space when the reader uses a larger Android font.
        val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
        val maxFraction = if (largeText || maxWidth < 300.dp) .93f else .84f
        val bubbleMaxWidth = if (terminalStyle) maxWidth else minOf(560.dp, maxWidth * maxFraction)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (terminalStyle) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Photos sit above the bubble as their own media block, like a messaging app,
            // instead of stacking full-width rows inside the text bubble.
            if (images.isNotEmpty() && imageDir != null) {
                UserImageGallery(
                    images = images,
                    dir = imageDir,
                    maxWidth = minOf(bubbleMaxWidth, 300.dp),
                    onOpen = { onOpenImage?.invoke(it) },
                    onLongPress = onLongPress,
                )
            }
            if (hasBubble) Surface(
                color = if (terminalStyle) ConversationPalette.User else ConversationPalette.OutgoingBubble,
                border = if (terminalStyle) BorderStroke(1.dp, ConversationPalette.Text.copy(alpha = .18f)) else null,
                contentColor = ConversationPalette.Text,
                shape = bubbleShape,
                modifier = Modifier.widthIn(max = bubbleMaxWidth).let { m ->
                    if (onLongPress != null) {
                        m.expressivePressFeedback(press).clip(bubbleShape)
                            .combinedClickable(interactionSource = press, indication = ripple(color = ConversationPalette.Text),
                                onClick = {}, onLongClick = onLongPress,
                                onLongClickLabel = uiContext.getString(R.string.ui_more_options))
                    } else m
                },
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = if (terminalStyle) 16.dp else 17.dp,
                        vertical = if (terminalStyle) 11.dp else 10.dp),
                ) {
                    if (imageDir == null) images.forEach { img ->
                        AttachmentChip(
                            name = img.caption?.takeIf { it.isNotBlank() } ?: img.name,
                            detail = uiContext.getString(R.string.ui_image),
                            icon = Icons.Outlined.Image,
                            userBubble = true,
                        )
                    }
                    fileChips.forEach { chip ->
                        AttachmentChip(
                            name = chip.name,
                            detail = chip.sizeLabel,
                            icon = Icons.Outlined.Description,
                            userBubble = true,
                        )
                    }
                    if (task != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(task.icon, null, Modifier.size(18.dp))
                            Text(uiContext.getString(task.title), Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleSmall)
                            Text(task.command, style = MaterialTheme.typography.labelSmall, fontFamily = AetherMono)
                        }
                    }
                    val body = if (task != null) text.removePrefix(task.command).trimStart() else text
                    if (body.isNotBlank()) {
                        val bodyStyle = MaterialTheme.typography.bodyLarge
                        Text(
                            body, color = ConversationPalette.Text,
                            style = if (terminalStyle) bodyStyle else bodyStyle.copy(fontSize = 17.sp, lineHeight = 24.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AetherFileBadge(
    name: String,
    foreground: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    background: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val suffix = name.substringAfterLast('.', "").lowercase()
    val icon = when (suffix) {
        "png", "jpg", "jpeg", "gif", "webp", "heic", "avif", "svg" -> R.drawable.ic_aether_attachment_image
        "kt", "kts", "java", "py", "js", "ts", "json", "html", "css", "xml", "sh", "rs", "go", "swift", "sql", "yaml", "yml" -> R.drawable.ic_aether_attachment_code
        else -> R.drawable.ic_aether_attachment_file
    }
    Box(Modifier.size(36.dp).background(background, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Icon(androidx.compose.ui.res.painterResource(icon), null, Modifier.size(21.dp), tint = foreground)
    }
}

@Composable
internal fun AttachmentChip(
    name: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    userBubble: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val content = if (userBubble) ConversationPalette.Text else scheme.onSurface
    Surface(
        modifier = Modifier.widthIn(max = 300.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (userBubble) content.copy(alpha = .09f) else scheme.surfaceContainer,
        contentColor = content,
        border = BorderStroke(1.dp, if (userBubble) content.copy(alpha = .17f) else scheme.outlineVariant),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            val badge = if (userBubble) content.copy(alpha = .14f) else scheme.surfaceContainerHighest
            if (icon == Icons.Outlined.Description || icon == Icons.Outlined.Image) AetherFileBadge(name, content, badge)
            else Box(Modifier.size(36.dp).background(badge, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(21.dp), tint = content)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.labelLarge)
                if (detail.isNotBlank()) Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (userBubble) content.copy(alpha = .82f) else scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Agent text is directly selectable: hold and drag to mark a range, copy via
 * the system toolbar, no dialogs between the user and the content.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AssistantText(
    text: String,
    streaming: Boolean = false,
    showPreviewChip: Boolean = false,
    onOpenUrl: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    onFollowUp: ((com.aether.app.core.response.RichResponse.FollowUp) -> Unit)? = null,
    chatImages: Map<String, com.aether.app.core.ImageRef>? = null,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val primaryTarget = remember(text, streaming) {
        if (!streaming && text.isNotBlank()) WebResourceExtractor.findPrimaryPreviewTarget(com.aether.app.core.response.RichResponse.markdownText(text)) else null
    }
    val animateIndicator = if (streaming) observeResponseMotion(uiContext, LocalLiteEffects.current) else false
    var targetLive by remember(text, streaming) { mutableStateOf<Boolean?>(null) }
    if (showPreviewChip && primaryTarget != null && onOpenUrl != null) {
        LaunchedEffect(text) {
            targetLive = LocalPortProbe.isUrlLive(primaryTarget.urlOrPath)
        }
    }

    Column(modifier = modifier) {
        if (text.isBlank() && streaming) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StreamingIndicator(animateIndicator, Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    uiContext.getString(R.string.ui_working_on_it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // The cursor sits in the transcript's end gutter. Reserving a column only
            // while streaming changes every paragraph's width at completion, which
            // can shrink a long answer enough to clamp a reader back to the bottom.
            Box(Modifier.fillMaxWidth()) {
                CompositionLocalProvider(LocalChatResponseImages provides (chatImages ?: LocalChatResponseImages.current)) {
                    com.aether.app.ui.chat.rich.RichResponseContent(text, streaming, onOpenUrl, onFollowUp)
                }
                if (streaming) StreamingIndicator(animateIndicator,
                    Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = 8.dp))
            }

            if (showPreviewChip && primaryTarget != null && targetLive == true && onOpenUrl != null) {
                Spacer(Modifier.size(6.dp))
                WebPreviewActionChip(
                    target = primaryTarget,
                    onClick = { onOpenUrl(primaryTarget.urlOrPath) },
                )
            }
        }
    }
}

@Composable
fun WebPreviewActionChip(
    target: WebPreviewTarget,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val statusColors = LocalStatusColors.current

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (target.isLive) statusColors.success.copy(alpha = 0.5f)
            else scheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                when (target.type) {
                    WebTargetType.WORKSPACE_HTML -> Icons.Outlined.Description
                    else -> Icons.Outlined.Language
                },
                contentDescription = null,
                tint = if (target.isLive) statusColors.success else scheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (target.isLive) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(statusColors.success, CircleShape),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        target.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                }
                Text(
                    target.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    fontFamily = AetherMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

internal fun allowResponseMotion(context: Context, lite: Boolean): Boolean =
    !lite && responseMotionEnabled(lite, runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(0f))

/** Only the mounted live reply watches system settings; history needs no observers. */
@Composable
private fun observeResponseMotion(context: Context, lite: Boolean): Boolean {
    var enabled by remember(context, lite) { mutableStateOf(allowResponseMotion(context, lite)) }
    DisposableEffect(context, lite) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = allowResponseMotion(context, lite)
            }
        }
        val registered = !lite && runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        }.isSuccess
        onDispose { if (registered) context.contentResolver.unregisterContentObserver(observer) }
    }
    return enabled
}

@Composable
private fun StreamingIndicator(animate: Boolean, modifier: Modifier = Modifier) {
    val pulse = if (animate) {
        rememberInfiniteTransition(label = "Live reply").animateFloat(
            initialValue = .56f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(690), RepeatMode.Reverse),
            label = "Live reply pulse",
        )
    } else null
    Box(modifier.size(6.dp).graphicsLayer {
        val phase = pulse?.value ?: 1f
        alpha = phase
        scaleX = .86f + .14f * phase
        scaleY = scaleX
    }.background(MaterialTheme.colorScheme.primary, CircleShape))
}

@Composable
internal fun RewindButton(
    hasCheckpoints: Boolean,
    onRewind: () -> Unit,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    if (hasCheckpoints) {
        IconButton(onClick = onRewind) {
            Icon(
                Icons.Outlined.History,
                contentDescription = uiContext.getString(R.string.ui_rewind),
                modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
