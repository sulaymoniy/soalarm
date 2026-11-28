package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Backup way to stop the alarm by solving math problems.
 * - Camera denied or broken: 3 easy problems.
 * - "Can't wash right now?" after a few minutes: [hard] problems, more of them.
 */
@Composable
fun MathChallengeScreen(
    reason: String?,
    onSolved: () -> Unit,
    problems: Int = 3,
    hard: Boolean = false,
    onBack: (() -> Unit)? = null,
    level: MathLevel? = null,
    background: (@Composable () -> Unit)? = null,
) {
    val newProblem: () -> MathProblem = when {
        level != null -> { { MathGenerator.next(level) } }
        hard -> ::newHardProblem
        else -> ::newEasyProblem
    }
    var solved by rememberSaveable { mutableIntStateOf(0) }
    var problem by rememberSaveable { mutableStateOf(newProblem()) }
    var answer by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }

    val check = {
        if (answer.trim().toIntOrNull() == problem.answer) {
            solved++
            answer = ""
            wrong = false
            if (solved >= problems) onSolved() else problem = newProblem()
        } else {
            // A wrong answer gets a fresh problem, so guessing doesn't pay off.
            wrong = true
            answer = ""
            problem = newProblem()
        }
    }

    // With a wallpaper: dim it a little and put the problem on a card so it stays readable.
    val hasWallpaper = background != null
    Box(Modifier.fillMaxSize()) {
        background?.invoke()
        Box(
            Modifier
                .fillMaxSize()
                .background(if (hasWallpaper) Color.Black.copy(alpha = 0.3f) else MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!hasWallpaper) SubtleRipples()
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = if (hasWallpaper) MaterialTheme.colorScheme.surface.copy(alpha = 0.92f) else Color.Transparent,
            ) {
                MathCard(reason, solved, problems, problem, answer, wrong, onBack, check) { answer = it; wrong = false }
            }
        }
    }
}

@Composable
private fun MathCard(
    reason: String?,
    solved: Int,
    problems: Int,
    problem: MathProblem,
    answer: String,
    wrong: Boolean,
    onBack: (() -> Unit)?,
    check: () -> Unit,
    onAnswer: (String) -> Unit,
) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            if (reason != null) {
                Text(
                    reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                str(R.string.problem_x_of_x, solved + 1, problems),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                problem.question,
                // Long problems (equations, (a×b)−(c×d)) get a smaller size so they fit one line.
                style = if (problem.question.length > 11) MaterialTheme.typography.headlineMedium
                else MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            // The answer as typed on the keypad below.
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = if (wrong) BorderStroke(2.dp, MaterialTheme.colorScheme.error) else null,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        answer.ifEmpty { "?" },
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (answer.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (wrong) {
                Text(str(R.string.not_quite_here_is_a_new), color = MaterialTheme.colorScheme.error)
            }
            Keypad(
                onKey = { key ->
                    // Grace timer: a keypad tap is activity.
                    com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                    onAnswer(
                        when (key) {
                            "⌫" -> answer.dropLast(1)
                            // Minus only at the start, as a toggle.
                            "−" -> if (answer.startsWith("-")) answer.drop(1) else "-$answer"
                            else -> (answer + key).take(9)
                        },
                    )
                },
            )
            Button(
                onClick = check,
                enabled = answer.isNotEmpty() && answer != "-",
                modifier = Modifier.fillMaxWidth().height(60.dp),
            ) {
                Text(str(R.string.check), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            if (onBack != null) {
                TextButton(onClick = onBack) { Text(str(R.string.back_to_hand_washing)) }
            }
        }
}

/** Large on-screen number pad with a minus key, so no system keyboard is needed. */
@Composable
private fun Keypad(onKey: (String) -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("−", "0", "⌫"))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    FilledTonalButton(
                        onClick = { onKey(key) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .semantics { contentDescription = keyName(key) },
                    ) {
                        Text(key, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun keyName(key: String) = when (key) {
    "−" -> str(R.string.minus)
    "⌫" -> str(R.string.delete)
    else -> key
}

/** Returns question text and its answer. */
private fun newEasyProblem(): MathProblem = problem( when (Random.nextInt(3)) {
    0 -> {
        val a = Random.nextInt(12, 90)
        val b = Random.nextInt(12, 90)
        "$a + $b" to a + b
    }
    1 -> {
        val a = Random.nextInt(50, 100)
        val b = Random.nextInt(11, a)
        "$a − $b" to a - b
    }
    else -> {
        val a = Random.nextInt(3, 10)
        val b = Random.nextInt(11, 25)
        "$a × $b" to a * b
    }
})

/** Harder: two-digit multiplication, three-digit sums, and mixed operations. */
private fun newHardProblem(): MathProblem = problem( when (Random.nextInt(4)) {
    0 -> {
        val a = Random.nextInt(13, 50)
        val b = Random.nextInt(12, 30)
        "$a × $b" to a * b
    }
    1 -> {
        val a = Random.nextInt(150, 1000)
        val b = Random.nextInt(150, 1000)
        "$a + $b" to a + b
    }
    2 -> {
        val a = Random.nextInt(500, 1000)
        val b = Random.nextInt(120, a)
        "$a − $b" to a - b
    }
    else -> {
        val a = Random.nextInt(6, 20)
        val b = Random.nextInt(6, 20)
        val c = Random.nextInt(20, 100)
        "$a × $b + $c" to a * b + c
    }
})

private fun problem(p: Pair<String, Int>) = MathProblem(p.first, p.second)
