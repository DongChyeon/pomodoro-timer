package app.fliptimer.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fliptimer.dial.FeelParams

private val Accent = Color(0xFFD71920)

/** Subtle gear printed on the face plate (bottom-left: free of the dial and the bottom-right cameras). */
@Composable
fun SettingsButton(size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.62f)) {
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val r = this.size.minDimension / 2
            val ink = Color(0xFF9A9A96)
            for (i in 0 until 8) {
                rotate(i * 45f, c) {
                    drawRect(ink, topLeft = Offset(c.x - r * 0.13f, c.y - r), size = androidx.compose.ui.geometry.Size(r * 0.26f, r * 0.35f))
                }
            }
            drawCircle(ink, r * 0.72f, c, style = Stroke(r * 0.22f))
            drawCircle(ink, r * 0.2f, c)
        }
    }
}

@Composable
fun SettingsSheet(
    settings: Settings,
    supportedHaptics: List<HapticType>,
    onChange: (Settings) -> Unit,
    onTestHaptic: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Accent, secondaryContainer = Color(0xFFFFE3E1))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .background(Color(0xFFFBFBFA), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .clickable(remember { MutableInteractionSource() }, indication = null) {} // swallow taps
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("조작감 설정", fontSize = 17.sp, color = Color(0xFF1A1A1A))
                    Box(
                        Modifier.size(32.dp).background(Color(0xFFEDEDEA), CircleShape).clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", fontSize = 14.sp, color = Color(0xFF555555)) }
                }

                Section("햅틱")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HapticType.entries.filter { it in supportedHaptics }.forEach { t ->
                        FilterChip(
                            selected = settings.haptic.type == t,
                            onClick = { onChange(settings.copy(haptic = settings.haptic.copy(type = t))) },
                            label = { Text(t.label, fontSize = 14.sp) },
                        )
                    }
                }
                Labeled("세기", settings.haptic.scale, 0.05f..1f) {
                    onChange(settings.copy(haptic = settings.haptic.copy(scale = it)))
                }
                OutlinedButton(onClick = onTestHaptic) { Text("진동 테스트", fontSize = 14.sp) }

                Section("다이얼")
                val f = settings.feel
                fun set(block: FeelParams.() -> FeelParams) = onChange(settings.copy(feel = f.block()))
                Labeled("디텐트 강도", f.detentStrength, 0f..1f) { v -> set { copy(detentStrength = v) } }
                Labeled("오버슈트 (°)", f.overshootDeg, 0f..4f) { v -> set { copy(overshootDeg = v) } }
                Labeled("오버슈트 시간 (ms)", f.overshootMs, 0f..300f) { v -> set { copy(overshootMs = v) } }
                Labeled("관성 마찰", f.inertiaFriction, 0.001f..0.02f, digits = 4) { v -> set { copy(inertiaFriction = v) } }
                Labeled("드래그 비율", f.dragRatio, 0.5f..1.5f) { v -> set { copy(dragRatio = v) } }

                OutlinedButton(onClick = { onChange(Settings()) }, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
                    Text("기본값으로", fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 14.sp, color = Accent, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Labeled(label: String, value: Float, range: ClosedFloatingPointRange<Float>, digits: Int = 2, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 14.sp, color = Color(0xFF333333))
            Text("%.${digits}f".format(value), fontSize = 14.sp, color = Color(0xFF777777))
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors())
    }
}
