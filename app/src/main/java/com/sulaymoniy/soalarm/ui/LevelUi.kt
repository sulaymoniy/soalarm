package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Level
import com.sulaymoniy.soalarm.data.LevelProgress
import com.sulaymoniy.soalarm.data.Levels
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.BigNumber
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.NightTop
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion

/** Run levels and badges are water drops; wake levels and badges are soap bars. */
enum class BadgeShape { DROP, SOAP, BUBBLE, HEX }

/** A wide hexagon with soft, rounded corners: SoAlarm's challenge "soap stone". */
fun DrawScope.roundHexPath(): Path {
    val w = size.width
    val h = size.height
    val v = listOf(
        Offset(w * 0.04f, h * 0.5f), Offset(w * 0.27f, h * 0.1f), Offset(w * 0.73f, h * 0.1f),
        Offset(w * 0.96f, h * 0.5f), Offset(w * 0.73f, h * 0.9f), Offset(w * 0.27f, h * 0.9f),
    )
    val t = 0.22f
    fun between(a: Offset, b: Offset, f: Float) = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
    return Path().apply {
        for (i in v.indices) {
            val prev = v[(i + v.size - 1) % v.size]
            val cur = v[i]
            val next = v[(i + 1) % v.size]
            val inPt = between(cur, prev, t)
            val outPt = between(cur, next, t)
            if (i == 0) moveTo(inPt.x, inPt.y) else lineTo(inPt.x, inPt.y)
            quadraticTo(cur.x, cur.y, outPt.x, outPt.y)
        }
        close()
    }
}

/** A challenge or trophy badge. */
@Composable
fun ChallengeBadge(color: Color, locked: Boolean, size: Dp, label: String? = null) =
    ShapeBadge(BadgeShape.HEX, color, locked, size, label = label)

/** Text that reads on [bg]: navy on light colours, white on dark ones. */
fun onColor(bg: Color): Color = Color(Levels.textOn(bg.toArgb().toLong() and 0xFFFFFFFFL))

/** A rounded water drop filling the canvas. */
fun DrawScope.dropPath(): Path {
    val w = size.width
    val h = size.height
    return Path().apply {
        moveTo(w / 2, h * 0.02f)
        cubicTo(w * 0.62f, h * 0.2f, w * 0.95f, h * 0.46f, w * 0.95f, h * 0.66f)
        cubicTo(w * 0.95f, h * 0.86f, w * 0.75f, h * 0.98f, w / 2, h * 0.98f)
        cubicTo(w * 0.25f, h * 0.98f, w * 0.05f, h * 0.86f, w * 0.05f, h * 0.66f)
        cubicTo(w * 0.05f, h * 0.46f, w * 0.38f, h * 0.2f, w / 2, h * 0.02f)
        close()
    }
}

/**
 * A badge in SoAlarm's own shapes: drop (run), soap bar (wake) or bubble, filled with a
 * gradient of [color] and a soft glow. Locked badges are dimmed.
 */
