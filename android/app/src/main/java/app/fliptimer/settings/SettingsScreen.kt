package app.fliptimer.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val Accent = Color(0xFFD71920)
private val PageBg = Color(0xFFF2F2F0)
private val TitleInk = Color(0xFF1A1A1A)
private val SubInk = Color(0xFF7A7A76)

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
                    drawRect(ink, topLeft = Offset(c.x - r * 0.13f, c.y - r), size = Size(r * 0.26f, r * 0.35f))
                }
            }
            drawCircle(ink, r * 0.72f, c, style = Stroke(r * 0.22f))
            drawCircle(ink, r * 0.2f, c)
        }
    }
}

/** A user-facing choice that maps to concrete parameter values. */
private class Choice<T>(val label: String, val value: T)

/** Pick the choice closest to the stored value, so custom/old values still highlight something. */
private fun <T> nearest(choices: List<Choice<T>>, distance: (T) -> Float): Int =
    choices.indices.minBy { distance(choices[it].value) }

private val HapticFeel = listOf(
    Choice("딸깍", HapticType.CLICK),
    Choice("톡", HapticType.TICK),
    Choice("툭", HapticType.LOW_TICK),
)
private val HapticStrength = listOf(Choice("약하게", 0.35f), Choice("보통", 0.7f), Choice("강하게", 1f))
private val DetentFeel = listOf(Choice("부드럽게", 0.2f), Choice("보통", 0.55f), Choice("딱딱하게", 0.9f))
private val Bounce = listOf(Choice("없음", 0f to 0f), Choice("살짝", 1.2f to 90f), Choice("크게", 2.6f to 150f))
private val Spin = listOf(Choice("짧게", 0.009f), Choice("보통", 0.0045f), Choice("길게", 0.002f))
private val WindSpeed = listOf(Choice("느리게", 0.75f), Choice("손가락과 같이", 1f), Choice("빠르게", 1.3f))

/**
 * Full-screen settings page in the style of a system settings app: grouped cards, plain-language
 * titles with one-line explanations, and segmented choices instead of raw numeric sliders.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    supportedHaptics: List<HapticType>,
    onChange: (Settings) -> Unit,
    onPreviewHaptic: (HapticSettings) -> Unit,
    onBack: () -> Unit,
) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Accent)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(PageBg)
                .clickable(remember { MutableInteractionSource() }, indication = null) {} // swallow taps
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) { Text("‹", fontSize = 30.sp, color = TitleInk) }
                Text("설정", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = TitleInk)
            }
            Spacer(Modifier.height(8.dp))

            val h = settings.haptic
            val hapticOn = h.type != HapticType.OFF
            fun setHaptic(next: HapticSettings) {
                onChange(settings.copy(haptic = next))
                onPreviewHaptic(next)
            }

            GroupTitle("진동")
            Card {
                SwitchRow(
                    title = "감을 때 진동",
                    subtitle = "1분 눈금을 지날 때마다 손끝에 진동이 와요",
                    checked = hapticOn,
                    onCheckedChange = { on ->
                        setHaptic(h.copy(type = if (on) HapticType.CLICK else HapticType.OFF))
                    },
                )
                if (hapticOn) {
                    Divider()
                    val feels = HapticFeel.filter { it.value in supportedHaptics }
                    ChoiceRow(
                        title = "진동 느낌",
                        subtitle = "딸깍: 또렷하게  ·  톡: 가볍게  ·  툭: 묵직하게",
                        choices = feels,
                        selected = feels.indexOfFirst { it.value == h.type }.coerceAtLeast(0),
                        onSelect = { setHaptic(h.copy(type = feels[it].value)) },
                    )
                    Divider()
                    ChoiceRow(
                        title = "진동 세기",
                        subtitle = "고르면 바로 한 번 울려요",
                        choices = HapticStrength,
                        selected = nearest(HapticStrength) { abs(it - h.scale) },
                        onSelect = { setHaptic(h.copy(scale = HapticStrength[it].value)) },
                    )
                }
            }

            val f = settings.feel
            GroupTitle("다이얼 감기")
            Card {
                ChoiceRow(
                    title = "눈금 걸림",
                    subtitle = "돌릴 때 1분 눈금에 다이얼이 걸리는 정도",
                    choices = DetentFeel,
                    selected = nearest(DetentFeel) { abs(it - f.detentStrength) },
                    onSelect = { onChange(settings.copy(feel = f.copy(detentStrength = DetentFeel[it].value))) },
                )
                Divider()
                ChoiceRow(
                    title = "눈금 튕김",
                    subtitle = "눈금을 넘을 때 다이얼이 살짝 튕기는 움직임",
                    choices = Bounce,
                    selected = nearest(Bounce) { abs(it.first - f.overshootDeg) },
                    onSelect = {
                        val (deg, ms) = Bounce[it].value
                        onChange(settings.copy(feel = f.copy(overshootDeg = deg, overshootMs = ms)))
                    },
                )
                Divider()
                ChoiceRow(
                    title = "튕긴 뒤 회전",
                    subtitle = "세게 튕기고 손을 떼면 관성으로 더 돌아가는 정도",
                    choices = Spin,
                    selected = nearest(Spin) { abs(it - f.inertiaFriction) },
                    onSelect = { onChange(settings.copy(feel = f.copy(inertiaFriction = Spin[it].value))) },
                )
                Divider()
                ChoiceRow(
                    title = "감는 속도",
                    subtitle = "손가락을 움직인 만큼 다이얼이 도는 비율",
                    choices = WindSpeed,
                    selected = nearest(WindSpeed) { abs(it - f.dragRatio) },
                    onSelect = { onChange(settings.copy(feel = f.copy(dragRatio = WindSpeed[it].value))) },
                )
            }

            Spacer(Modifier.height(16.dp))
            Card {
                Text(
                    "기본값으로 되돌리기",
                    color = Accent,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChange(Settings()) }
                        .padding(vertical = 16.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, fontSize = 14.sp, color = SubInk, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp))) { content() }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Color(0xFFEDEDEA)))
}

@Composable
private fun RowText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, fontSize = 16.sp, color = TitleInk)
        Text(subtitle, fontSize = 14.sp, color = SubInk, lineHeight = 19.sp)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedTrackColor = Accent))
    }
}

@Composable
private fun <T> ChoiceRow(title: String, subtitle: String, choices: List<Choice<T>>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        RowText(title, subtitle)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().background(Color(0xFFF1F1EF), RoundedCornerShape(12.dp)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            choices.forEachIndexed { i, c ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .background(if (on) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                        .then(if (on) Modifier.border(1.dp, Color(0xFFE2E2DF), RoundedCornerShape(10.dp)) else Modifier)
                        .clickable { onSelect(i) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        c.label,
                        fontSize = 14.sp,
                        color = if (on) TitleInk else SubInk,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
