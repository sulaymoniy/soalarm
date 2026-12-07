package com.sulaymoniy.soalarm.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.ring.MathGenerator
import com.sulaymoniy.soalarm.ring.MathLevel
import com.sulaymoniy.soalarm.ring.PushupChallenge
import com.sulaymoniy.soalarm.ring.StairsChallenge
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlin.math.roundToInt

/** The short setting under a tile's name: "Hard", "10", "15 steps"; empty when there is none. */
fun challengeSetting(step: ChallengeStep): String = when (step.type) {
    Challenge.MATH -> MathLevel.entries.getOrNull(step.amount)?.title.orEmpty()
    Challenge.PUSHUPS, Challenge.SQUATS -> "${step.amount}"
    Challenge.STAIRS -> plural(R.plurals.pl_steps, step.amount, step.amount)
    else -> ""
}

/** One line about each challenge, for the picker. */
/** One short line of what matters (camera, a clear glass, light…), shown under the demo. */
fun challengeTip(context: android.content.Context, type: String): String? = when (DemoKind.of(type)) {
    DemoKind.WASH -> str(R.string.tip_camera)
    DemoKind.SCAN -> str(R.string.tip_code)
    DemoKind.WATER -> str(R.string.tip_clear_glass)
    DemoKind.PUSHUPS, DemoKind.SQUATS -> str(R.string.tip_bright)
    DemoKind.PROMISE -> str(R.string.tip_mic)
    DemoKind.RUN_START -> str(R.string.tip_gps)
    DemoKind.STAIRS -> Challenges.byType(type)?.note(context)
    DemoKind.MATH, null -> null
}

/**
 * Exactly five square slots in one row: filled ones show the icon, name and setting with a
 * small ×, empty ones a big "+". They fit the width (scrolling only on very narrow screens).
 */
@Composable
fun ChallengeSlots(
    steps: List<ChallengeStep>,
    onOpen: (Int) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    /** Empty slots from this index on show "PRO" (free plan: one challenge). */
    lockedFrom: Int = Int.MAX_VALUE,
) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val fit = (maxWidth - gap * 4) / ChallengeSteps.MAX
            val tile = if (fit < 60.dp) 64.dp else fit
            Row(
                Modifier.fillMaxWidth().then(if (fit < 60.dp) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (i in 0 until ChallengeSteps.MAX) {
                    val step = steps.getOrNull(i)
                    if (step != null) FilledSlot(step, i, tile, onOpen = { onOpen(i) }, onRemove = { onRemove(i) })
                    else EmptySlot(tile, locked = i >= lockedFrom, onClick = onAdd)
                }
            }
        }
        Text(str(R.string.challenges_run_in_order), color = TextSoft, fontSize = 13.sp)
    }
}

