package com.sensecontrol.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sensecontrol.app.core.ControlSettings
import com.sensecontrol.app.core.InputSource
import com.sensecontrol.app.core.RuntimeStatus
import com.sensecontrol.app.ui.components.LiveCursorPreviewPad
import com.sensecontrol.app.ui.components.ModeToggleRow
import com.sensecontrol.app.ui.components.PermissionCheckRow
import com.sensecontrol.app.ui.components.SectionCard
import com.sensecontrol.app.ui.theme.AmberAccent
import com.sensecontrol.app.ui.theme.BorderSubtle
import com.sensecontrol.app.ui.theme.DangerAccent
import com.sensecontrol.app.ui.theme.EyeAccent
import com.sensecontrol.app.ui.theme.HandAccent
import com.sensecontrol.app.ui.theme.SurfaceCardAlt
import com.sensecontrol.app.ui.theme.TextPrimary
import com.sensecontrol.app.ui.theme.TextSecondary
import com.sensecontrol.app.ui.theme.VoiceAccent

@Composable
fun HomeScreen(
    settings: ControlSettings,
    status: RuntimeStatus,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleService: () -> Unit,
    onTogglePause: () -> Unit,
    onRecalibrate: () -> Unit,
    onUpdateSettings: ((ControlSettings) -> ControlSettings) -> Unit,
    onClearEvents: () -> Unit
) {
    val activeAccent = when {
        status.isPaused -> AmberAccent
        status.activeSource == InputSource.HAND -> HandAccent
        status.activeSource == InputSource.VOICE -> VoiceAccent
        else -> EyeAccent
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SenseControl",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Eye · Hand · Voice Mobile Controller",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
                if (status.isServiceRunning) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(activeAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (status.isPaused) "PAUSED" else "${status.cameraFps} FPS",
                            color = activeAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Hero Master Control Card
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !status.isServiceRunning -> TextSecondary
                                        status.isPaused -> AmberAccent
                                        else -> VoiceAccent
                                    }
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                !status.isServiceRunning -> "Ready to start"
                                status.isPaused -> "Tracking paused"
                                else -> "Controlling phone live"
                            },
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!status.errorMessage.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DangerAccent.copy(alpha = 0.14f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = status.errorMessage,
                                color = DangerAccent,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleService,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (status.isServiceRunning) DangerAccent else EyeAccent,
                                contentColor = Color(0xFF06131F)
                            )
                        ) {
                            Icon(
                                imageVector = if (status.isServiceRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (status.isServiceRunning) "Stop Control" else "Start Control",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (status.isServiceRunning) {
                            OutlinedButton(
                                onClick = onTogglePause,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = if (status.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = "Pause or resume",
                                    tint = AmberAccent
                                )
                            }
                            OutlinedButton(
                                onClick = onRecalibrate,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusStrong,
                                    contentDescription = "Recalibrate eye center",
                                    tint = EyeAccent
                                )
                            }
                        }
                    }

                    // Live readout chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReadoutChip("Eye", status.lastEyeGesture, EyeAccent, Modifier.weight(1f))
                        ReadoutChip("Hand", status.lastHandGesture, HandAccent, Modifier.weight(1f))
                        ReadoutChip("Voice", status.lastVoiceCommand, VoiceAccent, Modifier.weight(1f))
                    }
                }
            }
        }

        // Permissions / Setup Checklist
        val needsSetup = !hasCameraPermission || !hasMicPermission ||
            !hasNotificationPermission || !status.isAccessibilityConnected
        if (needsSetup) {
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quick Setup",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        PermissionCheckRow(
                            title = "Camera & Microphone",
                            subtitle = "Required for eye, hand, and voice tracking",
                            granted = hasCameraPermission && hasMicPermission && hasNotificationPermission,
                            onClick = onRequestPermissions
                        )
                        PermissionCheckRow(
                            title = "Accessibility Service",
                            subtitle = "Lets SenseControl tap, scroll, and show cursor across apps",
                            granted = status.isAccessibilityConnected,
                            onClick = onOpenAccessibilitySettings
                        )
                    }
                }
            }
        }

        // Mode toggles
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Input Modes",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    ModeToggleRow(
                        icon = Icons.Rounded.RemoveRedEye,
                        title = "Eye Gestures",
                        subtitle = "Gaze cursor, double blink, wink & look scroll",
                        accent = EyeAccent,
                        checked = settings.eyeEnabled,
                        liveBadge = if (status.eyeFaceDetected) "FACE" else null,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(eyeEnabled = enabled) }
                        }
                    )
                    ModeToggleRow(
                        icon = Icons.Rounded.PanTool,
                        title = "Hand Gestures",
                        subtitle = if (settings.handIndexScrollMode) {
                            "Index finger UP = Scroll Up, DOWN = Scroll Down"
                        } else {
                            "Point cursor, pinch tap, peace scroll, swipe & fist"
                        },
                        accent = HandAccent,
                        checked = settings.handEnabled,
                        liveBadge = if (status.handDetected) {
                            if (settings.handIndexScrollMode) "SCROLL" else "HAND"
                        } else null,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(handEnabled = enabled) }
                        }
                    )
                    if (settings.handEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val scrollSelected = settings.handIndexScrollMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (scrollSelected) HandAccent.copy(alpha = 0.22f) else SurfaceCardAlt
                                    )
                                    .border(
                                        1.dp,
                                        if (scrollSelected) HandAccent else BorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onUpdateSettings { it.copy(handIndexScrollMode = true) }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "☝️ Index Scroll ↑↓",
                                    color = if (scrollSelected) HandAccent else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (!scrollSelected) HandAccent.copy(alpha = 0.22f) else SurfaceCardAlt
                                    )
                                    .border(
                                        1.dp,
                                        if (!scrollSelected) HandAccent else BorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onUpdateSettings { it.copy(handIndexScrollMode = false) }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cursor Mode",
                                    color = if (!scrollSelected) HandAccent else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    ModeToggleRow(
                        icon = Icons.Rounded.Mic,
                        title = "Voice Control",
                        subtitle = "English & Roman Urdu commands + app launcher",
                        accent = VoiceAccent,
                        checked = settings.voiceEnabled,
                        liveBadge = if (status.isVoiceListening) "MIC" else null,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(voiceEnabled = enabled) }
                        }
                    )
                }
            }
        }

        // Live cursor radar preview
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Cursor Preview",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Last: ${status.lastAction}",
                            color = activeAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    LiveCursorPreviewPad(
                        cursorX = status.cursorX,
                        cursorY = status.cursorY,
                        accent = activeAccent
                    )
                }
            }
        }

        // Recent Activity
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Activity Log",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (status.events.isNotEmpty()) {
                    TextButton(onClick = onClearEvents) {
                        Text("Clear", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (status.events.isEmpty()) {
            item {
                Text(
                    text = "No events yet. Start control and blink, pinch, or say a command.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(status.events.take(8)) { event ->
                val color = when (event.source) {
                    InputSource.EYE -> EyeAccent
                    InputSource.HAND -> HandAccent
                    InputSource.VOICE -> VoiceAccent
                    InputSource.NONE -> TextSecondary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCardAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.timestamp,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = event.source.label,
                        color = color,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = event.message,
                        color = TextPrimary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ReadoutChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCardAlt)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}
