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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sensecontrol.app.core.ControlSettings
import com.sensecontrol.app.ui.components.LabeledSlider
import com.sensecontrol.app.ui.components.SectionCard
import com.sensecontrol.app.ui.theme.BorderSubtle
import com.sensecontrol.app.ui.theme.EyeAccent
import com.sensecontrol.app.ui.theme.HandAccent
import com.sensecontrol.app.ui.theme.SurfaceCard
import com.sensecontrol.app.ui.theme.SurfaceCardAlt
import com.sensecontrol.app.ui.theme.TextPrimary
import com.sensecontrol.app.ui.theme.TextSecondary
import com.sensecontrol.app.ui.theme.VoiceAccent
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: ControlSettings,
    onUpdateSettings: ((ControlSettings) -> ControlSettings) -> Unit
) {
    val locales = listOf(
        "en-US" to "English (US)",
        "en-GB" to "English (UK)",
        "ur-PK" to "Urdu (Pakistan)",
        "en-IN" to "English (India)"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Fine-tune cursor speed, dwell timing, and voice locale",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Cursor & Feedback
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cursor & Feedback",
                        color = EyeAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    SettingSwitchRow(
                        title = "Floating Cursor Overlay",
                        subtitle = "Show pointer dot & dwell ring over all apps",
                        checked = settings.overlayEnabled,
                        accent = EyeAccent
                    ) { v -> onUpdateSettings { it.copy(overlayEnabled = v) } }

                    SettingSwitchRow(
                        title = "Dwell-to-Click",
                        subtitle = "Auto-tap when cursor stays still",
                        checked = settings.dwellClickEnabled,
                        accent = EyeAccent
                    ) { v -> onUpdateSettings { it.copy(dwellClickEnabled = v) } }

                    SettingSwitchRow(
                        title = "Haptic Vibration",
                        subtitle = "Light pulse when an action executes",
                        checked = settings.hapticFeedback,
                        accent = HandAccent
                    ) { v -> onUpdateSettings { it.copy(hapticFeedback = v) } }
                }
            }
        }

        // Tuning Sliders
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sensitivity & Timing",
                        color = HandAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LabeledSlider(
                        title = "Eye / Head Sensitivity",
                        valueLabel = String.format(Locale.US, "%.2fx", settings.cursorSensitivity),
                        value = settings.cursorSensitivity,
                        valueRange = 0.6f..2.2f,
                        accent = EyeAccent
                    ) { v -> onUpdateSettings { it.copy(cursorSensitivity = v) } }

                    LabeledSlider(
                        title = "Cursor Smoothing",
                        valueLabel = "${(settings.cursorSmoothing * 100).toInt()}%",
                        value = settings.cursorSmoothing,
                        valueRange = 0.1f..0.8f,
                        accent = HandAccent
                    ) { v -> onUpdateSettings { it.copy(cursorSmoothing = v) } }

                    LabeledSlider(
                        title = "Dwell Click Delay",
                        valueLabel = "${settings.dwellDelayMs} ms",
                        value = settings.dwellDelayMs.toFloat(),
                        valueRange = 600f..2400f,
                        accent = EyeAccent
                    ) { v -> onUpdateSettings { it.copy(dwellDelayMs = v.toInt()) } }

                    LabeledSlider(
                        title = "Eyes-Closed Pause Hold",
                        valueLabel = "${settings.eyesClosedHoldMs} ms",
                        value = settings.eyesClosedHoldMs.toFloat(),
                        valueRange = 900f..2500f,
                        accent = HandAccent
                    ) { v -> onUpdateSettings { it.copy(eyesClosedHoldMs = v.toInt()) } }
                }
            }
        }

        // Voice Language Selector
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Voice Recognition Language",
                        color = VoiceAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    locales.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (code, label) ->
                                val selected = settings.voiceLocale == code
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) VoiceAccent.copy(alpha = 0.18f) else SurfaceCardAlt
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) VoiceAccent else BorderSubtle,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            onUpdateSettings { it.copy(voiceLocale = code) }
                                        }
                                        .padding(vertical = 12.dp, horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) VoiceAccent else TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Tip: Use English (US) for Roman Urdu + English commands, or Urdu (Pakistan) for native Urdu script recognition.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceCard
            )
        )
    }
}
