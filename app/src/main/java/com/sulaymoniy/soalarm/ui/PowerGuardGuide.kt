package com.sulaymoniy.soalarm.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.settings.Protection
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** The steps of turning on the power-off protection (only the ones that apply to this phone). */
enum class GuideStep { RESTRICTED, OPEN, FIND, TURN_ON }

object PowerGuide {
    fun isSamsung(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    /**
     * Android 13+ blocks accessibility services of apps that didn't come from an app store
     * ("Restricted setting") until the user allows it in App info.
     */
    fun needsRestrictedStep(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val installer = runCatching { context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName }.getOrNull()
        return installer != "com.android.vending"
    }

    fun steps(context: Context): List<GuideStep> = buildList {
        if (needsRestrictedStep(context)) add(GuideStep.RESTRICTED)
        add(GuideStep.OPEN)
        add(GuideStep.FIND)
        add(GuideStep.TURN_ON)
    }
}

/**
 * Full-screen, step-by-step guide for "Prevent power-off": a progress bar, one drawn phone screen
 * per step with the exact thing to tap, one short line and a big button. Swipe or "Next" to move
 * on. When the user comes back from Android's settings, it checks the service: ✓ with a cheering
 * Bubo, or "Not on yet" with a way back to the step they were on. Used from Settings, the alarm
 * editor, onboarding and the Reliability screen. [onDone] gets true when the protection is on.
 */
@Composable
fun PowerGuardGuide(onDone: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val steps = remember { PowerGuide.steps(context) }
    val samsung = remember { PowerGuide.isSamsung() }
    val pager = rememberPagerState(initialPage = prefs.powerGuideStep.coerceIn(0, steps.size - 1)) { steps.size }
    val scope = rememberCoroutineScope()
    var leftForSettings by rememberSaveable { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var why by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { prefs.powerGuideStep = pager.currentPage }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (leftForSettings) {
            leftForSettings = false
            result = Protection.isPowerGuardServiceEnabled(context)
            if (result == true) {
                prefs.preventPowerOff = true
                prefs.powerGuideStep = 0
            }
        }
    }
    fun open(intent: Intent) {
        // Going on means the user agreed to the protection (and its disclosure, shown on step 1).
        prefs.preventPowerOff = true
        leftForSettings = true
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    val accessibility = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    Dialog(onDismissRequest = { onDone(Protection.isPowerGuardServiceEnabled(context)) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NoSharedTransitions {
            Box(Modifier.fillMaxSize().background(NightGradient)) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
                    when (result) {
                        true -> GuideResult(ok = true, onButton = { onDone(true) }, button = str(R.string.done))
                        false -> GuideResult(
                            ok = false,
                            onButton = { result = null },
                            button = str(R.string.pg_back_to_step, pager.currentPage + 1),
                        )
                        null -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(str(R.string.pg_step_x_of_y, pager.currentPage + 1, steps.size), color = TextSoft, fontSize = 13.sp)
                                    LinearProgressIndicator(
                                        progress = { (pager.currentPage + 1) / steps.size.toFloat() },
                                        color = FirstLight,
                                        trackColor = DividerNavy,
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp),
                                    )
                                }
                                TextButton(onClick = { onDone(Protection.isPowerGuardServiceEnabled(context)) }) { Text(str(R.string.close), color = TextSoft) }
                            }
                            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                                val step = steps[page]
                                Column(Modifier.fillMaxSize().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(stepTitle(step), color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        val h = maxHeight
                                        GuideIllustration(step, samsung, Modifier.height(h).width(h * 0.52f))
                                    }
                                    Text(stepLine(step, samsung), color = TextSoft, fontSize = 15.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    if (step == GuideStep.OPEN) {
                                        TextButton(onClick = { why = true }) { Text(str(R.string.pg_why), color = FirstLight) }
                                    }
                                }
                            }
                            val step = steps[pager.currentPage]
                            Button(
                                onClick = {
                                    when (step) {
                                        GuideStep.RESTRICTED -> open(appInfo)
                                        GuideStep.FIND -> scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                                        GuideStep.OPEN, GuideStep.TURN_ON -> open(accessibility)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                            ) {
                                Text(
                                    when (step) {
                                        GuideStep.RESTRICTED -> str(R.string.pg_open_app_info)
                                        GuideStep.FIND -> str(R.string.pg_next)
                                        GuideStep.OPEN, GuideStep.TURN_ON -> str(R.string.pg_open_settings)
                                    },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (pager.currentPage < steps.size - 1 && step != GuideStep.FIND) {
                                TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                    Text(str(R.string.pg_next) + " ›", color = TextSoft)
                                }
                            }
                        }
                    }
                }
            }
            if (why) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { why = false },
                    title = { Text(str(R.string.prevent_power_off)) },
                    text = { Text(str(R.string.pg_why_text)) },
                    confirmButton = { TextButton(onClick = { why = false }) { Text(str(R.string.got_it)) } },
                )
            }
        }
    }
}

