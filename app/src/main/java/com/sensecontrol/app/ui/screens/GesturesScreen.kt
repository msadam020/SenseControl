package com.sensecontrol.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sensecontrol.app.core.ControlSettings
import com.sensecontrol.app.ui.components.GestureMappingRow
import com.sensecontrol.app.ui.components.SectionCard
import com.sensecontrol.app.ui.theme.BorderSubtle
import com.sensecontrol.app.ui.theme.EyeAccent
import com.sensecontrol.app.ui.theme.HandAccent
import com.sensecontrol.app.ui.theme.SurfaceCardAlt
import com.sensecontrol.app.ui.theme.TextPrimary
import com.sensecontrol.app.ui.theme.TextSecondary
import com.sensecontrol.app.ui.theme.VoiceAccent

@Composable
fun GesturesScreen(
    settings: ControlSettings,
    onUpdateSettings: ((ControlSettings) -> ControlSettings) -> Unit,
    onResetDefaults: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Gesture Map",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Customize what each eye & hand gesture triggers",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onResetDefaults) {
                    Text("Reset", color = EyeAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Eye Gestures Card
        item {
            SectionCard {
                Column {
                    Text(
                        text = "Eye Gestures",
                        color = EyeAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    GestureMappingRow(
                        gestureTitle = "Double Blink",
                        gestureHint = "Blink both eyes twice quickly",
                        selectedAction = settings.eyeDoubleBlink,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeDoubleBlink = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Left Wink",
                        gestureHint = "Hold left eye closed briefly",
                        selectedAction = settings.eyeLeftWink,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeLeftWink = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Right Wink",
                        gestureHint = "Hold right eye closed briefly",
                        selectedAction = settings.eyeRightWink,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeRightWink = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Look Up",
                        gestureHint = "Glance upward briefly",
                        selectedAction = settings.eyeLookUp,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeLookUp = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Look Down",
                        gestureHint = "Glance downward briefly",
                        selectedAction = settings.eyeLookDown,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeLookDown = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Long Eyes Close",
                        gestureHint = "Hold both eyes shut (${settings.eyesClosedHoldMs}ms)",
                        selectedAction = settings.eyeLongClose,
                        accent = EyeAccent
                    ) { action -> onUpdateSettings { it.copy(eyeLongClose = action) } }
                }
            }
        }

        // Hand Gestures Card
        item {
            SectionCard {
                Column {
                    Text(
                        text = "Hand Gestures",
                        color = HandAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    GestureMappingRow(
                        gestureTitle = "Index Finger Up",
                        gestureHint = "Move index finger upward (Scroll Mode)",
                        selectedAction = settings.handIndexUp,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handIndexUp = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Index Finger Down",
                        gestureHint = "Move index finger downward (Scroll Mode)",
                        selectedAction = settings.handIndexDown,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handIndexDown = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Pinch (Thumb + Index)",
                        gestureHint = "Bring tips together to trigger action",
                        selectedAction = settings.handPinch,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handPinch = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Peace Sign Up",
                        gestureHint = "Move 2 fingers upward",
                        selectedAction = settings.handPeaceUp,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handPeaceUp = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Peace Sign Down",
                        gestureHint = "Move 2 fingers downward",
                        selectedAction = settings.handPeaceDown,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handPeaceDown = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Swipe Left",
                        gestureHint = "Quick hand sweep to the left",
                        selectedAction = settings.handSwipeLeft,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handSwipeLeft = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Swipe Right",
                        gestureHint = "Quick hand sweep to the right",
                        selectedAction = settings.handSwipeRight,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handSwipeRight = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Thumbs Up",
                        gestureHint = "Hold thumb up",
                        selectedAction = settings.handThumbsUp,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handThumbsUp = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Thumbs Down",
                        gestureHint = "Hold thumb down",
                        selectedAction = settings.handThumbsDown,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handThumbsDown = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Closed Fist",
                        gestureHint = "Hold fist for 0.75s",
                        selectedAction = settings.handFist,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handFist = action) } }
                    HorizontalDivider(color = BorderSubtle)
                    GestureMappingRow(
                        gestureTitle = "Open Palm",
                        gestureHint = "Hold open hand for ~1s",
                        selectedAction = settings.handOpenPalm,
                        accent = HandAccent
                    ) { action -> onUpdateSettings { it.copy(handOpenPalm = action) } }
                }
            }
        }

        // Voice Command Reference Card
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Voice Commands (English & Roman Urdu)",
                        color = VoiceAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    val commands = listOf(
                        "Tap / Click / Dabao" to "Tap at cursor",
                        "Scroll down / Neeche" to "Scroll page down",
                        "Scroll up / Upar" to "Scroll page up",
                        "Back / Peeche / Wapis" to "Go back",
                        "Home / Ghar" to "Home screen",
                        "Volume up / Awaz barhao" to "Raise volume",
                        "Volume down / Awaz kam" to "Lower volume",
                        "Screenshot" to "Take screenshot",
                        "Recent apps" to "Open app switcher",
                        "Notifications" to "Pull down shade",
                        "Lock screen" to "Lock device",
                        "Pause / Ruko · Resume / Chalu" to "Toggle tracking",
                        "Open YouTube / WhatsApp kholo" to "Launch any app"
                    )
                    commands.forEach { (phrase, effect) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceCardAlt)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = phrase, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text(text = effect, color = VoiceAccent, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
