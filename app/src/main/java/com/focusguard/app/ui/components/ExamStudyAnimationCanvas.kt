package com.focusguard.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.focusguard.app.data.model.ExamAnimType
import com.focusguard.app.ui.theme.GuardGold
import com.focusguard.app.ui.theme.GuardGreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exam-Specific Animated Student-Studying Scene (60fps Jetpack Compose Canvas).
 * Renders a distinct studying desk & live domain-specific props for every exam:
 * NEET (DNA + ECG), IIT JEE (Bohr atom + projectile parabola), UPSC (rotating globe + pillar),
 * Class 10 (geometry compass + 95%+ bar), Class 12 (titration flask + wave),
 * Banking/SSC (speed timer + analytics), GATE/CAT (precision gears + percentile curve),
 * Coding (glowing laptop + scrolling code), General (turning pages + fireflies).
 */
@Composable
fun ExamStudyAnimationCanvas(
    animType: ExamAnimType,
    modifier: Modifier = Modifier,
    isActiveFocus: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "ExamStudyAnim")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "StudyPhase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val deskY = h * 0.78f
        val accent = examAccentColor(animType)

        // Subtle glowing study lamp aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = if (isActiveFocus) 0.24f else 0.16f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.48f),
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.5f, h * 0.48f)
        )

        // Desk surface
        drawRoundRect(
            color = Color(0xFF1F2821),
            topLeft = Offset(w * 0.12f, deskY),
            size = Size(w * 0.76f, 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )

        // Desk lamp on left
        drawDeskLamp(w * 0.20f, deskY, accent, phase)

        // Animated Student Silhouette at Desk (tailored posture/prop per exam)
        drawStudyingStudent(
            cx = w * 0.48f,
            deskY = deskY,
            accent = accent,
            phase = phase,
            isCoding = animType == ExamAnimType.CODING_TECH
        )

        // Exam-specific live animated props!
        when (animType) {
            ExamAnimType.NEET_MEDICAL -> drawNeetProps(w, h, deskY, phase, accent)
            ExamAnimType.IIT_JEE_ENGINEERING -> drawJeeProps(w, h, deskY, phase, accent)
            ExamAnimType.UPSC_CIVIL_SERVICES -> drawUpscProps(w, h, deskY, phase, accent)
            ExamAnimType.CLASS_10_BOARDS -> drawClass10Props(w, h, deskY, phase, accent)
            ExamAnimType.CLASS_12_BOARDS -> drawClass12Props(w, h, deskY, phase, accent)
            ExamAnimType.BANKING_SSC -> drawBankingProps(w, h, deskY, phase, accent)
            ExamAnimType.GATE_CAT -> drawGateCatProps(w, h, deskY, phase, accent)
            ExamAnimType.CODING_TECH -> drawCodingProps(w, h, deskY, phase, accent)
            ExamAnimType.GENERAL_STUDY -> drawGeneralProps(w, h, deskY, phase, accent)
        }
    }
}

private fun examAccentColor(type: ExamAnimType): Color = when (type) {
    ExamAnimType.NEET_MEDICAL -> Color(0xFF66F252)
    ExamAnimType.IIT_JEE_ENGINEERING -> Color(0xFF4CD4FF)
    ExamAnimType.UPSC_CIVIL_SERVICES -> Color(0xFFFFC947)
    ExamAnimType.CLASS_10_BOARDS -> Color(0xFF8CFF5E)
    ExamAnimType.CLASS_12_BOARDS -> Color(0xFF5EEAD4)
    ExamAnimType.BANKING_SSC -> Color(0xFFFFA94D)
    ExamAnimType.GATE_CAT -> Color(0xFFB197FC)
    ExamAnimType.CODING_TECH -> Color(0xFF56F08A)
    ExamAnimType.GENERAL_STUDY -> GuardGreen
}

