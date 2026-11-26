package com.sulaymoniy.soalarm.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.alarm.StreakStore
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.sleep.GoodNightActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val Panel = Color(0xFF111936)
private val Main = Color(0xFFE8ECF7)
private val Soft = Color(0xFF9AA6C4)
private val Peach = Color(0xFFF4B183)

/** Refreshes all SoAlarm widgets (after an alarm, wake-up or run change; also every 30 min). */
object Widgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var pending: kotlinx.coroutines.Job? = null

    /** Debounced: many changes at once (e.g. rescheduling every alarm) cause one update. */
    @Synchronized
    fun refresh(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            kotlinx.coroutines.delay(800)
            refreshNow(app)
        }
    }

    /** Updates the widgets right away (e.g. just before the app restarts after an erase). */
    suspend fun refreshNow(context: Context) {
        val app = context.applicationContext
        runCatching {
            NextAlarmWidget().updateAll(app)
            RunWeekWidget().updateAll(app)
            GoodNightWidget().updateAll(app)
        }
    }

    internal fun open(context: Context, configure: Intent.() -> Unit = {}) =
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply(configure)
}

@Composable
private fun Card(onClick: Intent, content: @Composable () -> Unit) {
    Box(
        GlanceModifier.fillMaxSize().background(ColorProvider(Panel)).cornerRadius(24.dp).padding(12.dp).clickable(actionStartActivity(onClick)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ---- Next alarm: water glass + time + steam streak ----

class NextAlarmWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    private class Data(val until: String?, val at: String?, val level: Float, val streak: Int)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = ZonedDateTime.now()
        val next = AlarmDatabase.get(context).alarmDao().getAll().filter { it.enabled }.minOfOrNull { AlarmTime.nextTrigger(it, now) }
        val data = Data(
            until = next?.let { AlarmTime.untilText(it, now) },
            at = next?.let { it.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())) + " " + AlarmTime.formatTime(context, it.hour, it.minute) },
            level = next?.let { (Duration.between(now, it).toMinutes() / 720f).coerceIn(0.04f, 1f) } ?: 0f,
            streak = StreakStore.current(context),
        )
        val glass = WidgetArt.glass(data.level)
        val steam = WidgetArt.steam(data.streak)
        provideContent {
            val wide = LocalSize.current.width >= 200.dp
            Card(Widgets.open(context)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(ImageProvider(glass), contentDescription = data.until?.let { str(R.string.next_alarm_in) + it } ?: str(R.string.no_alarm_set), modifier = GlanceModifier.size(40.dp))
                    Spacer(GlanceModifier.width(10.dp))
                    Column {
                        Text(data.until ?: str(R.string.no_alarm_set), style = TextStyle(color = ColorProvider(Main), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        data.at?.let { Text(it, style = TextStyle(color = ColorProvider(Soft), fontSize = 13.sp)) }
                    }
                    if (wide) {
                        Spacer(GlanceModifier.width(14.dp))
                        Image(ImageProvider(steam), contentDescription = plural(R.plurals.pl_day_streak, data.streak, data.streak), modifier = GlanceModifier.size(32.dp))
                        Text("${data.streak}", style = TextStyle(color = ColorProvider(Peach), fontSize = 20.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

class NextAlarmWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextAlarmWidget()
}

// ---- Run week: distance and runs this week + Start run ----

class RunWeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = AlarmDatabase.get(context).runDao().getAll().filter { !RunStats.dateOf(it).isBefore(monday) }
        val miles = Prefs.get(context).runMiles
        val distance = RunUnits.distance(week.sumOf { it.distanceM }, miles)
        val runs = week.size
        provideContent {
            val tall = LocalSize.current.height >= 100.dp
            Card(Widgets.open(context) { putExtra(RunService.EXTRA_OPEN_RUN, true) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(str(R.string.this_week), style = TextStyle(color = ColorProvider(Soft), fontSize = 13.sp))
                    Text(distance, style = TextStyle(color = ColorProvider(Main), fontSize = 24.sp, fontWeight = FontWeight.Bold))
                    Text(str(R.string.widget_runs_x, runs), style = TextStyle(color = ColorProvider(Soft), fontSize = 13.sp))
                    if (tall) {
                        Spacer(GlanceModifier.size(6.dp))
                        Box(
                            GlanceModifier.background(ColorProvider(Peach)).cornerRadius(18.dp).padding(horizontal = 16.dp, vertical = 6.dp)
                                .clickable(actionStartActivity(Widgets.open(context) { putExtra(RunService.EXTRA_OPEN_RUN, true) })),
                        ) {
                            Text(str(R.string.start_run), style = TextStyle(color = ColorProvider(Color(0xFF070B1A)), fontSize = 14.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

class RunWeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RunWeekWidget()
}

// ---- Good night: one button ----

class GoodNightWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val label = if (com.sulaymoniy.soalarm.sleep.WindDown.isActive(context)) str(R.string.wind_down_title) else str(R.string.good_night_2)
        val open = Intent(context, GoodNightActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        provideContent {
            Card(open) {
                Text(label, style = TextStyle(color = ColorProvider(Main), fontSize = 18.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

class GoodNightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GoodNightWidget()
}

/** Small pictures for widgets (Glance can't draw by itself). */
internal object WidgetArt {
    /** The water glass at [level] (0..1), a still wave on top. */
    fun glass(level: Float, px: Int = 120): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val w = px.toFloat()
        val h = px.toFloat()
        val glass = Path().apply {
            moveTo(w * 0.18f, h * 0.08f)
            lineTo(w * 0.82f, h * 0.08f)
            lineTo(w * 0.72f, h * 0.94f)
            lineTo(w * 0.28f, h * 0.94f)
            close()
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (level > 0f) {
            val top = h * 0.94f - h * 0.86f * level
            val water = Path().apply {
                moveTo(0f, h)
                lineTo(0f, top)
                var x = 0f
                while (x <= w) {
                    lineTo(x, top + h * 0.03f * sin(x / w * 2 * PI.toFloat()))
                    x += w / 16
                }
                lineTo(w, h)
                close()
            }
            c.save()
            c.clipPath(glass)
            p.color = 0xE67CCAD8.toInt()
            c.drawPath(water, p)
            c.restore()
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = w * 0.045f
        p.color = 0xD9FFFFFF.toInt()
        c.drawPath(glass, p)
        return b
    }

    /** Steam wisps: more of them for a longer streak (none when it's 0). */
    fun steam(count: Int, px: Int = 96): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val n = when {
            count >= 7 -> 3
            count >= 3 -> 2
            count >= 1 -> 1
            else -> 0
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = px * 0.1f
        p.maskFilter = BlurMaskFilter(px * 0.03f, BlurMaskFilter.Blur.NORMAL)
        for (i in 0 until n) {
            val x0 = px / 2f + (i - (n - 1) / 2f) * px * 0.26f
            val path = Path().apply {
                moveTo(x0, px * 0.92f)
                cubicTo(x0 - px * 0.15f, px * 0.65f, x0 + px * 0.15f, px * 0.4f, x0, px * 0.1f)
            }
            p.shader = LinearGradient(x0, px * 0.92f, x0, px * 0.1f, 0xF2FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawPath(path, p)
        }
        if (n == 0) {
            p.shader = null
            p.maskFilter = null
            p.color = 0x669AA6C4
            c.drawCircle(px / 2f, px * 0.7f, px * 0.08f, p)
        }
        return b
    }
}
