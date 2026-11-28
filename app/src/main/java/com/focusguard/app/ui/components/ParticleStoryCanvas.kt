package com.focusguard.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.focusguard.app.ui.theme.GuardGreen
import com.focusguard.app.ui.theme.GuardRed
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleStoryScene {
    INDIA_MAP,
    SEATS_REMAINING,
    PERCENTAGE_SAND,
    COMPETITOR_GRADES,
    OPENING_BOX,
    CALENDAR_LOSE,
    PLATFORM_FALL,
    HEAD_BRAIN_DRAIN,
    SHIELD_BRAIN,
    APP_PADLOCKS,
    BAR_CHART_REDUCE,
    CALENDAR_RESTORE,
    HEAD_BRAIN_RESTORE,
    MOUNTAIN_PEAK
}

private const val PARTICLE_COUNT = 440

/**
 * Allocation-free 60fps Jetpack Compose Canvas particle morphing engine.
 * Morphs ~440 particles seamlessly between all onboarding story shapes
 * (India Map, Percentage + Sand Rain, Competitor Grades, Opening 3D Box,
 * 12-Month Calendar, Brain vs Scroll Drain, Emerald Shield, 9 Padlocked Apps,
 * Bar Chart Reduction, Graduation Cap Brain Restore, and Mountain Peak Climb)
 * with zero GC churn or device lag.
 */
@Composable
fun ParticleStoryCanvas(
    scene: ParticleStoryScene,
    selectionPercentLabel: String = "3%",
    lostMonths: Float = 4.5f,
    modifier: Modifier = Modifier
) {
    val px = remember { FloatArray(PARTICLE_COUNT) { Random.nextFloat() } }
    val py = remember { FloatArray(PARTICLE_COUNT) { Random.nextFloat() } }
    val tx = remember { FloatArray(PARTICLE_COUNT) { 0.5f } }
    val ty = remember { FloatArray(PARTICLE_COUNT) { 0.5f } }
    val role = remember { IntArray(PARTICLE_COUNT) { 0 } } // 0=neutral, 1=accent/you, 2=danger, 3=dimmed

    // Recompute target coordinates whenever scene changes
    LaunchedEffect(scene, selectionPercentLabel, lostMonths) {
        generateTargets(scene, selectionPercentLabel, lostMonths, tx, ty, role)
    }

    var frameTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos {
                val lerpSpeed = 0.13f
                for (i in 0 until PARTICLE_COUNT) {
                    px[i] += (tx[i] - px[i]) * lerpSpeed
                    py[i] += (ty[i] - py[i]) * lerpSpeed
                }
                frameTick++
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "ParticlePulse")
    val ambientPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AmbientPhase"
    )

    Canvas(modifier = modifier) {
        val _tick = frameTick // subscribe to 60fps frame updates
        val w = size.width
        val h = size.height

        for (i in 0 until PARTICLE_COUNT) {
            val jitterX = if (role[i] == 1) 0f else sin(ambientPhase * 2f * PI + i * 0.7).toFloat() * 1.1.dp.toPx()
            val jitterY = if (scene == ParticleStoryScene.PERCENTAGE_SAND && role[i] == 2) {
                ((ambientPhase * 1.4f + i * 0.03f) % 1f) * h * 0.04f
            } else {
                cos(ambientPhase * 2f * PI + i * 0.5).toFloat() * 1.1.dp.toPx()
            }

            val cx = px[i] * w + jitterX
            val cy = py[i] * h + jitterY

            val color = when (role[i]) {
                1 -> GuardGreen
                2 -> GuardRed
                3 -> Color.White.copy(alpha = 0.16f)
                else -> when (scene) {
                    ParticleStoryScene.SHIELD_BRAIN,
                    ParticleStoryScene.APP_PADLOCKS,
                    ParticleStoryScene.BAR_CHART_REDUCE,
                    ParticleStoryScene.CALENDAR_RESTORE,
                    ParticleStoryScene.HEAD_BRAIN_RESTORE,
                    ParticleStoryScene.MOUNTAIN_PEAK -> Color(0xFFBDF7AE).copy(alpha = 0.85f)
                    else -> Color.White.copy(alpha = 0.78f)
                }
            }

            val radius = when (role[i]) {
                1 -> (3.2f + sin(ambientPhase * 2f * PI).toFloat() * 0.8f).dp.toPx()
                2 -> 2.1.dp.toPx()
                3 -> 1.3.dp.toPx()
                else -> 1.8.dp.toPx()
            }

            if (role[i] == 1) {
                drawCircle(
                    color = GuardGreen.copy(alpha = 0.28f),
                    radius = radius * 2.4f,
                    center = Offset(cx, cy)
                )
            }
            drawCircle(color = color, radius = radius, center = Offset(cx, cy))
        }
    }
}

