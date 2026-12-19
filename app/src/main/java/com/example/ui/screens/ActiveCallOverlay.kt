package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ActiveCallState
import com.example.data.model.CallChannel
import com.example.data.model.CallPhase
import com.example.ui.components.ChannelBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.channelAccentColor
import com.example.ui.components.channelIcon
import com.example.ui.components.formatDuration
import com.example.ui.theme.CallCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SimAmber

@Composable
fun ActiveCallOverlay(
    callState: ActiveCallState,
    isMinimized: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onMinimize: () -> Unit,
    onDismissEnded: () -> Unit,
    showRetry: Boolean = false,
    onRetryCall: (() -> Unit)? = null
) {
    val isVisible = callState.phase != CallPhase.IDLE && !isMinimized

    BackHandler(enabled = isVisible && callState.phase != CallPhase.ENDED) {
        onMinimize()
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        val haptics = LocalHapticFeedback.current
        val accent = channelAccentColor(callState.channel)
        val combinedLevel = maxOf(callState.localAudioLevel, callState.remoteAudioLevel)

        val infinite = rememberInfiniteTransition(label = "callBreathing")
        val breathProgress by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "breathProgress"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF09131F),
                            Color(0xFF0D1B2A),
                            Color(0xFF060B12)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .testTag("active_call_screen"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
            ) {
                // Top bar: minimize button + channel & offline mode pills + timer/status
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (callState.phase != CallPhase.ENDED) {
                            IconButton(
                                onClick = onMinimize,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .testTag("overlay_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.call_minimize),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        ChannelBadge(
                            channel = callState.channel,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    StatusPill(
                        text = stringResource(
                            if (callState.channel == CallChannel.SIM) R.string.call_mode_sim_offline
                            else R.string.call_mode_mesh_offline
                        ),
                        color = if (callState.channel == CallChannel.SIM) SimAmber else SignalMint,
                        icon = Icons.Rounded.SignalCellularOff
                    )

                    Text(
                        text = when (callState.phase) {
                            CallPhase.INCOMING_RINGING -> stringResource(R.string.call_state_ringing)
                            CallPhase.OUTGOING_RINGING -> stringResource(R.string.call_state_calling)
                            CallPhase.CONNECTING -> stringResource(R.string.call_state_connecting)
                            CallPhase.CONNECTED -> formatDuration(callState.durationSeconds)
                            CallPhase.ENDED -> callState.statusMessage.ifBlank { stringResource(R.string.call_state_ended) }
                            CallPhase.IDLE -> ""
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = if (callState.phase == CallPhase.CONNECTED) JetBrainsMonoFamily
                            else MaterialTheme.typography.headlineSmall.fontFamily
                        ),
                        color = if (callState.phase == CallPhase.ENDED) CallCrimson else SignalMint,
                        modifier = Modifier.testTag("overlay_call_timer_or_status")
                    )
                }

                // Center pulsing caller avatar + live audio state badges
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier.size(230.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val base = size.minDimension * 0.27f
                            val isActiveWave = callState.phase == CallPhase.CONNECTED
                            val liveBoost = if (isActiveWave && combinedLevel > 0.02f) {
                                size.minDimension * 0.22f * combinedLevel
                            } else {
                                size.minDimension * 0.05f * kotlin.math.sin(breathProgress * Math.PI * 2).toFloat()
                            }

                            if (callState.phase == CallPhase.INCOMING_RINGING || callState.phase == CallPhase.OUTGOING_RINGING || callState.phase == CallPhase.CONNECTING) {
                                for (i in 0..1) {
                                    val t = (breathProgress + i * 0.5f) % 1f
                                    drawCircle(
                                        color = accent.copy(alpha = (1f - t) * 0.36f),
                                        radius = base + (size.minDimension * 0.24f) * t,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            } else {
                                drawCircle(
                                    color = accent.copy(alpha = if (callState.isMuted) 0.06f else 0.14f),
                                    radius = base + liveBoost + 38.dp.toPx()
                                )
                                drawCircle(
                                    color = (if (callState.isMuted) CallCrimson else SignalMint).copy(alpha = 0.28f),
                                    radius = base + liveBoost * 0.7f + 16.dp.toPx(),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }

                            drawCircle(
                                color = accent.copy(alpha = 0.45f),
                                radius = base + 4.dp.toPx(),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (callState.phase == CallPhase.CONNECTED) {
                                    Icons.Rounded.PhoneInTalk
                                } else {
                                    channelIcon(callState.channel)
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(54.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = callState.peerName.ifBlank { callState.peerAddress },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("overlay_peer_name")
                        )
                        Text(
                            text = callState.peerAddress,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color(0xFF94A3B8)
                        )
                    }

                    // Live Mic & Speaker Status Pills
                    if (callState.phase == CallPhase.CONNECTED || callState.phase == CallPhase.OUTGOING_RINGING || callState.phase == CallPhase.CONNECTING) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = stringResource(
                                    if (callState.isMuted) R.string.call_status_muted else R.string.call_status_mic_live
                                ),
                                color = if (callState.isMuted) CallCrimson else SignalMint,
                                icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic
                            )
                            StatusPill(
                                text = stringResource(
                                    if (callState.isSpeakerOn) R.string.call_status_speaker else R.string.call_status_earpiece
                                ),
                                color = if (callState.isSpeakerOn) accent else Color(0xFF94A3B8),
                                icon = if (callState.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing
                            )
                        }
                    }
                }

                // Bottom Tactile Control Dock (Mute / Speaker / End Call or Accept / Reject)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(32.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (callState.phase) {
                            CallPhase.INCOMING_RINGING -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CallCircleAction(
                                        icon = Icons.Rounded.CallEnd,
                                        label = stringResource(R.string.btn_reject),
                                        backgroundColor = CallCrimson,
                                        contentColor = Color.White,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onReject()
                                        },
                                        sizeDp = 74,
                                        testTag = "overlay_reject_button"
                                    )
                                    CallCircleAction(
                                        icon = Icons.Rounded.Call,
                                        label = stringResource(R.string.btn_accept),
                                        backgroundColor = SignalMint,
                                        contentColor = Color(0xFF002117),
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onAccept()
                                        },
                                        sizeDp = 74,
                                        testTag = "overlay_accept_button"
                                    )
                                }
                            }
                            CallPhase.ENDED -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (showRetry && onRetryCall != null) {
                                        Surface(
                                            onClick = onRetryCall,
                                            shape = CircleShape,
                                            color = SignalMint,
                                            modifier = Modifier.testTag("overlay_retry_call_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    tint = Color(0xFF002117),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.call_retry_btn),
                                                    color = Color(0xFF002117),
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        onClick = onDismissEnded,
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier.testTag("overlay_close_ended_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.btn_close),
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CallCircleAction(
                                        icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        label = stringResource(if (callState.isMuted) R.string.btn_unmute else R.string.btn_mute),
                                        backgroundColor = if (callState.isMuted) Color.White else Color.White.copy(alpha = 0.14f),
                                        contentColor = if (callState.isMuted) Color(0xFF0B111A) else Color.White,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleMute()
                                        },
                                        sizeDp = 64,
                                        testTag = "overlay_mute_button"
                                    )

                                    CallCircleAction(
                                        icon = Icons.Rounded.CallEnd,
                                        label = stringResource(R.string.btn_end_call),
                                        backgroundColor = CallCrimson,
                                        contentColor = Color.White,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onEndCall()
                                        },
                                        sizeDp = 76,
                                        testTag = "overlay_hangup_button"
                                    )

                                    CallCircleAction(
                                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                        label = stringResource(if (callState.isSpeakerOn) R.string.btn_earpiece else R.string.btn_speaker),
                                        backgroundColor = if (callState.isSpeakerOn) accent else Color.White.copy(alpha = 0.14f),
                                        contentColor = if (callState.isSpeakerOn) Color(0xFF05131F) else Color.White,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleSpeaker()
                                        },
                                        sizeDp = 64,
                                        testTag = "overlay_speaker_button"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OngoingCallMiniBar(
    callState: ActiveCallState,
    visible: Boolean,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && callState.phase != CallPhase.IDLE && callState.phase != CallPhase.ENDED,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val accent = channelAccentColor(callState.channel)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable { onExpand() }
                .testTag("ongoing_call_mini_bar"),
            shape = RoundedCornerShape(18.dp),
            color = SignalMint.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, SignalMint.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        tint = SignalMint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = callState.peerName.ifBlank { callState.peerAddress },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (callState.phase == CallPhase.CONNECTED) {
                            "${formatDuration(callState.durationSeconds)} • ${stringResource(R.string.call_tap_to_return)}"
                        } else {
                            stringResource(R.string.call_tap_to_return)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = SignalMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mini_bar_mute_button")
                ) {
                    Icon(
                        imageVector = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = stringResource(if (callState.isMuted) R.string.btn_unmute else R.string.btn_mute),
                        tint = if (callState.isMuted) CallCrimson else MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CallCrimson)
                        .testTag("mini_bar_hangup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.btn_end_call),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallCircleAction(
    icon: ImageVector,
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    sizeDp: Int = 72,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(backgroundColor)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size((sizeDp * 0.42f).dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE2E8F0)
        )
    }
}
