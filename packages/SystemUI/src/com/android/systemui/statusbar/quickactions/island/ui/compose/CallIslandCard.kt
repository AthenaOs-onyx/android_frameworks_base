/*
 * Copyright (C) 2026 The PenguinOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.quickactions.island.ui.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.ObsidianActiveTintBg
import com.android.systemui.axdynamicbar.shared.ObsidianActiveTintFg
import com.android.systemui.axdynamicbar.shared.ObsidianBg
import com.android.systemui.axdynamicbar.shared.ObsidianCapsuleShape
import com.android.systemui.axdynamicbar.shared.ObsidianIconBtnBg
import com.android.systemui.axdynamicbar.shared.ObsidianMaxWidth
import com.android.systemui.axdynamicbar.shared.ObsidianOnCard
import com.android.systemui.axdynamicbar.shared.ObsidianSecondary
import com.android.systemui.axdynamicbar.shared.formatElapsedTime
import com.android.systemui.axdynamicbar.shared.toScaledBitmap
import com.android.systemui.res.R
import com.android.systemui.statusbar.quickactions.island.shared.toSendAction
import kotlinx.coroutines.delay

private val CallButtonSize = 36.dp
private val CallIncomingButtonSize = 40.dp
private val CallEndRed = Color(0xFFEF4444)
private val CallAnswerGreen = Color(0xFF22C55E)
private val CallMintText = Color(0xFF4ADE80)
private val CallOnAnswerGreen = Color(0xFF052E16)

/** Compact Fluid Obsidian Capsule for incoming and ongoing calls. */
@Composable
fun CallIslandCard(event: IslandEvent.Call, modifier: Modifier = Modifier) {
    val incoming = event.callType == "Phone:incoming"
    val name = event.callerName ?: event.number ?: stringResource(R.string.ax_dynamic_bar_call)
    val onAnswer = event.controls.answer.toSendAction()
    val onDecline = event.controls.decline.toSendAction()
    val onEnd = event.controls.hangUp.toSendAction()
    val onSpeaker = event.controls.speaker.toSendAction()
    val onMute = event.controls.mute.toSendAction()
    val onOpen = event.sbn.notification.contentIntent.toSendAction()

    val aura = remember { CallAnswerGreen.copy(alpha = 0.24f) }
    val rimBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.03f),
            )
        )
    }

    Row(
        modifier =
            modifier
                .widthIn(min = 336.dp, max = ObsidianMaxWidth)
                .shadow(
                    elevation = 24.dp,
                    shape = ObsidianCapsuleShape,
                    ambientColor = Color.Black,
                    spotColor = Color.Black,
                )
                .clip(ObsidianCapsuleShape)
                .background(ObsidianBg)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(aura, Color.Transparent),
                            center = Offset(size.width * 0.20f, 0f),
                            radius = size.width * 0.62f,
                        ),
                        radius = size.width * 0.62f,
                        center = Offset(size.width * 0.20f, 0f),
                    )
                }
                .border(1.dp, rimBrush, ObsidianCapsuleShape)
                .then(
                    if (onOpen != null) Modifier.clickable(onClick = onOpen)
                    else Modifier
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CallAvatar(event, name, size = 46.dp)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val isLiveDuration = event.connected && event.callStartTimeMs > 0L
            Text(
                text = callSubtitle(event, incoming),
                color = if (isLiveDuration) CallMintText else ObsidianSecondary,
                fontSize = 12.sp,
                fontWeight = if (isLiveDuration) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = if (isLiveDuration) FontFamily.Monospace else FontFamily.Default,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (incoming) {
                onDecline?.let {
                    CallFilledButton(
                        icon = Icons.Filled.CallEnd,
                        label = stringResource(R.string.ax_dynamic_bar_call_decline),
                        color = CallEndRed,
                        iconTint = Color.White,
                        size = CallIncomingButtonSize,
                        onClick = it,
                    )
                }
                onAnswer?.let {
                    CallFilledButton(
                        icon = Icons.Filled.Call,
                        label = stringResource(R.string.ax_dynamic_bar_call_answer),
                        color = CallAnswerGreen,
                        iconTint = CallOnAnswerGreen,
                        size = CallIncomingButtonSize,
                        onClick = it,
                    )
                }
            } else {
                CallToggleButton(
                    icon = if (event.controls.muted == true) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = stringResource(R.string.ax_dynamic_bar_call_mute),
                    on = event.controls.muted == true,
                    onClick = onMute,
                )
                CallToggleButton(
                    icon = Icons.Filled.VolumeUp,
                    label = stringResource(R.string.ax_dynamic_bar_call_speaker),
                    on = event.controls.speakerOn == true,
                    onClick = onSpeaker,
                )
                onEnd?.let {
                    CallFilledButton(
                        icon = Icons.Filled.CallEnd,
                        label = stringResource(R.string.ax_dynamic_bar_call_end),
                        color = CallEndRed,
                        iconTint = Color.White,
                        size = CallButtonSize,
                        onClick = it,
                    )
                }
            }
        }
    }
}

@Composable
private fun callSubtitle(event: IslandEvent.Call, incoming: Boolean): String =
    when {
        event.connected && event.callStartTimeMs > 0L -> rememberCallDurationText(event.callStartTimeMs)
        incoming ->
            event.number?.takeIf { it != event.callerName }
                ?: stringResource(R.string.ax_dynamic_bar_incoming_call)
        else -> stringResource(R.string.ax_dynamic_bar_call_calling)
    }

@Composable
private fun rememberCallDurationText(startTimeMs: Long): String {
    var elapsedMs by remember(startTimeMs) {
        mutableLongStateOf((System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L))
    }
    LaunchedEffect(startTimeMs) {
        while (true) {
            delay(1_000L)
            elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        }
    }
    return formatElapsedTime(elapsedMs)
}

@Composable
private fun CallAvatar(event: IslandEvent.Call, name: String, size: Dp) {
    Box(
        modifier =
            Modifier.size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFF0EA5E9)))),
        contentAlignment = Alignment.Center,
    ) {
        val photo = event.callerPhoto
        val initials = initialsOf(name)
        when {
            photo != null ->
                Image(
                    bitmap = photo.toScaledBitmap(size),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size),
                )
            initials != null ->
                Text(
                    initials,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            else ->
                Icon(
                    Icons.Filled.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.45f),
                )
        }
    }
}

private fun initialsOf(name: String): String? {
    val words = name.split(' ', '-', '_').filter { it.firstOrNull()?.isLetter() == true }
    if (words.isEmpty()) return null
    return words.take(2).joinToString("") { it.first().uppercase() }
}

@Composable
private fun CallToggleButton(
    icon: ImageVector,
    label: String,
    on: Boolean,
    onClick: (() -> Unit)?,
) {
    Box(
        modifier =
            Modifier.size(CallButtonSize)
                .alpha(if (onClick == null) 0.35f else 1f)
                .clip(CircleShape)
                .background(if (on) ObsidianActiveTintBg else ObsidianIconBtnBg)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Switch, onClick = onClick)
                    } else {
                        Modifier
                    }
                )
                .semantics {
                    role = Role.Switch
                    contentDescription = label
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (on) ObsidianActiveTintFg else Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CallFilledButton(
    icon: ImageVector,
    label: String,
    color: Color,
    iconTint: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier.size(size)
                .clip(CircleShape)
                .background(color)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}