@Composable
fun ShapeBadge(
    shape: BadgeShape,
    color: Color,
    locked: Boolean,
    size: Dp,
    label: String? = null,
    modifier: Modifier = Modifier,
    rim: Color? = null,
    glow: Boolean = false,
) {
    // Locked: the same shape in border navy with a dim outline.
    val c = if (locked) Color(Levels.LOCKED) else color
    val edge = if (locked) Color.White.copy(alpha = 0.14f) else (rim ?: lerp(color, Color.White, 0.6f)).copy(alpha = 0.9f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // Soft glow.
            if (!locked) {
                val g = (rim ?: c).copy(alpha = if (glow) 0.6f else 0.32f)
                drawCircle(Brush.radialGradient(listOf(g, Color.Transparent)), radius = this.size.minDimension * (if (glow) 0.72f else 0.6f))
            }
            val fill = if (locked) Brush.linearGradient(listOf(c, c)) else Brush.linearGradient(listOf(lerp(c, Color.White, 0.25f), c, lerp(c, Color.Black, 0.18f)), start = Offset.Zero, end = Offset(this.size.width, this.size.height))
            val rimWidth = (if (rim != null) 3.dp else 2.dp).toPx()
            val inset = this.size.minDimension * 0.08f
            when (shape) {
                BadgeShape.DROP -> {
                    val p = dropPath()
                    drawPath(p, fill)
                    drawPath(p, edge, style = Stroke(rimWidth))
                    drawOval(Color.White.copy(alpha = if (locked) 0.08f else 0.4f), Offset(this.size.width * 0.28f, this.size.height * 0.48f), Size(this.size.width * 0.14f, this.size.height * 0.2f))
                }
                BadgeShape.SOAP -> {
                    val top = this.size.height * 0.2f
                    val bar = Size(this.size.width - 2 * inset, this.size.height * 0.62f)
                    drawRoundRect(fill, Offset(inset, top), bar, CornerRadius(bar.height * 0.4f))
                    drawRoundRect(edge, Offset(inset, top), bar, CornerRadius(bar.height * 0.4f), style = Stroke(rimWidth))
                    drawRoundRect(Color.White.copy(alpha = if (locked) 0.08f else 0.35f), Offset(inset * 2.2f, top + bar.height * 0.18f), Size(bar.width * 0.35f, bar.height * 0.14f), CornerRadius(bar.height * 0.07f))
                    // Foam bubbles on top.
                    if (!locked) {
                        drawCircle(Color.White.copy(alpha = 0.85f), this.size.minDimension * 0.07f, Offset(this.size.width * 0.32f, top))
                        drawCircle(Color.White.copy(alpha = 0.85f), this.size.minDimension * 0.1f, Offset(this.size.width * 0.46f, top - this.size.height * 0.03f))
                    }
                }
                BadgeShape.HEX -> {
                    val p = roundHexPath()
                    drawPath(p, fill)
                    drawPath(p, edge, style = Stroke(rimWidth))
                    drawOval(Color.White.copy(alpha = if (locked) 0.06f else 0.3f), Offset(this.size.width * 0.24f, this.size.height * 0.2f), Size(this.size.width * 0.3f, this.size.height * 0.1f))
                }
                BadgeShape.BUBBLE -> {
                    drawCircle(fill, this.size.minDimension / 2 - inset)
                    drawCircle(edge, this.size.minDimension / 2 - inset, style = Stroke(rimWidth))
                    drawOval(Color.White.copy(alpha = if (locked) 0.08f else 0.35f), Offset(this.size.width * 0.28f, this.size.height * 0.2f), Size(this.size.width * 0.26f, this.size.height * 0.12f))
                }
            }
        }
        if (label != null) {
            BigNumber(label, fontSize = (size.value * 0.26f).sp, color = if (locked) TextSoft else onColor(c), modifier = Modifier.padding(top = if (shape == BadgeShape.DROP) size * 0.18f else 0.dp))
        }
    }
}

/** A level's badge with its own rim and glow; locked levels keep their colour under a veil. */
@Composable
fun LevelBadge(kind: LevelKind, l: Level, locked: Boolean, size: Dp) {
    if (locked) {
        VeiledBadge(kind.shape, Color(l.color), l.rim?.let { Color(it) }, size, l.name)
    } else {
        ShapeBadge(kind.shape, Color(l.color), false, size, label = "${l.index}", rim = l.rim?.let { Color(it) }, glow = l.glow)
    }
}

/** [c] with ~70% of its colour taken out (towards its own grey). */
fun desaturate(c: Color, amount: Float = 0.7f): Color {
    val g = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return lerp(c, Color(g, g, g, c.alpha), amount)
}

/** The outline of a badge shape, for veils. */
fun DrawScope.badgePath(shape: BadgeShape): Path = when (shape) {
    BadgeShape.DROP -> dropPath()
    BadgeShape.HEX -> roundHexPath()
    BadgeShape.SOAP -> Path().apply {
        val inset = size.minDimension * 0.08f
        val top = size.height * 0.2f
        val bar = Size(size.width - 2 * inset, size.height * 0.62f)
        addRoundRect(androidx.compose.ui.geometry.RoundRect(inset, top, inset + bar.width, top + bar.height, CornerRadius(bar.height * 0.4f)))
    }
    BadgeShape.BUBBLE -> Path().apply {
        val r = size.minDimension / 2 - size.minDimension * 0.08f
        addOval(androidx.compose.ui.geometry.Rect(center, r))
    }
}

