package com.jarvis.assistant.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.core.AssistantPhase
import com.jarvis.assistant.core.FloatingBarStyle
import com.jarvis.assistant.core.InteractionRecord
import com.jarvis.assistant.ui.components.ArcReactorOrb
import com.jarvis.assistant.ui.theme.JarvisBlueElectric
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisError
import com.jarvis.assistant.ui.theme.JarvisPurple
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow
import com.jarvis.assistant.ui.theme.jarvisGlassSurface
import com.jarvis.assistant.ui.theme.JarvisTextPrimary
import com.jarvis.assistant.ui.theme.JarvisTextSecondary
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
private fun ExpandedChatPane(
    history: List<InteractionRecord>,
    transcript: String,
    responseMessage: String,
    expandedChatHeightFraction: Float,
    onTapListen: () -> Unit,
    onCollapse: () -> Unit,
    onSubmitText: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val orderedHistory = remember(history) { history.asReversed() }

    LaunchedEffect(orderedHistory.size) {
        if (orderedHistory.isNotEmpty()) {
            listState.animateScrollToItem(orderedHistory.lastIndex)
        }
    }

    val submit = {
        val message = draft.trim()
        if (message.isNotEmpty()) {
            onSubmitText(message)
            draft = ""
            keyboard?.hide()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .shadow(24.dp, RoundedCornerShape(28.dp))
            .jarvisGlassSurface(RoundedCornerShape(28.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.4f))
                .clickable(onClick = onCollapse)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "JARVIS CHAT",
                    color = JarvisCyanGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
                Text(
                    text = "Panel · ${(expandedChatHeightFraction * 100).roundToInt()}% screen",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp
                )
            }
            IconButton(onClick = onTapListen, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Speak to Jarvis",
                    tint = JarvisCyanGlow
                )
            }
            IconButton(onClick = onCollapse, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Collapse chat",
                    tint = JarvisTextSecondary
                )
            }
        }

        if (responseMessage.isNotBlank() || transcript.isNotBlank()) {
            Text(
                text = listOfNotNull(
                    transcript.takeIf { it.isNotBlank() },
                    responseMessage.takeIf { it.isNotBlank() }
                )
                    .joinToString("  ·  "),
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (orderedHistory.isEmpty()) {
                item {
                    Text(
                        text = "Ask Jarvis something or use the mic to speak.",
                        color = JarvisTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
            items(orderedHistory, key = { it.id }) { record ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = record.userQuery,
                        color = JarvisTextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                            .background(JarvisBlueElectric.copy(alpha = 0.28f))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                    Text(
                        text = record.jarvisReply,
                        color = JarvisTextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .align(Alignment.Start)
                            .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message Jarvis…", fontSize = 13.sp) },
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    focusedBorderColor = JarvisCyanGlow,
                    unfocusedBorderColor = JarvisTextSecondary.copy(alpha = 0.35f),
                    cursorColor = JarvisCyanGlow
                )
            )
            IconButton(
                onClick = submit,
                enabled = draft.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(JarvisPurple.copy(alpha = if (draft.isNotBlank()) 0.8f else 0.35f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Send,
                    contentDescription = "Send message",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun FloatingAssistantBar(
    visible: Boolean,
    style: FloatingBarStyle,
    phase: AssistantPhase,
    transcript: String,
    responseMessage: String,
    audioLevel: Float,
    glowIntensity: Float,
    onTapListen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    expandedChatHeightFraction: Float = 0.5f,
    history: List<InteractionRecord> = emptyList(),
    onExpand: () -> Unit = {},
    onCollapse: () -> Unit = {},
    onSubmitText: (String) -> Unit = {}
) {
    var dragOffsetY by remember { mutableStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            targetOffsetY = { it / 2 },
            animationSpec = tween(220)
        ) + fadeOut(tween(180)),
        modifier = if (expanded) modifier.fillMaxSize() else modifier
    ) {
        Box(
            modifier = (if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .then(if (expanded) Modifier else Modifier.padding(horizontal = 16.dp, vertical = 18.dp))
                .offset { IntOffset(0, if (expanded) 0 else dragOffsetY.roundToInt().coerceAtLeast(0)) }
                .pointerInput(expanded) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            when {
                                !expanded && dragOffsetY < -80f -> onExpand()
                                expanded && dragOffsetY > 80f -> onCollapse()
                                !expanded && dragOffsetY > 90f -> onDismiss()
                            }
                            dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragOffsetY += dragAmount
                        }
                    )
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            if (expanded) {
                ExpandedChatPane(
                    history = history,
                    transcript = transcript,
                    responseMessage = responseMessage,
                    expandedChatHeightFraction = expandedChatHeightFraction,
                    onTapListen = onTapListen,
                    onCollapse = onCollapse,
                    onSubmitText = onSubmitText
                )
            } else when (style) {
                FloatingBarStyle.ARC_GLOW -> ArcGlowBarContent(
                    phase = phase,
                    transcript = transcript,
                    responseMessage = responseMessage,
                    audioLevel = audioLevel,
                    glowIntensity = glowIntensity,
                    onTapListen = onTapListen,
                    onExpand = onExpand,
                    onDismiss = onDismiss
                )

                FloatingBarStyle.MINIMAL_PILL -> MinimalPillBarContent(
                    phase = phase,
                    transcript = transcript,
                    responseMessage = responseMessage,
                    audioLevel = audioLevel,
                    glowIntensity = glowIntensity,
                    onTapListen = onTapListen,
                    onExpand = onExpand,
                    onDismiss = onDismiss
                )

                FloatingBarStyle.REACTOR_PULSE -> ReactorPulseBarContent(
                    phase = phase,
                    transcript = transcript,
                    responseMessage = responseMessage,
                    audioLevel = audioLevel,
                    glowIntensity = glowIntensity,
                    onTapListen = onTapListen,
                    onExpand = onExpand,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun ArcGlowBarContent(
    phase: AssistantPhase,
    transcript: String,
    responseMessage: String,
    audioLevel: Float,
    glowIntensity: Float,
    onTapListen: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderBrush = glowBorderBrush(phase, glowIntensity)

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        // Soft bottom neon halo
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(66.dp)
                .offset(y = 6.dp)
                .blur(26.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            JarvisPurple.copy(alpha = 0.55f * glowIntensity),
                            JarvisPurpleGlow.copy(alpha = 0.6f * glowIntensity),
                            JarvisCyanGlow.copy(alpha = 0.55f * glowIntensity),
                            JarvisBlueElectric.copy(alpha = 0.55f * glowIntensity)
                        )
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(20.dp, RoundedCornerShape(28.dp), ambientColor = JarvisPurpleGlow)
                .jarvisGlassSurface(
                    RoundedCornerShape(28.dp),
                    borderBrush = borderBrush,
                    borderWidth = 1.4.dp
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTapListen
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag handle pill
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
                    .clickable(onClick = onExpand)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Jarvis response / status header text
            val mainText = when {
                responseMessage.isNotBlank() && phase != AssistantPhase.COMMAND_LISTENING -> responseMessage
                transcript.isNotBlank() -> transcript
                phase == AssistantPhase.COMMAND_LISTENING -> "Listening…"
                phase == AssistantPhase.THINKING -> "Thinking…"
                else -> "At your service."
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcReactorOrb(
                    phase = phase,
                    audioLevel = audioLevel,
                    size = 44.dp,
                    glowIntensity = glowIntensity
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = phaseBadgeText(phase),
                        color = if (phase == AssistantPhase.ERROR) JarvisError else JarvisCyanGlow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = mainText,
                        color = JarvisTextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (transcript.isNotBlank() && responseMessage.isNotBlank() && phase != AssistantPhase.COMMAND_LISTENING) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "“$transcript”",
                            color = JarvisTextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(onClick = onExpand, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "Open chat",
                        tint = JarvisCyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (phase == AssistantPhase.COMMAND_LISTENING || phase == AssistantPhase.SPEAKING) {
                    GlowingWaveform(
                        phase = phase,
                        audioLevel = audioLevel,
                        barCount = 5
                    )
                } else {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss Jarvis",
                            tint = JarvisTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalPillBarContent(
    phase: AssistantPhase,
    transcript: String,
    responseMessage: String,
    audioLevel: Float,
    glowIntensity: Float,
    onTapListen: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderBrush = glowBorderBrush(phase, glowIntensity)
    val displayText = when {
        responseMessage.isNotBlank() && phase != AssistantPhase.COMMAND_LISTENING -> responseMessage
        transcript.isNotBlank() -> transcript
        else -> "Listening…"
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (responseMessage.isNotBlank() && phase != AssistantPhase.COMMAND_LISTENING) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .padding(bottom = 10.dp)
                    .jarvisGlassSurface(RoundedCornerShape(18.dp), borderBrush = borderBrush)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = responseMessage,
                    color = JarvisTextPrimary,
                    fontSize = 13.5.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier
                .widthIn(min = 210.dp, max = 330.dp)
                .shadow(16.dp, CircleShape, ambientColor = JarvisCyanGlow)
                .jarvisGlassSurface(
                    CircleShape,
                    borderBrush = borderBrush,
                    borderWidth = 1.5.dp
                )
                .clickable(onClick = onTapListen)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(JarvisPurpleGlow, JarvisBlueElectric))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Jarvis mic",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = if (phase == AssistantPhase.COMMAND_LISTENING && transcript.isNotBlank()) transcript else displayText,
                color = JarvisTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            GlowingWaveform(phase = phase, audioLevel = audioLevel, barCount = 4)
            Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = "Open chat",
                tint = JarvisCyanGlow,
                modifier = Modifier.size(18.dp).clickable(onClick = onExpand)
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = JarvisTextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onDismiss)
            )
        }
    }
}

@Composable
private fun ReactorPulseBarContent(
    phase: AssistantPhase,
    transcript: String,
    responseMessage: String,
    audioLevel: Float,
    glowIntensity: Float,
    onTapListen: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderBrush = glowBorderBrush(phase, glowIntensity)
    val text = when {
        responseMessage.isNotBlank() && phase != AssistantPhase.COMMAND_LISTENING -> responseMessage
        transcript.isNotBlank() -> transcript
        phase == AssistantPhase.THINKING -> "Processing…"
        else -> "How may I assist?"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .jarvisGlassSurface(RoundedCornerShape(22.dp), borderBrush = borderBrush)
                .clickable(onClick = onExpand)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                color = JarvisTextPrimary,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        ArcReactorOrb(
            phase = phase,
            audioLevel = audioLevel,
            size = 74.dp,
            glowIntensity = glowIntensity,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapListen
            )
        )
        Text(
            text = "Swipe up or tap for chat",
            color = JarvisTextSecondary,
            fontSize = 10.sp,
            modifier = Modifier.clickable(onClick = onExpand).padding(top = 4.dp)
        )
    }
}

@Composable
fun GlowingWaveform(
    phase: AssistantPhase,
    audioLevel: Float,
    barCount: Int = 5,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Row(
        modifier = modifier.height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val dynamic = 0.5f + 0.5f * sin(wavePhase + i * 0.9f)
            val energy = when (phase) {
                AssistantPhase.COMMAND_LISTENING -> (0.28f + audioLevel * 0.72f) * (0.55f + dynamic * 0.45f)
                AssistantPhase.SPEAKING -> 0.45f + dynamic * 0.55f
                AssistantPhase.THINKING -> 0.35f + dynamic * 0.35f
                else -> 0.22f
            }.coerceIn(0.18f, 1f)

            val barBrush = Brush.verticalGradient(
                colors = listOf(JarvisCyanGlow, JarvisPurpleGlow, JarvisBlueElectric)
            )
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((6 + 20 * energy).dp)
                    .clip(CircleShape)
                    .background(barBrush)
            )
        }
    }
}

@Composable
private fun glowBorderBrush(phase: AssistantPhase, glowIntensity: Float): Brush {
    val transition = rememberInfiniteTransition(label = "glow_border")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift"
    )
    return if (phase == AssistantPhase.ERROR) {
        Brush.horizontalGradient(
            listOf(JarvisError.copy(alpha = 0.8f), JarvisPurpleGlow.copy(alpha = 0.55f))
        )
    } else {
        val alpha = (0.55f + shift * 0.38f) * glowIntensity.coerceIn(0.4f, 1f)
        Brush.horizontalGradient(
            colors = listOf(
                JarvisPurpleGlow.copy(alpha = alpha),
                JarvisCyanGlow.copy(alpha = alpha),
                JarvisBlueElectric.copy(alpha = alpha),
                JarvisPurple.copy(alpha = alpha)
            )
        )
    }
}

private fun phaseBadgeText(phase: AssistantPhase): String = when (phase) {
    AssistantPhase.WAKE_LISTENING -> "JARVIS · STANDBY"
    AssistantPhase.COMMAND_LISTENING -> "JARVIS · LISTENING"
    AssistantPhase.THINKING -> "JARVIS · THINKING"
    AssistantPhase.SPEAKING -> "JARVIS · SPEAKING"
    AssistantPhase.RESPONDED -> "JARVIS"
    AssistantPhase.ERROR -> "JARVIS · ALERT"
    AssistantPhase.IDLE -> "JARVIS"
}