private fun stepTitle(step: GuideStep) = when (step) {
    GuideStep.RESTRICTED -> str(R.string.pg_restricted_title)
    GuideStep.OPEN -> str(R.string.pg_open_title)
    GuideStep.FIND -> str(R.string.pg_find_title)
    GuideStep.TURN_ON -> str(R.string.pg_turn_title)
}

private fun stepLine(step: GuideStep, samsung: Boolean) = when (step) {
    GuideStep.RESTRICTED -> str(R.string.pg_restricted_line)
    GuideStep.OPEN -> str(R.string.pg_open_line)
    GuideStep.FIND -> str(if (samsung) R.string.pg_find_line_samsung else R.string.pg_find_line_other)
    GuideStep.TURN_ON -> str(R.string.pg_turn_line)
}

/** ✓ with a cheering Bubo, or "Not on yet" with a sleepy one. */
@Composable
private fun GuideResult(ok: Boolean, onButton: () -> Unit, button: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Bubo(if (ok) BuboMood.CHEERING else BuboMood.THINKING, 180.dp)
        Text(str(if (ok) R.string.pg_done_title else R.string.pg_not_yet_title), color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (!ok) Text(str(R.string.pg_not_yet_line), color = TextSoft, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onButton, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(button, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

// ---- The drawn phone screens ----

private val Screen = Color(0xFF151B2E)
private val Bar = Color(0xFF232B45)
private val Row = Color(0xFF1D2540)
private val Ink2 = Color(0xFFDDE3F0)
private val Muted = Color(0xFF8C95AD)
private val Glow = Color(0xFFF4B183)
private val Skin = Color(0xFFF2C6A2)

/** A simplified, generic phone screen for [step] (Samsung or other Android), with a tapping finger. */
@Composable
fun GuideIllustration(step: GuideStep, samsung: Boolean, modifier: Modifier = Modifier, animate: Boolean = true) {
    val reduce = rememberReduceMotion()
    val t: State<Float> = if (animate && !reduce) {
        rememberInfiniteTransition(label = "guide").animateFloat(0f, 1f, infiniteRepeatable(tween(4_200, easing = LinearEasing), RepeatMode.Restart), label = "t")
    } else {
        // Still: the moment the main target is tapped.
        remember { mutableFloatStateOf(0.82f) }
    }
    val tm = rememberTextMeasurer()
    val labels = GuideLabels.current()
    Canvas(modifier.semantics { contentDescription = stepTitle(step) }.clearAndSetSemantics { contentDescription = stepTitle(step) }) {
        phoneFrame()
        val p = t.value
        when (step) {
            GuideStep.RESTRICTED -> restricted(p, tm, labels)
            GuideStep.OPEN -> openAccessibility(p, tm, labels)
            GuideStep.FIND -> findApp(p, tm, labels, samsung)
            GuideStep.TURN_ON -> turnOn(p, tm, labels)
        }
    }
}

/** Texts drawn in the screens, in the app's language. */
private class GuideLabels(
    val appName: String, val appInfo: String, val allowRestricted: String, val settings: String, val accessibility: String,
    val installedApps: String, val downloadedApps: String, val allow: String, val deny: String,
    val vision: String, val hearing: String, val display: String, val sound: String, val battery: String, val confirm: String,
) {
    companion object {
        fun current() = GuideLabels(
            str(R.string.app_name), str(R.string.pg_lbl_app_info), str(R.string.pg_lbl_allow_restricted), str(R.string.pg_lbl_settings),
            str(R.string.pg_lbl_accessibility), str(R.string.pg_lbl_installed_apps), str(R.string.pg_lbl_downloaded_apps),
            str(R.string.pg_lbl_allow), str(R.string.pg_lbl_deny), str(R.string.pg_lbl_vision), str(R.string.pg_lbl_hearing),
            str(R.string.pg_lbl_display), str(R.string.pg_lbl_sound), str(R.string.pg_lbl_battery), str(R.string.pg_lbl_confirm),
        )
    }
}

private fun seg(p: Float, a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f)

/** The phone: dark body, the screen inside, a little camera dot. Content draws in screen units. */
private fun DrawScope.phoneFrame() {
    val w = size.width
    val h = size.height
    drawRoundRect(Color(0xFF0A0F1F), cornerRadius = CornerRadius(w * 0.12f))
    drawRoundRect(Color(0xFF3A4570), cornerRadius = CornerRadius(w * 0.12f), style = Stroke(w * 0.012f))
    drawRoundRect(Screen, Offset(w * 0.04f, h * 0.025f), Size(w * 0.92f, h * 0.95f), CornerRadius(w * 0.09f))
    drawCircle(Color(0xFF2A3355), w * 0.018f, Offset(w * 0.5f, h * 0.045f))
}

private val DrawScope.sx get() = size.width * 0.04f
private val DrawScope.sw get() = size.width * 0.92f
private fun DrawScope.y(f: Float) = size.height * (0.025f + 0.95f * f)

private fun DrawScope.text(tm: TextMeasurer, s: String, x: Float, cy: Float, px: Float, color: Color = Ink2, bold: Boolean = false, maxW: Float = sw * 0.8f) {
    val r = tm.measure(s, TextStyle(color = color, fontSize = px.toSp(), fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis, constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxW.toInt().coerceAtLeast(1)))
    drawText(r, topLeft = Offset(x, cy - r.size.height / 2f))
}

/** A screen title bar with [title]. */
private fun DrawScope.titleBar(tm: TextMeasurer, title: String) {
    text(tm, "‹", sx + sw * 0.05f, y(0.08f), size.width * 0.07f, Muted)
    text(tm, title, sx + sw * 0.14f, y(0.08f), size.width * 0.06f, Ink2, bold = true)
}

/** A list row; [glow] highlights it as the thing to tap. Returns its centre. */
private fun DrawScope.row(tm: TextMeasurer, label: String, top: Float, glow: Float = 0f, icon: Color = Muted): Offset {
    val l = sx + sw * 0.05f
    val wR = sw * 0.9f
    val hR = size.height * 0.07f
    val t = y(top)
    if (glow > 0f) drawRoundRect(Glow.copy(alpha = 0.35f * glow), Offset(l - 4f, t - 4f), Size(wR + 8f, hR + 8f), CornerRadius(hR * 0.4f))
    drawRoundRect(if (glow > 0f) Row.copy(red = 0.2f) else Row, Offset(l, t), Size(wR, hR), CornerRadius(hR * 0.3f))
    if (glow > 0f) drawRoundRect(Glow.copy(alpha = glow), Offset(l, t), Size(wR, hR), CornerRadius(hR * 0.3f), style = Stroke(size.width * 0.01f))
    drawCircle(icon, hR * 0.22f, Offset(l + hR * 0.5f, t + hR / 2))
    text(tm, label, l + hR, t + hR / 2, size.width * 0.05f, Ink2, maxW = wR - hR * 1.2f)
    return Offset(l + wR * 0.55f, t + hR / 2)
}

/** A finger arriving at [at] around time [tap], with a ripple at the tap. */
private fun DrawScope.finger(p: Float, at: Offset, tap: Float, from: Offset = Offset(size.width * 0.9f, size.height * 1.05f)) {
    val move = seg(p, tap - 0.18f, tap - 0.02f)
    val ease = move * move * (3 - 2 * move)
    val pos = Offset(from.x + (at.x - from.x) * ease, from.y + (at.y - from.y) * ease)
    // Ripple right after the tap.
    val ripple = seg(p, tap, tap + 0.14f)
    if (ripple > 0f && ripple < 1f) {
        drawCircle(Glow.copy(alpha = 0.6f * (1 - ripple)), size.width * (0.03f + 0.1f * ripple), at, style = Stroke(size.width * 0.012f))
    }
    val press = if (p in tap..(tap + 0.06f)) 0.9f else 1f
    val r = size.width * 0.05f * press
    // A simple finger: a rounded tip and the finger behind it.
    val dir = Offset(from.x - pos.x, from.y - pos.y).let { val l = kotlin.math.sqrt(it.x * it.x + it.y * it.y).coerceAtLeast(1f); Offset(it.x / l, it.y / l) }
    val base = Offset(pos.x + dir.x * size.width * 0.3f, pos.y + dir.y * size.width * 0.3f)
    drawLine(Color.Black.copy(alpha = 0.25f), pos + Offset(3f, 4f), base + Offset(3f, 4f), r * 2.1f, StrokeCap.Round)
    drawLine(Skin, pos, base, r * 2f, StrokeCap.Round)
    drawCircle(Color(0xFFF7D9C0), r * 0.55f, pos + Offset(dir.x * r * 0.4f, dir.y * r * 0.4f))
}

/** A switch; [on] 0..1. Returns its centre. */
private fun DrawScope.switch(center: Offset, on: Float, glow: Float): Offset {
    val w = size.width * 0.14f
    val h = w * 0.55f
    if (glow > 0f) drawRoundRect(Glow.copy(alpha = 0.4f * glow), Offset(center.x - w / 2 - 6f, center.y - h / 2 - 6f), Size(w + 12f, h + 12f), CornerRadius(h))
    drawRoundRect(androidx.compose.ui.graphics.lerp(Color(0xFF4A5375), Glow, on), Offset(center.x - w / 2, center.y - h / 2), Size(w, h), CornerRadius(h / 2))
    drawCircle(Color.White, h * 0.38f, Offset(center.x - w / 2 + h / 2 + (w - h) * on, center.y))
    return center
}

/** Step 0: App info → ⋮ → "Allow restricted settings" → fingerprint/PIN. */
private fun DrawScope.restricted(p: Float, tm: TextMeasurer, l: GuideLabels) {
    titleBar(tm, l.appInfo)
    // The app: icon and name.
    drawRoundRect(Glow, Offset(size.width * 0.4f, y(0.16f)), Size(size.width * 0.2f, size.width * 0.2f), CornerRadius(size.width * 0.05f))
    text(tm, l.appName, size.width * 0.5f - size.width * 0.12f, y(0.31f), size.width * 0.055f, Ink2, bold = true)
    for (i in 0..3) drawRoundRect(Row, Offset(sx + sw * 0.05f, y(0.38f + i * 0.09f)), Size(sw * 0.9f, size.height * 0.065f), CornerRadius(12f))
    // ⋮ top right.
    val dots = Offset(sx + sw * 0.9f, y(0.08f))
    val menuOpen = p > 0.3f
    for (k in -1..1) drawCircle(if (!menuOpen) Glow else Ink2, size.width * 0.012f, dots + Offset(0f, k * size.width * 0.03f))
    if (!menuOpen) drawCircle(Glow.copy(alpha = 0.35f), size.width * 0.06f, dots)
    finger(p, dots, 0.22f)
    if (menuOpen) {
        // The menu with "Allow restricted settings".
        val mTop = y(0.11f)
        drawRoundRect(Bar, Offset(sx + sw * 0.32f, mTop), Size(sw * 0.64f, size.height * 0.1f), CornerRadius(16f))
        val target = Offset(sx + sw * 0.64f, mTop + size.height * 0.05f)
        val glow = if (p < 0.66f) 1f else 0.4f
        drawRoundRect(Glow.copy(alpha = 0.3f * glow), Offset(sx + sw * 0.33f, mTop + 6f), Size(sw * 0.62f, size.height * 0.1f - 12f), CornerRadius(12f))
        text(tm, l.allowRestricted, sx + sw * 0.36f, target.y, size.width * 0.042f, Ink2, maxW = sw * 0.58f)
        if (p < 0.7f) finger(p, target, 0.55f)
    }
    if (p > 0.68f) {
        // Confirm with the fingerprint (or PIN).
        val c = Offset(size.width * 0.5f, y(0.8f))
        val pulse = 0.5f + 0.5f * sin((p - 0.68f) * 30f)
        drawCircle(Glow.copy(alpha = 0.25f + 0.25f * pulse), size.width * 0.13f, c)
        for (k in 1..4) drawArc(Ink2, 200f, 140f, false, Offset(c.x - size.width * 0.025f * k, c.y - size.width * 0.025f * k), Size(size.width * 0.05f * k, size.width * 0.05f * k), style = Stroke(size.width * 0.008f, cap = StrokeCap.Round))
        text(tm, l.confirm, size.width * 0.5f - size.width * 0.18f, y(0.9f), size.width * 0.045f, Muted)
    }
}

/** Step 1: the Settings list with "Accessibility" highlighted. */
private fun DrawScope.openAccessibility(p: Float, tm: TextMeasurer, l: GuideLabels) {
    titleBar(tm, l.settings)
    row(tm, l.display, 0.16f)
    row(tm, l.sound, 0.25f)
    row(tm, l.battery, 0.34f)
    val target = row(tm, l.accessibility, 0.43f, glow = 0.6f + 0.4f * sin(p * 12f).coerceAtLeast(0f), icon = Glow)
    for (i in 0..2) row(tm, "", 0.52f + i * 0.09f)
    finger(p, target, 0.7f)
}

/** Step 2: "Installed apps" (Samsung) or "Downloaded apps" → the app. */
private fun DrawScope.findApp(p: Float, tm: TextMeasurer, l: GuideLabels, samsung: Boolean) {
    val inside = p > 0.48f
    if (!inside) {
        titleBar(tm, l.accessibility)
        if (samsung) {
            row(tm, l.vision, 0.16f)
            row(tm, l.hearing, 0.25f)
            val t = row(tm, l.installedApps, 0.34f, glow = 1f, icon = Glow)
            row(tm, "", 0.43f)
            finger(p, t, 0.36f)
        } else {
            row(tm, l.display, 0.16f)
            val t = row(tm, l.downloadedApps, 0.25f, glow = 1f, icon = Glow)
            row(tm, "", 0.34f)
            row(tm, "", 0.43f)
            finger(p, t, 0.36f)
        }
    } else {
        titleBar(tm, if (samsung) l.installedApps else l.downloadedApps)
        row(tm, "", 0.16f)
        val t = row(tm, l.appName, 0.25f, glow = 1f, icon = Glow)
        row(tm, "", 0.34f)
        finger(p, t, 0.82f)
    }
}

/** Step 3: the switch at the top, then "Allow" in the confirmation. */
private fun DrawScope.turnOn(p: Float, tm: TextMeasurer, l: GuideLabels) {
    titleBar(tm, l.appName)
    val swOn = seg(p, 0.36f, 0.42f)
    val rowTop = y(0.16f)
    val rowH = size.height * 0.08f
    drawRoundRect(Row, Offset(sx + sw * 0.05f, rowTop), Size(sw * 0.9f, rowH), CornerRadius(rowH * 0.3f))
    text(tm, l.appName, sx + sw * 0.1f, rowTop + rowH / 2, size.width * 0.05f, Ink2, bold = true, maxW = sw * 0.55f)
    val sCenter = switch(Offset(sx + sw * 0.8f, rowTop + rowH / 2), swOn, if (p < 0.45f) 1f else 0f)
    for (i in 0..2) drawRoundRect(Row, Offset(sx + sw * 0.05f, y(0.3f + i * 0.08f)), Size(sw * 0.9f, size.height * 0.05f), CornerRadius(10f))
    if (p < 0.46f) finger(p, sCenter, 0.36f)
    if (p > 0.48f) {
        // The confirmation pop-up with Allow / Deny.
        drawRect(Color.Black.copy(alpha = 0.45f), Offset(sx, y(0f)), Size(sw, size.height * 0.95f))
        val top = y(0.5f)
        drawRoundRect(Bar, Offset(sx + sw * 0.06f, top), Size(sw * 0.88f, size.height * 0.36f), CornerRadius(24f))
        for (i in 0..2) drawRoundRect(Muted.copy(alpha = 0.5f), Offset(sx + sw * 0.14f, top + size.height * (0.05f + i * 0.045f)), Size(sw * (0.7f - i * 0.15f), size.height * 0.018f), CornerRadius(6f))
        val btnY = top + size.height * 0.27f
        val allow = Offset(sx + sw * 0.7f, btnY)
        drawRoundRect(Glow.copy(alpha = 0.35f), Offset(allow.x - sw * 0.18f, btnY - size.height * 0.03f), Size(sw * 0.36f, size.height * 0.06f), CornerRadius(30f))
        text(tm, l.allow, allow.x - sw * 0.1f, btnY, size.width * 0.05f, Glow, bold = true, maxW = sw * 0.32f)
        text(tm, l.deny, sx + sw * 0.18f, btnY, size.width * 0.05f, Muted, maxW = sw * 0.3f)
        finger(p, allow, 0.82f)
    }
}

@Preview(widthDp = 900, heightDp = 420, backgroundColor = 0xFF0B1026, showBackground = true, name = "Samsung")
@Composable
private fun GuideSamsungPreview() {
    androidx.compose.foundation.layout.Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GuideStep.entries.forEach { GuideIllustration(it, samsung = true, modifier = Modifier.size(200.dp, 390.dp), animate = false) }
    }
}

@Preview(widthDp = 900, heightDp = 420, backgroundColor = 0xFF0B1026, showBackground = true, name = "Other Android")
@Composable
private fun GuideGenericPreview() {
    androidx.compose.foundation.layout.Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GuideStep.entries.forEach { GuideIllustration(it, samsung = false, modifier = Modifier.size(200.dp, 390.dp), animate = false) }
    }
}