/**
 * "Not opened yet": the real level colour, desaturated and frosted (blurred on Android 12+,
 * a navy veil below), with a small lock. Levels stay clearly different while locked.
 */
@Composable
fun VeiledBadge(shape: BadgeShape, color: Color, rim: Color?, size: Dp, name: String) {
    Box(Modifier.size(size).semantics { contentDescription = str(R.string.x_locked, name) }, contentAlignment = Alignment.Center) {
        val blur = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
        ShapeBadge(
            shape, desaturate(color), locked = false, size = size, rim = rim?.let { desaturate(it) },
            modifier = if (blur) Modifier.blur(6.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier,
        )
        Canvas(Modifier.fillMaxSize()) {
            if (!blur) drawPath(badgePath(shape), Color(Levels.LOCKED).copy(alpha = 0.65f))
            // Small lock: a rounded body and a shackle.
            val w = this.size.minDimension * 0.22f
            val cx = center.x
            val cy = center.y + if (shape == BadgeShape.DROP) this.size.height * 0.12f else 0f
            val ink = Color.White.copy(alpha = 0.92f)
            drawArc(
                ink, 180f, 180f, false,
                topLeft = Offset(cx - w * 0.32f, cy - w * 0.78f), size = Size(w * 0.64f, w * 0.7f),
                style = Stroke(w * 0.14f),
            )
            drawRoundRect(ink, Offset(cx - w / 2, cy - w * 0.42f), Size(w, w * 0.8f), CornerRadius(w * 0.16f))
            drawCircle(Color(Levels.LOCKED), w * 0.1f, Offset(cx, cy - w * 0.05f))
        }
    }
}

enum class LevelKind(val unit: String, val single: String, val shape: BadgeShape) {
    RUN(str(R.string.total_kilometres), "km", BadgeShape.DROP),
    WAKE(str(R.string.mornings), "mornings", BadgeShape.SOAP),
}

private fun fmtTotal(kind: LevelKind, v: Double) = if (kind == LevelKind.RUN) "%.1f".format(v) else "%.0f".format(v)

/** The level card: level colour, wordmark, name, big total, progress and what's next. */
@Composable
fun LevelCard(kind: LevelKind, p: LevelProgress, onViewLevels: () -> Unit) {
    val bg = Color(p.level.color)
    val fg = onColor(bg)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(lerp(bg, Color.White, 0.12f), bg, lerp(bg, Color.Black, 0.25f))), RoundedCornerShape(28.dp))
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RogerWordmark(fontSize = 18.sp, color = fg.copy(alpha = 0.85f))
                Text(p.level.name, color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            androidx.compose.foundation.layout.Box(Modifier.shared("level-badge-$kind")) { LevelBadge(kind, p.level, false, 64.dp) }
        }
        BigNumber(fmtTotal(kind, p.total), fontSize = 56.sp, color = fg)
        Text(kind.unit, color = fg.copy(alpha = 0.85f))
        LinearProgressIndicator(
            progress = { p.fraction },
            color = fg,
            trackColor = fg.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
        )
        Text(
            p.next?.let { str(R.string.x_x_to_x, fmtTotal(kind, p.remaining), kind.single, it.name) } ?: str(R.string.top_level_reached),
            color = fg,
            fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = onViewLevels) { Text(str(R.string.view_levels), color = fg, fontWeight = FontWeight.Bold) }
    }
}

