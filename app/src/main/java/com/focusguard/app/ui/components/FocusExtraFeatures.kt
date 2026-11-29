package com.focusguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusguard.app.data.model.ExamAnimType
import com.focusguard.app.ui.theme.CardBorderDark
import com.focusguard.app.ui.theme.CardDark
import com.focusguard.app.ui.theme.GuardGold
import com.focusguard.app.ui.theme.GuardGreen
import com.focusguard.app.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Interactive 4-4-4-4 Box Breathing Reset Dialog to calm urges before opening distractions or starting study.
 */
@Composable
fun BreathingResetDialog(
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    var sec by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (sec < 16) {
            delay(1000)
            sec++
        }
    }
    val phaseName = when ((sec % 16) / 4) {
        0 -> "Inhale Slowly (4s)"
        1 -> "Hold Breath (4s)"
        2 -> "Exhale Calmly (4s)"
        else -> "Hold Empty (4s)"
    }
    val transition = rememberInfiniteTransition(label = "Breath")
    val radiusScale by transition.animateFloat(
        initialValue = 0.52f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BreathCircle"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardDark,
            border = BorderStroke(1.dp, CardBorderDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Mindful Breathing Reset", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(phaseName, color = GuardGreen, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Canvas(modifier = Modifier.size(150.dp)) {
                    drawCircle(
                        color = GuardGreen.copy(alpha = 0.16f),
                        radius = size.minDimension * 0.48f
                    )
                    drawCircle(
                        color = GuardGreen.copy(alpha = 0.55f),
                        radius = (size.minDimension * 0.45f) * radiusScale
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = GuardGreen, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (sec >= 12) "Ready to Focus" else "Skip (${16 - sec}s)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Exam-Specific Active-Recall Flashcard Deck during focus breaks or quick revision.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamFlashcardDeckSheet(
    examType: ExamAnimType,
    examTitle: String,
    onDismiss: () -> Unit
) {
    val cards = remember(examType) { flashcardsForExam(examType) }
    var idx by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardDark,
        contentColor = Color.White
    ) {
        val current = cards[idx]
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$examTitle Quick Flashcards (${idx + 1}/${cards.size})", color = GuardGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF152414),
                border = BorderStroke(1.dp, GuardGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { revealed = !revealed }
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (revealed) "ANSWER" else "QUESTION (Tap to flip)",
                        color = if (revealed) GuardGold else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (revealed) current.second else current.first,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 23.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        revealed = false
                        idx = (idx - 1 + cards.size) % cards.size
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF232824)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Previous", color = Color.White)
                }
                Button(
                    onClick = {
                        revealed = false
                        idx = (idx + 1) % cards.size
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuardGreen, contentColor = Color.Black),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next Card", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Interactive Math Challenge Unlock Dialog for extra friction before temporary unlocks.
 */
@Composable
fun MathUnlockChallengeDialog(
    appName: String,
    onDismiss: () -> Unit,
    onSolved: () -> Unit
) {
    val a = remember { Random.nextInt(14, 48) }
    val b = remember { Random.nextInt(12, 39) }
    val expected = a + b
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = { Text("Focus Check: Unlock $appName?", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Solve this quick check to prove intentional use:", color = TextMuted, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Text("$a + $b = ?", color = GuardGreen, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it; error = false },
                    placeholder = { Text("Enter answer", color = TextMuted) },
                    singleLine = true,
                    isError = error,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = GuardGreen,
                        unfocusedBorderColor = CardBorderDark
                    )
                )
                if (error) {
                    Text("Incorrect — stay focused or try again.", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (answer.trim().toIntOrNull() == expected) onSolved() else error = true
            }) {
                Text("Unlock 5m", color = GuardGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Focused", color = Color.White)
            }
        }
    )
}

/**
 * Post-session Reflection Journal prompt so students log what chapter/topic they completed.
 */
@Composable
fun SessionReflectionDialog(
    durationMinutes: Int,
    onSkip: () -> Unit,
    onSaveNote: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onSkip,
        containerColor = CardDark,
        title = { Text("Nice! $durationMinutes min banked", color = GuardGreen, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Log what chapter or topic you studied:", color = TextMuted, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("e.g. Organic Chem Ch.3 + 40 PYQs", color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = GuardGreen,
                        unfocusedBorderColor = CardBorderDark
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSaveNote(note) }) {
                Text("Save Note", color = GuardGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text("Skip", color = TextMuted)
            }
        }
    )
}

private fun flashcardsForExam(type: ExamAnimType): List<Pair<String, String>> = when (type) {
    ExamAnimType.NEET_MEDICAL -> listOf(
        "Which organelle is the site of aerobic respiration & ATP synthesis?" to "Mitochondria (Krebs cycle in matrix, ETS on inner membrane cristae).",
        "Normal human blood pH range?" to "7.35 – 7.45 (slightly alkaline).",
        "Enzyme linking Okazaki fragments on the lagging DNA strand?" to "DNA Ligase."
    )
    ExamAnimType.IIT_JEE_ENGINEERING -> listOf(
        "Condition for maximum horizontal range of a projectile (no air drag)?" to "Launch angle θ = 45°; R_max = u² / g.",
        "Derivative of ln(sin x)?" to "cot(x).",
        "Work done by conservative force over any closed loop?" to "Always zero (∮ F · dr = 0)."
    )
    ExamAnimType.UPSC_CIVIL_SERVICES -> listOf(
        "Which Article of the Indian Constitution deals with Constitutional Remedies?" to "Article 32 (Right to move Supreme Court; writs: Habeas Corpus, Mandamus, Prohibition, Certiorari, Quo Warranto).",
        "Money Bill can only be introduced in which House?" to "Lok Sabha, with prior recommendation of the President (Article 110).",
        "Which Schedule contains Anti-Defection Law?" to "10th Schedule (added by 52nd Constitutional Amendment, 1985)."
    )
    ExamAnimType.CLASS_10_BOARDS -> listOf(
        "Quadratic formula for ax² + bx + c = 0?" to "x = (-b ± √(b² - 4ac)) / 2a.",
        "Ohm's Law relation?" to "V = I × R (at constant temperature).",
        "Chemical formula of Baking Soda?" to "NaHCO₃ (Sodium hydrogen carbonate)."
    )
    ExamAnimType.CLASS_12_BOARDS -> listOf(
        "Faraday's First Law of Electromagnetic Induction?" to "Induced EMF is proportional to rate of change of magnetic flux: ε = -dΦ/dt.",
        "Order of a reaction if half-life t½ is independent of initial concentration?" to "First-order reaction (t½ = 0.693 / k).",
        "Integral of 1 / (1 + x²) dx?" to "tan⁻¹(x) + C."
    )
    ExamAnimType.BANKING_SSC -> listOf(
        "Compound vs Simple Interest difference for 2 years at R%?" to "Diff = P × (R / 100)².",
        "Speed conversion from km/h to m/s?" to "Multiply by 5 / 18.",
        "If A does work in 10d and B in 15d, together they finish in?" to "(10 × 15) / (10 + 15) = 6 days."
    )
    ExamAnimType.GATE_CAT -> listOf(
        "Time complexity of Dijkstra's algorithm with binary heap?" to "O((V + E) log V).",
        "Bayes' Theorem formula?" to "P(A|B) = P(B|A) · P(A) / P(B).",
        "In normal distribution, % data within ±2σ?" to "~95.4%."
    )
    ExamAnimType.CODING_TECH -> listOf(
        "Difference between Coroutine launch and async?" to "launch returns Job (fire-and-forget); async returns Deferred<T> with await().",
        "CAP Theorem says a distributed store can pick at most 2 of?" to "Consistency, Availability, Partition Tolerance.",
        "HTTP 429 status code meaning?" to "Too Many Requests (rate limit exceeded)."
    )
    ExamAnimType.GENERAL_STUDY -> listOf(
        "Pomodoro rule of thumb?" to "25 min deep single-tasking + 5 min screen-free movement break.",
        "Active recall vs passive re-reading?" to "Testing yourself strengthens memory retention 2-3x faster.",
        "Two-minute rule?" to "If starting feels hard, commit to just 2 focused minutes."
    )
}