@Composable
private fun FilledSlot(step: ChallengeStep, index: Int, size: androidx.compose.ui.unit.Dp, onOpen: () -> Unit, onRemove: () -> Unit) {
    val setting = challengeSetting(step)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1B2547),
        border = BorderStroke(1.dp, DividerNavy),
        modifier = Modifier.size(size).semantics {
            contentDescription = str(R.string.challenge_x_x_tap_to_change, index + 1, ChallengeSteps.label(step))
        },
    ) {
        Box {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(ChallengeSteps.icon(step.type), fontSize = (size.value * 0.3f).sp)
                Text(ChallengeSteps.title(step.type), color = TextMain, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (setting.isNotEmpty()) Text(setting, color = TextSoft, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                "×",
                color = TextSoft,
                fontSize = 15.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clickable(onClickLabel = str(R.string.remove), onClick = onRemove)
                    .padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun EmptySlot(size: androidx.compose.ui.unit.Dp, locked: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, DividerNavy),
        modifier = Modifier.size(size).semantics { contentDescription = str(R.string.add_a_challenge) },
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Free plan: a locked slot shows the PRO badge in place of the plus.
            if (locked) com.sulaymoniy.soalarm.pro.ProBadge()
            else Text("+", fontSize = (size.value * 0.42f).sp, color = TextSoft)
        }
    }
}

/** Full screen: every challenge type with a small looping demo, its name and one short line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengePickerScreen(types: List<String>, unavailable: (String) -> String?, onPick: (String) -> Unit, onBack: () -> Unit) {
    // The bookshelf by default; the grid for people who prefer it, and when animations are off.
    val reduceMotion = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    val context = LocalContext.current
    var asGrid by rememberSaveable { mutableStateOf(com.sulaymoniy.soalarm.settings.Prefs.get(context).pickerAsGrid) }
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.background(NightGradient),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(str(R.string.choose_a_challenge)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(str(R.string.back)) } },
                actions = {
                    if (!reduceMotion) TextButton(onClick = {
                        asGrid = !asGrid
                        com.sulaymoniy.soalarm.settings.Prefs.get(context).pickerAsGrid = asGrid
                    }) { ViewToggleIcon(if (asGrid) R.drawable.ms_view_carousel else R.drawable.ms_grid_view, str(if (asGrid) R.string.show_as_shelf else R.string.show_as_grid)) }
                },
            )
        },
    ) { padding ->
        if (!asGrid && !reduceMotion) {
            ChallengeShelf(types, unavailable, onPick, Modifier.padding(top = padding.calculateTopPadding()))
            return@Scaffold
        }
        // Starts below the see-through title bar (clipped there) instead of scrolling under it.
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(top = padding.calculateTopPadding()).clipToBounds(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(types) { type ->
                val reason = unavailable(type)
                Surface(
                    onClick = { onPick(type) },
                    enabled = reason == null,
                    shape = RoundedCornerShape(16.dp),
                    color = CardNavy,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.68f),
                ) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Only the tiles on screen are composed, so only they animate.
                        ChallengeDemo(type, 104.dp, caption = false, modifier = if (reason == null) Modifier else Modifier.alpha(0.4f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ChallengeSteps.title(type), color = if (reason == null) TextMain else TextSoft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (com.sulaymoniy.soalarm.pro.ProFeatures.challengeLocked(type, com.sulaymoniy.soalarm.pro.rememberPro())) com.sulaymoniy.soalarm.pro.ProBadge(Modifier.padding(start = 6.dp))
                        }
                        Text(reason ?: demoCaption(type), color = TextSoft, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The challenges as books on a shelf: tap a spine to see its demo, tip and "Choose". */
@Composable
private fun ChallengeShelf(types: List<String>, unavailable: (String) -> String?, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
    val items = types.map { type ->
        val reason = unavailable(type)
        val locked = com.sulaymoniy.soalarm.pro.ProFeatures.challengeLocked(type, pro)
        ShelfItem(
            key = type,
            name = ChallengeSteps.title(type),
            color = spineColor(type),
            spine = {
                ShelfSpine(ChallengeSteps.title(type), icon = { Text(ChallengeSteps.icon(type), fontSize = 26.sp) })
            },
            cover = {
                Column(
                    Modifier.fillMaxSize().background(CardNavy).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Still while the shelf moves, so sliding stays smooth; it plays once it stops.
                    ChallengeDemo(type, 150.dp, caption = false, animate = !LocalShelfMoving.current, modifier = if (reason == null) Modifier else Modifier.alpha(0.4f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ChallengeSteps.title(type), color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (locked) com.sulaymoniy.soalarm.pro.ProBadge(Modifier.padding(start = 8.dp))
                    }
                    Text(reason ?: demoCaption(type), color = TextSoft, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { onPick(type) }, enabled = reason == null, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text(str(R.string.choose_this), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )
    }
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        ShelfCarousel(items, selected, onSelect = { selected = it }, height = 400.dp)
        Text(
            str(R.string.shelf_hint), color = TextSoft, fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 24.dp, end = 24.dp),
        )
    }
}

/** Each challenge's own spine colour (muted, so white text reads well on all of them). */
private fun spineColor(type: String): Color = when (type) {
    Challenge.MATH -> Color(0xFF3B5BA9)
    Challenge.WASH -> Color(0xFF2B7A8C)
    Challenge.SCAN -> Color(0xFF6A4E9C)
    Challenge.STAIRS -> Color(0xFFA6552F)
    Challenge.PUSHUPS -> Color(0xFFB03A48)
    Challenge.SQUATS -> Color(0xFF8C4A7A)
    Challenge.WATER -> Color(0xFF2F6FA8)
    Challenge.PROMISE -> Color(0xFFA77A1E)
    Challenge.RUN_START -> Color(0xFF2E7D57)
    else -> Color(0xFF34406B)
}

/**
 * Full screen: one challenge's settings, with "Done" at the top right and at the bottom.
 * [extra] holds challenge-specific content (e.g. registering the scan code).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengeSettingsScreen(
    step: ChallengeStep,
    onStep: (ChallengeStep) -> Unit,
    mathCount: Int,
    onMathCount: (Int) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.background(NightGradient),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("${ChallengeSteps.icon(step.type)}  ${ChallengeSteps.title(step.type)}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text(str(R.string.back)) } },
                actions = { TextButton(onClick = onDone) { Text(str(R.string.done), color = FirstLight, fontWeight = FontWeight.Bold) } },
            )
        },
        bottomBar = {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(56.dp)) {
                Text(str(R.string.done), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            // A big demo that matches the chosen settings (math level, push-ups, stairs).
            ChallengeDemo(
                step.type, 200.dp,
                amount = step.amount.takeIf { step.type in setOf(Challenge.MATH, Challenge.PUSHUPS, Challenge.SQUATS, Challenge.STAIRS) && it >= 0 },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            challengeTip(context, step.type)?.let {
                Text(it, color = TextMain, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp))
            }
            fun set(amount: Int) = onStep(step.copy(amount = amount))
            when (step.type) {
                Challenge.MATH -> {
                    SectionHeader(str(R.string.level))
                    SettingsCard {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                            MathLevel.entries.forEach { l -> ChoiceLine(l.title, step.amount == l.ordinal) { set(l.ordinal) } }
                        }
                    }
                    SectionHeader(plural(R.plurals.pl_problems, mathCount, mathCount))
                    SettingsCard {
                        Slider(
                            value = mathCount.toFloat(),
                            onValueChange = { onMathCount(it.roundToInt()) },
                            valueRange = MathGenerator.MIN_COUNT.toFloat()..MathGenerator.MAX_COUNT.toFloat(),
                            steps = MathGenerator.MAX_COUNT - MathGenerator.MIN_COUNT - 1,
                            colors = quietSlider(),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                Challenge.STAIRS -> LevelList(StairsChallenge.LEVELS, step.amount, ::set) { plural(R.plurals.pl_steps, it, it) }
                Challenge.PUSHUPS -> LevelList(PushupChallenge.LEVELS, step.amount, ::set) { "$it" }
                Challenge.SQUATS -> LevelList(com.sulaymoniy.soalarm.ring.SquatChallenge.LEVELS, step.amount, ::set) { "$it" }
                else -> Unit
            }
            extra()
            Spacer(Modifier.height(12.dp))
            Text(str(R.string.can_t_do_it_when_the), color = TextSoft, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
}

@Composable
private fun LevelList(levels: List<Pair<Int, String>>, value: Int, onValue: (Int) -> Unit, unit: (Int) -> String) {
    SectionHeader(str(R.string.level))
    SettingsCard {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            levels.forEach { (amount, name) -> ChoiceLine("$name · ${unit(amount)}", value == amount) { onValue(amount) } }
        }
    }
}

/** A plain outlined button inside a settings screen. */
@Composable
fun SettingsButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()) { Text(text) }
}
