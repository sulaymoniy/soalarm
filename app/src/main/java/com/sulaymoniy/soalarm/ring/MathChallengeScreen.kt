package com.sulaymoniy.soalarm.ring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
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
                "Problem ${solved + 1} of $problems",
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
            OutlinedTextField(
                value = answer,
                onValueChange = { value -> onAnswer(value.filter { it.isDigit() || it == '-' }.take(9)) },
                label = { Text("Your answer") },
                singleLine = true,
                isError = wrong,
                supportingText = { if (wrong) Text("Not quite. Here is a new one.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { check() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = check, modifier = Modifier.fillMaxWidth()) {
                Text("Check")
            }
            if (onBack != null) {
                TextButton(onClick = onBack) { Text("Back to hand washing") }
            }
        }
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