private fun DrawScope.drawDeskLamp(x: Float, deskY: Float, accent: Color, phase: Float) {
    val headX = x + 10.dp.toPx()
    val headY = deskY - 46.dp.toPx()
    drawLine(Color(0xFF4B5C4E), Offset(x, deskY), Offset(x - 6.dp.toPx(), deskY - 26.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
    drawLine(Color(0xFF4B5C4E), Offset(x - 6.dp.toPx(), deskY - 26.dp.toPx()), Offset(headX, headY), 2.5.dp.toPx(), StrokeCap.Round)
    // Lamp cone glow
    val cone = Path().apply {
        moveTo(headX, headY + 4.dp.toPx())
        lineTo(headX + 42.dp.toPx(), deskY)
        lineTo(headX - 8.dp.toPx(), deskY)
        close()
    }
    val glowAlpha = 0.11f + 0.04f * sin(phase * 2f * PI).toFloat()
    drawPath(cone, color = accent.copy(alpha = glowAlpha))
    drawCircle(accent, 4.5.dp.toPx(), Offset(headX, headY))
}

private fun DrawScope.drawStudyingStudent(
    cx: Float,
    deskY: Float,
    accent: Color,
    phase: Float,
    isCoding: Boolean
) {
    val bob = sin(phase * 2f * PI).toFloat() * 1.8.dp.toPx()
    val nod = if (isCoding) 0f else sin(phase * 4f * PI).toFloat() * 1.2.dp.toPx()

    // Shoulders / torso leaning over desk
    drawArc(
        brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), Color(0xFF1F4222))),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - 22.dp.toPx(), deskY - 22.dp.toPx() + bob * 0.4f),
        size = Size(44.dp.toPx(), 42.dp.toPx())
    )

    // Head leaning slightly forward
    val headX = cx - 2.dp.toPx()
    val headY = deskY - 34.dp.toPx() + bob + nod
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFE9F7E4), accent)),
        radius = 12.dp.toPx(),
        center = Offset(headX, headY)
    )
    // Glasses / focus visor hint
    drawRoundRect(
        color = Color(0xFF102014),
        topLeft = Offset(headX - 7.dp.toPx(), headY - 2.dp.toPx()),
        size = Size(14.dp.toPx(), 4.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx())
    )

    // Writing / typing hand motion
    val writeOffset = sin(phase * 6f * PI).toFloat() * 4.dp.toPx()
    if (!isCoding) {
        // Open book on desk
        drawRoundRect(
            color = Color(0xFFEAF3E8),
            topLeft = Offset(cx - 18.dp.toPx(), deskY - 7.dp.toPx()),
            size = Size(34.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
        drawLine(
            color = accent,
            start = Offset(cx - 1.dp.toPx(), deskY - 7.dp.toPx()),
            end = Offset(cx - 1.dp.toPx(), deskY),
            strokeWidth = 1.5.dp.toPx()
        )
        // Pen moving across page
        drawLine(
            color = GuardGold,
            start = Offset(cx + 8.dp.toPx() + writeOffset, deskY - 12.dp.toPx()),
            end = Offset(cx + 4.dp.toPx() + writeOffset, deskY - 4.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    } else {
        // Glowing laptop on desk
        drawRoundRect(
            color = Color(0xFF2B3830),
            topLeft = Offset(cx - 14.dp.toPx(), deskY - 24.dp.toPx()),
            size = Size(30.dp.toPx(), 20.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.28f),
            topLeft = Offset(cx - 11.dp.toPx(), deskY - 21.dp.toPx()),
            size = Size(24.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

private fun DrawScope.drawNeetProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // 1. Twisting DNA Double Helix on right
    val dnaX = w * 0.78f
    val topY = h * 0.18f
    val botY = deskY - 12.dp.toPx()
    val rungs = 12
    for (i in 0..rungs) {
        val t = i / rungs.toFloat()
        val y = topY + (botY - topY) * t
        val ang = t * 2.4f * PI.toFloat() + phase * 2f * PI.toFloat()
        val dx = sin(ang) * 14.dp.toPx()
        drawLine(accent.copy(alpha = 0.35f), Offset(dnaX - dx, y), Offset(dnaX + dx, y), 1.4.dp.toPx())
        drawCircle(accent, 2.8.dp.toPx(), Offset(dnaX - dx, y))
        drawCircle(Color(0xFFFF7A85), 2.8.dp.toPx(), Offset(dnaX + dx, y))
    }
    // 2. Pulsing ECG heartbeat trace at top-left
    val ecgPath = Path()
    val ecgStartX = w * 0.16f
    val ecgY = h * 0.24f
    val ecgW = w * 0.42f
    val steps = 40
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = ecgStartX + ecgW * t
        val wavePos = ((t - phase + 1f) % 1f)
        val spike = when {
            wavePos in 0.45f..0.49f -> -14.dp.toPx()
            wavePos in 0.49f..0.53f -> 8.dp.toPx()
            wavePos in 0.53f..0.56f -> -5.dp.toPx()
            else -> 0f
        }
        if (i == 0) ecgPath.moveTo(x, ecgY + spike) else ecgPath.lineTo(x, ecgY + spike)
    }
    drawPath(ecgPath, accent.copy(alpha = 0.8f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawJeeProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // 1. Orbiting Bohr Atom on right
    val atomC = Offset(w * 0.77f, h * 0.36f)
    val rx = 24.dp.toPx()
    val ry = 9.dp.toPx()
    drawCircle(GuardGold, 4.dp.toPx(), atomC)
    listOf(0f, 60f, 120f).forEachIndexed { idx, deg ->
        rotate(deg, pivot = atomC) {
            drawOval(
                color = accent.copy(alpha = 0.45f),
                topLeft = Offset(atomC.x - rx, atomC.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(1.3.dp.toPx())
            )
            val a = (phase * 2f * PI + idx * 2.0).toFloat()
            drawCircle(
                color = accent,
                radius = 2.6.dp.toPx(),
                center = Offset(atomC.x + rx * cos(a), atomC.y + ry * sin(a))
            )
        }
    }
    // 2. Parabolic trajectory curve at top-left
    val pStartX = w * 0.16f
    val pEndX = w * 0.54f
    val baseY = h * 0.32f
    val para = Path().apply {
        moveTo(pStartX, baseY)
        quadraticTo((pStartX + pEndX) / 2f, baseY - 34.dp.toPx(), pEndX, baseY)
    }
    drawPath(para, accent.copy(alpha = 0.5f), style = Stroke(1.8.dp.toPx()))
    val u = phase
    val bx = (1 - u) * (1 - u) * pStartX + 2 * (1 - u) * u * ((pStartX + pEndX) / 2f) + u * u * pEndX
    val by = (1 - u) * (1 - u) * baseY + 2 * (1 - u) * u * (baseY - 34.dp.toPx()) + u * u * baseY
    drawCircle(GuardGold, 3.5.dp.toPx(), Offset(bx, by))
}

private fun DrawScope.drawUpscProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // 1. Rotating Wireframe Globe on right
    val gc = Offset(w * 0.77f, h * 0.38f)
    val gr = 22.dp.toPx()
    drawCircle(accent.copy(alpha = 0.65f), gr, gc, style = Stroke(1.6.dp.toPx()))
    drawLine(accent.copy(alpha = 0.4f), Offset(gc.x - gr, gc.y), Offset(gc.x + gr, gc.y), 1.2.dp.toPx())
    val meridianW = (cos(phase * 2f * PI).toFloat() * gr).coerceAtLeast(3.dp.toPx())
    drawOval(
        color = accent.copy(alpha = 0.55f),
        topLeft = Offset(gc.x - meridianW, gc.y - gr),
        size = Size(meridianW * 2f, gr * 2f),
        style = Stroke(1.3.dp.toPx())
    )
    // 2. Stacked thick books on desk right
    listOf(Color(0xFF2D4739), Color(0xFF473A1D), Color(0xFF27394A)).forEachIndexed { i, col ->
        drawRoundRect(
            color = col,
            topLeft = Offset(w * 0.67f, deskY - ((i + 1) * 7).dp.toPx()),
            size = Size(28.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

private fun DrawScope.drawClass10Props(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // Rotating geometry triangle + rising 95%+ board bar
    val tc = Offset(w * 0.77f, h * 0.34f)
    rotate(phase * 360f, pivot = tc) {
        val tri = Path().apply {
            moveTo(tc.x, tc.y - 16.dp.toPx())
            lineTo(tc.x + 15.dp.toPx(), tc.y + 12.dp.toPx())
            lineTo(tc.x - 15.dp.toPx(), tc.y + 12.dp.toPx())
            close()
        }
        drawPath(tri, accent.copy(alpha = 0.75f), style = Stroke(2.dp.toPx()))
    }
    // Rising 4-bar score progress
    val barBase = deskY - 6.dp.toPx()
    listOf(0.45f, 0.62f, 0.80f, 0.96f).forEachIndexed { idx, frac ->
        val animH = (28.dp.toPx() * frac) * (0.85f + 0.15f * sin((phase + idx * 0.2f) * 2f * PI).toFloat())
        drawRoundRect(
            color = if (idx == 3) GuardGold else accent.copy(alpha = 0.7f),
            topLeft = Offset(w * 0.68f + idx * 8.dp.toPx(), barBase - animH),
            size = Size(5.dp.toPx(), animH),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

private fun DrawScope.drawClass12Props(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // 1. Bubbling titration flask on right
    val fx = w * 0.78f
    val fy = deskY - 4.dp.toPx()
    val flask = Path().apply {
        moveTo(fx - 4.dp.toPx(), fy - 34.dp.toPx())
        lineTo(fx + 4.dp.toPx(), fy - 34.dp.toPx())
        lineTo(fx + 4.dp.toPx(), fy - 22.dp.toPx())
        lineTo(fx + 14.dp.toPx(), fy)
        lineTo(fx - 14.dp.toPx(), fy)
        lineTo(fx - 4.dp.toPx(), fy - 22.dp.toPx())
        close()
    }
    drawPath(flask, accent.copy(alpha = 0.22f))
    drawPath(flask, accent, style = Stroke(1.8.dp.toPx()))
    // Rising bubbles inside flask
    for (b in 0..2) {
        val bt = (phase + b * 0.33f) % 1f
        drawCircle(GuardGold, 2.dp.toPx(), Offset(fx + (b - 1) * 4.dp.toPx(), fy - bt * 24.dp.toPx()))
    }
    // 2. AC sine wave at top
    val wave = Path()
    for (i in 0..32) {
        val t = i / 32f
        val wx = w * 0.18f + w * 0.36f * t
        val wy = h * 0.24f + sin((t * 3f + phase) * 2f * PI).toFloat() * 8.dp.toPx()
        if (i == 0) wave.moveTo(wx, wy) else wave.lineTo(wx, wy)
    }
    drawPath(wave, accent.copy(alpha = 0.7f), style = Stroke(1.8.dp.toPx()))
}

private fun DrawScope.drawBankingProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // Speed-timer dial on right
    val cc = Offset(w * 0.77f, h * 0.38f)
    val cr = 20.dp.toPx()
    drawCircle(accent.copy(alpha = 0.55f), cr, cc, style = Stroke(2.dp.toPx()))
    val handA = phase * 2f * PI.toFloat() - (PI / 2f).toFloat()
    drawLine(GuardGold, cc, Offset(cc.x + cr * 0.75f * cos(handA), cc.y + cr * 0.75f * sin(handA)), 2.dp.toPx(), StrokeCap.Round)
    // Bar analytics
    listOf(0.5f, 0.8f, 0.65f, 0.95f).forEachIndexed { idx, frac ->
        val bh = 22.dp.toPx() * frac
        drawRoundRect(
            color = accent.copy(alpha = 0.8f),
            topLeft = Offset(w * 0.68f + idx * 7.dp.toPx(), deskY - bh),
            size = Size(4.5.dp.toPx(), bh),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

private fun DrawScope.drawGateCatProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // Rotating engineering gear + 99.9%ile bell curve
    val gc = Offset(w * 0.78f, h * 0.34f)
    rotate(phase * 360f, pivot = gc) {
        drawCircle(accent, 14.dp.toPx(), gc, style = Stroke(2.2.dp.toPx()))
        for (i in 0 until 8) {
            val a = (i * 45.0 * PI / 180.0).toFloat()
            drawLine(
                accent,
                Offset(gc.x + 12.dp.toPx() * cos(a), gc.y + 12.dp.toPx() * sin(a)),
                Offset(gc.x + 18.dp.toPx() * cos(a), gc.y + 18.dp.toPx() * sin(a)),
                2.5.dp.toPx(),
                StrokeCap.Round
            )
        }
    }
    // Percentile curve climbing to peak
    val curve = Path().apply {
        moveTo(w * 0.64f, deskY - 4.dp.toPx())
        cubicTo(w * 0.72f, deskY - 4.dp.toPx(), w * 0.74f, deskY - 30.dp.toPx(), w * 0.78f, deskY - 30.dp.toPx())
        cubicTo(w * 0.82f, deskY - 30.dp.toPx(), w * 0.84f, deskY - 4.dp.toPx(), w * 0.90f, deskY - 4.dp.toPx())
    }
    drawPath(curve, accent.copy(alpha = 0.65f), style = Stroke(1.8.dp.toPx()))
    drawCircle(GuardGold, 3.2.dp.toPx(), Offset(w * 0.78f, deskY - 30.dp.toPx()))
}

private fun DrawScope.drawCodingProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // Floating code window on right with scrolling neon syntax lines + coffee steam
    val winX = w * 0.65f
    val winY = h * 0.22f
    val winW = w * 0.25f
    val winH = 38.dp.toPx()
    drawRoundRect(
        color = Color(0xFF15201A),
        topLeft = Offset(winX, winY),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(6.dp.toPx())
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.45f),
        topLeft = Offset(winX, winY),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(6.dp.toPx()),
        style = Stroke(1.2.dp.toPx())
    )
    for (row in 0..3) {
        val scrollOffset = ((phase * 4f + row) % 4f) / 4f
        val ly = winY + 8.dp.toPx() + scrollOffset * (winH - 14.dp.toPx())
        val lineW = winW * (0.4f + ((row * 37) % 40) / 100f)
        drawLine(
            color = if (row % 2 == 0) accent else GuardGold,
            start = Offset(winX + 6.dp.toPx(), ly),
            end = Offset(winX + 6.dp.toPx() + lineW, ly),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    // Coffee mug on desk + steam
    val mx = w * 0.76f
    drawRoundRect(
        color = Color(0xFF39463D),
        topLeft = Offset(mx, deskY - 11.dp.toPx()),
        size = Size(11.dp.toPx(), 11.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx())
    )
    val steamY = deskY - 14.dp.toPx() - phase * 10.dp.toPx()
    drawCircle(Color.White.copy(alpha = (1f - phase) * 0.45f), 2.dp.toPx(), Offset(mx + 5.dp.toPx(), steamY))
}

private fun DrawScope.drawGeneralProps(w: Float, h: Float, deskY: Float, phase: Float, accent: Color) {
    // Drifting calm focus fireflies
    for (i in 0 until 7) {
        val t = (phase + i * 0.14f) % 1f
        val fx = w * (0.20f + ((i * 29) % 65) / 100f) + sin(t * 2f * PI).toFloat() * 8.dp.toPx()
        val fy = deskY - 18.dp.toPx() - t * (h * 0.45f)
        val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.85f
        drawCircle(accent.copy(alpha = alpha), 2.5.dp.toPx(), Offset(fx, fy))
    }
}