private fun generateTargets(
    scene: ParticleStoryScene,
    percentLabel: String,
    lostMonths: Float,
    tx: FloatArray,
    ty: FloatArray,
    role: IntArray
) {
    when (scene) {
        ParticleStoryScene.INDIA_MAP, ParticleStoryScene.SEATS_REMAINING -> {
            // Simplified recognizable India polygon outline + interior fill
            val indiaPts = listOf(
                0.47f to 0.10f, 0.53f to 0.14f, 0.56f to 0.22f, 0.65f to 0.29f,
                0.79f to 0.30f, 0.86f to 0.28f, 0.82f to 0.39f, 0.75f to 0.43f,
                0.68f to 0.48f, 0.58f to 0.62f, 0.52f to 0.78f, 0.47f to 0.88f,
                0.42f to 0.76f, 0.36f to 0.60f, 0.28f to 0.50f, 0.20f to 0.44f,
                0.28f to 0.36f, 0.36f to 0.24f, 0.42f to 0.15f
            )
            val isSeats = scene == ParticleStoryScene.SEATS_REMAINING
            for (i in 0 until PARTICLE_COUNT) {
                if (i == PARTICLE_COUNT - 1) {
                    tx[i] = 0.52f; ty[i] = 0.49f; role[i] = 1 // "You" green dot
                    continue
                }
                val seg = i % indiaPts.size
                val next = (seg + 1) % indiaPts.size
                val frac = ((i * 17) % 100) / 100f
                val bx = indiaPts[seg].first + (indiaPts[next].first - indiaPts[seg].first) * frac
                val by = indiaPts[seg].second + (indiaPts[next].second - indiaPts[seg].second) * frac
                // Pull ~65% inward toward center of India for dense interior fill
                val inward = if (i % 3 == 0) 0f else (((i * 31) % 70) / 100f)
                tx[i] = bx + (0.50f - bx) * inward
                ty[i] = by + (0.46f - by) * inward
                role[i] = if (isSeats) {
                    if (i % 16 == 0) 0 else 3
                } else {
                    if (i % 5 == 0) 2 else 0
                }
            }
        }

        ParticleStoryScene.PERCENTAGE_SAND -> {
            val digits = renderBitmapTextPoints(percentLabel.take(4))
            val sandParticles = 90
            val textCount = PARTICLE_COUNT - sandParticles
            for (i in 0 until PARTICLE_COUNT) {
                if (i == PARTICLE_COUNT - 1) {
                    tx[i] = 0.50f; ty[i] = 0.60f; role[i] = 1
                } else if (i < textCount && digits.isNotEmpty()) {
                    val p = digits[i % digits.size]
                    tx[i] = 0.18f + p.first * 0.64f
                    ty[i] = 0.22f + p.second * 0.28f
                    role[i] = if (i % 2 == 0) 2 else 0
                } else {
                    // Sand mound at bottom + falling particles
                    val k = i - textCount
                    if (k < 22) {
                        tx[i] = 0.22f + ((k * 37) % 56) / 100f
                        ty[i] = 0.55f + ((k * 19) % 30) / 100f
                        role[i] = 2
                    } else {
                        val u = (k - 22) / (sandParticles - 22).toFloat()
                        tx[i] = 0.10f + u * 0.80f
                        val hill = sin(u * PI * 3f).toFloat().let { abs(it) } * 0.05f
                        ty[i] = 0.90f - hill
                        role[i] = if (k % 2 == 0) 2 else 0
                    }
                }
            }
        }

        ParticleStoryScene.COMPETITOR_GRADES -> {
            // 4 competitor silhouettes across middle
            val xs = listOf(0.20f, 0.40f, 0.60f, 0.80f)
            for (i in 0 until PARTICLE_COUNT) {
                val slot = i % 4
                val cx = xs[slot]
                val localIdx = i / 4
                val isYou = slot == 2
                if (localIdx < 35) {
                    // Head circle
                    val a = (localIdx / 35f) * 2f * PI.toFloat()
                    tx[i] = cx + cos(a) * 0.045f
                    ty[i] = 0.48f + sin(a) * 0.032f
                } else {
                    // Shoulders arc
                    val u = ((localIdx - 35) / 75f).coerceIn(0f, 1f)
                    val a = PI.toFloat() + u * PI.toFloat()
                    tx[i] = cx + cos(a) * 0.075f
                    ty[i] = 0.62f + sin(a) * 0.055f
                }
                role[i] = when {
                    isYou -> 1
                    localIdx % 11 == 0 -> 2
                    else -> 0
                }
            }
        }

        ParticleStoryScene.OPENING_BOX -> {
            // 3D wireframe box opening flaps + ? above
            val lines = listOf(
                Pair(0.28f to 0.52f, 0.72f to 0.52f),
                Pair(0.28f to 0.52f, 0.28f to 0.78f),
                Pair(0.72f to 0.52f, 0.72f to 0.78f),
                Pair(0.28f to 0.78f, 0.72f to 0.78f),
                Pair(0.28f to 0.52f, 0.18f to 0.42f), // left open flap
                Pair(0.72f to 0.52f, 0.82f to 0.42f), // right open flap
                Pair(0.35f to 0.44f, 0.65f to 0.44f)
            )
            val qMarks = renderBitmapTextPoints("?")
            for (i in 0 until PARTICLE_COUNT) {
                if (i < 90 && qMarks.isNotEmpty()) {
                    val p = qMarks[i % qMarks.size]
                    tx[i] = 0.42f + p.first * 0.16f
                    ty[i] = 0.20f + p.second * 0.16f
                    role[i] = 0
                } else {
                    val l = lines[i % lines.size]
                    val t = ((i * 23) % 100) / 100f
                    tx[i] = l.first.first + (l.second.first - l.first.first) * t
                    ty[i] = l.first.second + (l.second.second - l.first.second) * t
                    role[i] = 0
                }
            }
        }

        ParticleStoryScene.CALENDAR_LOSE, ParticleStoryScene.CALENDAR_RESTORE -> {
            val isRestore = scene == ParticleStoryScene.CALENDAR_RESTORE
            val highlightedMonths = lostMonths.toInt().coerceIn(2, 6)
            for (i in 0 until PARTICLE_COUNT) {
                if (i < 90) {
                    // Calendar outer frame
                    val p = i / 90f
                    when {
                        p < 0.25f -> { tx[i] = 0.14f + (p / 0.25f) * 0.72f; ty[i] = 0.20f }
                        p < 0.50f -> { tx[i] = 0.86f; ty[i] = 0.20f + ((p - 0.25f) / 0.25f) * 0.64f }
                        p < 0.75f -> { tx[i] = 0.86f - ((p - 0.50f) / 0.25f) * 0.72f; ty[i] = 0.84f }
                        else -> { tx[i] = 0.14f; ty[i] = 0.84f - ((p - 0.75f) / 0.25f) * 0.64f }
                    }
                    role[i] = if (isRestore) 1 else 0
                } else {
                    val idx = i - 90
                    val month = idx % 12 // 3 cols x 4 rows
                    val col = month % 3
                    val row = month / 3
                    val cell = (idx / 12) % 24
                    val dotC = cell % 6
                    val dotR = cell / 6
                    tx[i] = 0.20f + col * 0.23f + dotC * 0.028f
                    ty[i] = 0.26f + row * 0.14f + dotR * 0.024f
                    role[i] = if (month < highlightedMonths) {
                        if (isRestore) 1 else 2
                    } else {
                        0
                    }
                }
            }
        }

        ParticleStoryScene.PLATFORM_FALL -> {
            for (i in 0 until PARTICLE_COUNT) {
                if (i >= PARTICLE_COUNT - 28) {
                    // "You" fallen at bottom
                    val k = i - (PARTICLE_COUNT - 28)
                    val a = (k / 28f) * 2f * PI.toFloat()
                    tx[i] = 0.50f + cos(a) * 0.04f
                    ty[i] = 0.84f + sin(a) * 0.03f
                    role[i] = 1
                } else if (i < 100) {
                    // Platform bar (gap in center)
                    val u = i / 100f
                    tx[i] = if (u < 0.5f) 0.12f + u * 0.56f else 0.60f + (u - 0.5f) * 0.56f
                    ty[i] = 0.44f
                    role[i] = 0
                } else {
                    val comp = (i - 100) % 4
                    val cx = listOf(0.20f, 0.34f, 0.66f, 0.80f)[comp]
                    val a = ((i / 4) % 40) / 40f * 2f * PI.toFloat()
                    tx[i] = cx + cos(a) * 0.045f
                    ty[i] = 0.36f + sin(a) * 0.045f
                    role[i] = 0
                }
            }
        }

        ParticleStoryScene.HEAD_BRAIN_DRAIN, ParticleStoryScene.HEAD_BRAIN_RESTORE, ParticleStoryScene.SHIELD_BRAIN -> {
            val isDrain = scene == ParticleStoryScene.HEAD_BRAIN_DRAIN
            val isShield = scene == ParticleStoryScene.SHIELD_BRAIN
            val headOutline = listOf(
                0.38f to 0.78f, 0.35f to 0.62f, 0.30f to 0.50f, 0.32f to 0.34f,
                0.44f to 0.24f, 0.60f to 0.25f, 0.69f to 0.35f, 0.72f to 0.46f,
                0.76f to 0.52f, 0.70f to 0.57f, 0.71f to 0.64f, 0.65f to 0.70f,
                0.56f to 0.72f, 0.55f to 0.80f
            )
            for (i in 0 until PARTICLE_COUNT) {
                if (isShield && i < 140) {
                    // Outer shield perimeter
                    val u = i / 140f
                    when {
                        u < 0.28f -> { tx[i] = 0.16f + (u / 0.28f) * 0.68f; ty[i] = 0.14f }
                        u < 0.64f -> {
                            val k = (u - 0.28f) / 0.36f
                            tx[i] = 0.84f - k * 0.34f
                            ty[i] = 0.14f + k * 0.74f
                        }
                        else -> {
                            val k = (u - 0.64f) / 0.36f
                            tx[i] = 0.50f - k * 0.34f
                            ty[i] = 0.88f - k * 0.74f
                        }
                    }
                    role[i] = 1
                } else if (i < (if (isShield) 280 else 190)) {
                    val seg = i % headOutline.size
                    val next = (seg + 1) % headOutline.size
                    val t = ((i * 19) % 100) / 100f
                    tx[i] = headOutline[seg].first + (headOutline[next].first - headOutline[seg].first) * t
                    ty[i] = headOutline[seg].second + (headOutline[next].second - headOutline[seg].second) * t
                    role[i] = 0
                } else {
                    // Brain interior / graduation cap
                    val k = i - (if (isShield) 280 else 190)
                    val a = k * 0.618f * 2f * PI.toFloat()
                    val r = kotlin.math.sqrt((k % 120) / 120f)
                    tx[i] = 0.51f + cos(a) * 0.13f * r
                    ty[i] = 0.38f + sin(a) * 0.10f * r
                    role[i] = when {
                        isDrain && k % 3 == 0 -> 2
                        !isDrain -> 1
                        else -> 0
                    }
                }
            }
        }

        ParticleStoryScene.APP_PADLOCKS -> {
            // 3x3 grid of social app clusters + padlocks
            for (i in 0 until PARTICLE_COUNT) {
                val appIdx = i % 9
                val col = appIdx % 3
                val row = appIdx / 3
                val cx = 0.24f + col * 0.26f
                val cy = 0.28f + row * 0.22f
                val local = i / 9
                val a = (local / 48f) * 2f * PI.toFloat()
                if (local % 3 == 0) {
                    // Green padlock badge overlapping bottom-right of each icon
                    tx[i] = cx + 0.05f + cos(a) * 0.03f
                    ty[i] = cy + 0.04f + sin(a) * 0.03f
                    role[i] = 1
                } else {
                    tx[i] = cx + cos(a) * 0.06f
                    ty[i] = cy + sin(a) * 0.045f
                    role[i] = 0
                }
            }
        }

        ParticleStoryScene.BAR_CHART_REDUCE -> {
            // 7 vertical columns reduced to short green bars
            val heights = listOf(0.24f, 0.20f, 0.26f, 0.22f, 0.18f, 0.23f, 0.19f)
            for (i in 0 until PARTICLE_COUNT) {
                val bar = i % 7
                val k = i / 7
                val maxCols = 63f
                val frac = (k / maxCols).coerceIn(0f, 1f)
                tx[i] = 0.17f + bar * 0.11f + ((k % 3) - 1) * 0.012f
                ty[i] = 0.80f - frac * heights[bar]
                role[i] = 1
            }
        }

        ParticleStoryScene.MOUNTAIN_PEAK -> {
            // Giant competitor bell-curve mountain with "You" green star at peak
            for (i in 0 until PARTICLE_COUNT) {
                if (i >= PARTICLE_COUNT - 12) {
                    val k = i - (PARTICLE_COUNT - 12)
                    val a = (k / 12f) * 2f * PI.toFloat()
                    tx[i] = 0.50f + cos(a) * 0.025f
                    ty[i] = 0.20f + sin(a) * 0.02f
                    role[i] = 1
                } else {
                    val u = ((i * 29) % 1000) / 1000f
                    val row = ((i * 53) % 1000) / 1000f
                    val y = 0.26f + row * 0.62f
                    val halfSpan = 0.40f * kotlin.math.sqrt(row)
                    tx[i] = 0.50f + (u * 2f - 1f) * halfSpan
                    ty[i] = y
                    role[i] = if (i % 6 == 0) 1 else 0
                }
            }
        }
    }
}

private fun renderBitmapTextPoints(text: String): List<Pair<Float, Float>> {
    val glyphs = mapOf(
        '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
        '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
        '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
        '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to listOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
        '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        '.' to listOf("00000", "00000", "00000", "00000", "00000", "01100", "01100"),
        '%' to listOf("11001", "11010", "00100", "00100", "01000", "10011", "00011"),
        '?' to listOf("01110", "10001", "00010", "00100", "00100", "00000", "00100")
    )
    val pts = mutableListOf<Pair<Float, Float>>()
    val charCount = text.length.coerceAtLeast(1)
    text.forEachIndexed { idx, ch ->
        val grid = glyphs[ch] ?: return@forEachIndexed
        val baseX = idx / charCount.toFloat()
        val charW = 0.85f / charCount
        for (r in grid.indices) {
            for (c in grid[r].indices) {
                if (grid[r][c] == '1') {
                    pts.add((baseX + (c / 5f) * charW) to (r / 6f))
                }
            }
        }
    }
    return pts
}