/** Every level with its range; the current one highlighted, later ones dimmed. */
@Composable
fun LevelList(kind: LevelKind, p: LevelProgress) {
    val ladder = if (kind == LevelKind.RUN) Levels.RUN else Levels.WAKE
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(ladder) { l ->
            val next = ladder.getOrNull(ladder.indexOf(l) + 1)
            val current = l == p.level
            val locked = l.from > p.total
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (current) Color(l.color).copy(alpha = 0.22f) else Color.Transparent, RoundedCornerShape(22.dp))
                    .padding(12.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${l.name}: ${range(kind, l, next)}" + if (current) str(R.string.your_level) else if (locked) str(R.string.locked_2) else "" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Box(if (current) Modifier.shared("level-badge-$kind") else Modifier) { LevelBadge(kind, l, locked, 56.dp) }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(l.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (locked) TextSoft else TextMain)
                    Text(range(kind, l, next), color = TextSoft)
                }
                if (current) Text(str(R.string.you), color = Color(0xFFF4B183), fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun range(kind: LevelKind, l: Level, next: Level?): String = if (kind == LevelKind.RUN) {
    if (next == null) str(R.string.pct_0f_km_and_more).format(l.from) else str(R.string.pct_0f_pct_1f_km).format(l.from, next.from - 0.1)
} else {
    if (next == null) str(R.string.pct_0f_mornings_and_more).format(l.from) else str(R.string.pct_0f_pct_0f_mornings).format(l.from, next.from - 1)
}

/** A short celebration when a new level is reached (water ripple, steam-style glow). */
@Composable
fun LevelUpCelebration(kind: LevelKind, level: Level, onDone: () -> Unit) {
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    val grow = remember { Animatable(if (reduce) 1f else 0.3f) }
    LaunchedEffect(Unit) {
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.playJingle(context)
        if (!reduce) grow.animateTo(1f, tween(700))
        haptics.success()
    }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(NightGradient).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val g = grow.value
                for (k in 0 until 3) drawCircle(Color(level.color).copy(alpha = 0.35f * (1f - k * 0.3f)), radius = size.minDimension * (0.25f + 0.18f * k) * g, style = Stroke(3.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Bubo(BuboMood.CHEERING, 64.dp)
                RogerWordmark(fontSize = 30.sp)
                LevelBadge(kind, level, false, 140.dp)
                Text(str(R.string.new_level), color = TextSoft, fontSize = 18.sp)
                Text(level.name, color = TextMain, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                com.sulaymoniy.soalarm.share.ShareCardButton(card = {
                    com.sulaymoniy.soalarm.share.ShareCards.Card.Badge(
                        kicker = str(R.string.new_level),
                        title = level.name,
                        subtitle = str(if (kind == LevelKind.RUN) R.string.share_run_level else R.string.share_wake_level_short),
                        label = "${level.index}",
                        color = level.color.toInt(),
                        shape = if (kind == LevelKind.RUN) com.sulaymoniy.soalarm.share.ShareCards.Shape.DROP else com.sulaymoniy.soalarm.share.ShareCards.Shape.SOAP,
                    )
                })
                TextButton(onClick = onDone) { Text(str(R.string.continue_text)) }
            }
        }
    }
}

/** Level card + level-up check for one kind; the first time it just remembers the level. */
@Composable
fun LevelSection(kind: LevelKind, onViewLevels: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AlarmDatabase.get(context) }
    val prefs = remember { Prefs.get(context) }
    val runs by remember { db.runDao().observeAll() }.collectAsStateWithLifecycle(null)
    val logs by remember { db.wakeLogDao().observeAll() }.collectAsStateWithLifecycle(null)
    val p = when (kind) {
        LevelKind.RUN -> runs?.let(Levels::runProgress)
        LevelKind.WAKE -> logs?.let(Levels::wakeProgress)
    } ?: return
    var celebrate by remember { mutableStateOf<Level?>(null) }
    LaunchedEffect(p.level.index) {
        val seen = if (kind == LevelKind.RUN) prefs.runLevelSeen else prefs.wakeLevelSeen
        if (seen in 1 until p.level.index) celebrate = p.level
        if (kind == LevelKind.RUN) prefs.runLevelSeen = p.level.index else prefs.wakeLevelSeen = p.level.index
    }
    LevelCard(kind, p, onViewLevels)
    celebrate?.let { NoSharedTransitions { LevelUpCelebration(kind, it) { celebrate = null } } }
}

/** Full-screen level list with a Back button. */
@Composable
fun LevelListScreen(kind: LevelKind, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AlarmDatabase.get(context) }
    val runs by remember { db.runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val logs by remember { db.wakeLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val p = if (kind == LevelKind.RUN) Levels.runProgress(runs) else Levels.wakeProgress(logs)
    RunPageScaffold(if (kind == LevelKind.RUN) str(R.string.run_levels) else str(R.string.wake_levels), onBack = onBack) { LevelList(kind, p) }
}
