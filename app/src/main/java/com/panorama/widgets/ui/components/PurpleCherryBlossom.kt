package com.panorama.widgets.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private data class CanopyCloud(
    val rx: Float,
    val ry: Float,
    val scaleW: Float,
    val scaleH: Float,
    val seed: Int,
    val layerBack: Boolean = false
)

private data class PetalParticle(
    val originXRatio: Float,
    val originYRatio: Float,
    val fallHeightRatio: Float,
    val speed: Float,
    val phaseOffset: Float,
    val driftLeftRatio: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val size: Float,
    val rotSpeed: Float,
    val useSoftTone: Boolean
)

/**
 * Árbol de cerezo detallado sin rocas, con colores emparejados y minimalistas
 * derivados del color principal del tema elegido por el usuario.
 */
@Composable
fun PurpleCherryTree(
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    // Paleta minimalista de 3 tonos muy cercanos y armónicos del color del tema
    val trunkColor = remember(accentColor, isDark) {
        lerp(
            accentColor,
            if (isDark) Color(0xFF1E1728) else Color(0xFF2D213B),
            if (isDark) 0.42f else 0.48f
        )
    }
    val bloomBase = remember(accentColor, isDark) {
        lerp(accentColor, if (isDark) Color(0xFF1D1528) else Color.White, if (isDark) 0.14f else 0.08f)
    }
    val bloomSoft = remember(accentColor, isDark) {
        lerp(accentColor, Color.White, if (isDark) 0.24f else 0.30f)
    }

    val backCanopies = remember {
        listOf(
            CanopyCloud(0.86f, 0.08f, 0.14f, 0.065f, 11, layerBack = true),
            CanopyCloud(0.73f, 0.12f, 0.13f, 0.060f, 12, layerBack = true),
            CanopyCloud(0.95f, 0.16f, 0.12f, 0.060f, 13, layerBack = true),
            CanopyCloud(0.56f, 0.10f, 0.11f, 0.052f, 14, layerBack = true),
            CanopyCloud(0.64f, 0.19f, 0.12f, 0.052f, 15, layerBack = true)
        )
    }

    val frontCanopies = remember {
        listOf(
            CanopyCloud(0.79f, 0.03f, 0.16f, 0.068f, 21),
            CanopyCloud(0.65f, 0.045f, 0.135f, 0.058f, 22),
            CanopyCloud(0.92f, 0.045f, 0.13f, 0.060f, 23),
            CanopyCloud(0.51f, 0.07f, 0.115f, 0.048f, 24),
            CanopyCloud(0.74f, 0.10f, 0.135f, 0.055f, 25),
            CanopyCloud(0.58f, 0.115f, 0.115f, 0.048f, 26),
            CanopyCloud(0.42f, 0.125f, 0.095f, 0.042f, 27),
            CanopyCloud(0.62f, 0.18f, 0.12f, 0.050f, 28),
            CanopyCloud(0.47f, 0.185f, 0.105f, 0.045f, 29),
            CanopyCloud(0.35f, 0.165f, 0.080f, 0.038f, 30),
            CanopyCloud(0.95f, 0.115f, 0.13f, 0.058f, 31),
            CanopyCloud(0.87f, 0.145f, 0.105f, 0.048f, 32),
            CanopyCloud(0.97f, 0.205f, 0.095f, 0.045f, 33)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        fun p(rx: Float, ry: Float) = Offset(w * rx, h * ry)

        val tColor = trunkColor.copy(alpha = 0.88f * alpha)
        val bBase = bloomBase.copy(alpha = 0.90f * alpha)
        val bSoft = bloomSoft.copy(alpha = 0.94f * alpha)

        // 1. Copas traseras suaves (profundidad unificada)
        backCanopies.forEach { cloud ->
            drawMinimalCanopyCloud(
                center = p(cloud.rx, cloud.ry),
                rx = w * cloud.scaleW,
                ry = h * cloud.scaleH,
                baseColor = trunkColor.copy(alpha = 0.45f * alpha),
                softColor = bBase,
                seed = cloud.seed,
                isBackLayer = true
            )
        }

        // 2. Tronco y ramas detalladas asomándose directo desde el borde derecho (sin rocas)
        drawCleanBranch(
            pts = listOf(p(0.89f, 0.24f), p(0.75f, 0.24f), p(0.58f, 0.20f), p(0.39f, 0.165f)),
            startWidth = w * 0.034f,
            endWidth = w * 0.007f,
            color = tColor
        )
        drawCleanBranch(
            pts = listOf(p(0.62f, 0.21f), p(0.56f, 0.18f), p(0.49f, 0.155f)),
            startWidth = w * 0.014f,
            endWidth = w * 0.004f,
            color = tColor
        )
        drawCleanBranch(
            pts = listOf(p(0.83f, 0.185f), p(0.70f, 0.155f), p(0.56f, 0.135f), p(0.43f, 0.115f)),
            startWidth = w * 0.028f,
            endWidth = w * 0.006f,
            color = tColor
        )
        drawCleanBranch(
            pts = listOf(p(0.95f, 0.255f), p(0.93f, 0.19f), p(0.94f, 0.12f), p(0.97f, 0.06f)),
            startWidth = w * 0.032f,
            endWidth = w * 0.008f,
            color = tColor
        )
        drawCleanBranch(
            pts = listOf(p(1.06f, 0.295f), p(0.91f, 0.265f), p(0.85f, 0.19f), p(0.79f, 0.11f), p(0.67f, 0.055f)),
            startWidth = w * 0.066f,
            endWidth = w * 0.011f,
            color = tColor
        )
        drawCleanBranch(
            pts = listOf(p(0.77f, 0.095f), p(0.64f, 0.075f), p(0.51f, 0.06f)),
            startWidth = w * 0.020f,
            endWidth = w * 0.005f,
            color = tColor
        )

        val twigs = listOf(
            p(0.46f, 0.18f) to p(0.34f, 0.195f),
            p(0.52f, 0.19f) to p(0.45f, 0.225f),
            p(0.58f, 0.135f) to p(0.52f, 0.095f),
            p(0.67f, 0.06f) to p(0.60f, 0.025f),
            p(0.76f, 0.09f) to p(0.82f, 0.035f),
            p(0.93f, 0.15f) to p(0.86f, 0.145f),
            p(0.96f, 0.21f) to p(0.99f, 0.185f)
        )
        twigs.forEach { (from, to) ->
            drawLine(
                color = tColor,
                start = from,
                end = to,
                strokeWidth = w * 0.006f,
                cap = StrokeCap.Round
            )
        }

        // 3. Copas frontales minimalistas (solo 2 tonos cercanos + florecitas limpias)
        frontCanopies.forEach { cloud ->
            drawMinimalCanopyCloud(
                center = p(cloud.rx, cloud.ry),
                rx = w * cloud.scaleW,
                ry = h * cloud.scaleH,
                baseColor = bBase,
                softColor = bSoft,
                seed = cloud.seed,
                isBackLayer = false
            )
        }
    }
}

private fun DrawScope.drawCleanBranch(
    pts: List<Offset>,
    startWidth: Float,
    endWidth: Float,
    color: Color
) {
    if (pts.size < 2) return
    val samples = 24
    val spine = List(samples + 1) { s -> evalPolyline(pts, s.toFloat() / samples) }
    val leftSide = mutableListOf<Offset>()
    val rightSide = mutableListOf<Offset>()

    for (i in spine.indices) {
        val t = i.toFloat() / (spine.size - 1)
        val cur = spine[i]
        val prev = spine[(i - 1).coerceAtLeast(0)]
        val next = spine[(i + 1).coerceAtMost(spine.lastIndex)]
        val dx = next.x - prev.x
        val dy = next.y - prev.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val halfW = (startWidth * (1f - t) + endWidth * t) * 0.5f

        leftSide.add(Offset(cur.x + nx * halfW, cur.y + ny * halfW))
        rightSide.add(Offset(cur.x - nx * halfW, cur.y - ny * halfW))
    }

    val bodyPath = Path().apply {
        moveTo(leftSide.first().x, leftSide.first().y)
        for (i in 1 until leftSide.size) lineTo(leftSide[i].x, leftSide[i].y)
        for (i in rightSide.indices.reversed()) lineTo(rightSide[i].x, rightSide[i].y)
        close()
    }
    drawPath(bodyPath, color)
}

private fun evalPolyline(pts: List<Offset>, t: Float): Offset {
    if (pts.size == 2) return lerpOffset(pts[0], pts[1], t)
    var cur = pts
    while (cur.size > 1) {
        cur = List(cur.size - 1) { i -> lerpOffset(cur[i], cur[i + 1], t) }
    }
    return cur[0]
}

private fun lerpOffset(a: Offset, b: Offset, t: Float) =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun DrawScope.drawMinimalCanopyCloud(
    center: Offset,
    rx: Float,
    ry: Float,
    baseColor: Color,
    softColor: Color,
    seed: Int,
    isBackLayer: Boolean
) {
    val rng = Random(seed)
    val blobCount = if (isBackLayer) 7 else 9

    for (i in 0 until blobCount) {
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        val dist = rng.nextFloat() * 0.75f
        val ox = cos(ang) * rx * dist
        val oy = sin(ang) * ry * dist + ry * 0.08f
        val r = rx * (0.26f + rng.nextFloat() * 0.16f)
        drawCircle(color = baseColor, radius = r, center = center + Offset(ox, oy))
    }

    if (isBackLayer) return

    for (i in 0 until 7) {
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        val dist = rng.nextFloat() * 0.65f
        val ox = cos(ang) * rx * dist - rx * 0.07f
        val oy = sin(ang) * ry * dist - ry * 0.09f
        val r = rx * (0.20f + rng.nextFloat() * 0.13f)
        drawCircle(color = softColor, radius = r, center = center + Offset(ox, oy))
    }

    for (i in 0 until 6) {
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        val dist = 0.22f + rng.nextFloat() * 0.78f
        val flowerPos = center + Offset(
            cos(ang) * rx * dist - rx * 0.05f,
            sin(ang) * ry * dist - ry * 0.07f
        )
        val flowerR = rx * (0.11f + rng.nextFloat() * 0.06f)
        drawCrispSakuraFlower(
            center = flowerPos,
            radius = flowerR,
            petalColor = softColor,
            coreColor = baseColor,
            rotationDeg = rng.nextFloat() * 72f
        )
    }
}

private fun DrawScope.drawCrispSakuraFlower(
    center: Offset,
    radius: Float,
    petalColor: Color,
    coreColor: Color,
    rotationDeg: Float = 0f
) {
    rotate(degrees = rotationDeg, pivot = center) {
        for (i in 0 until 5) {
            val angle = (i * 72f) * (PI / 180f)
            val petalCenter = Offset(
                center.x + cos(angle).toFloat() * radius * 0.62f,
                center.y + sin(angle).toFloat() * radius * 0.62f
            )
            drawCircle(color = petalColor, radius = radius * 0.48f, center = petalCenter)
        }
        drawCircle(color = coreColor, radius = radius * 0.22f, center = center)
    }
}

/**
 * Pétalos cayendo directamente desde la copa del árbol en los tonos emparejados del tema.
 */
@Composable
fun FallingBlossomPetals(
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    petalCount: Int = 24,
    alpha: Float = 1f
) {
    val petalMain = remember(accentColor, isDark) {
        lerp(accentColor, if (isDark) Color(0xFF1D1528) else Color.White, if (isDark) 0.14f else 0.08f)
            .copy(alpha = 0.78f)
    }
    val petalSoft = remember(accentColor, isDark) {
        lerp(accentColor, Color.White, if (isDark) 0.24f else 0.30f)
            .copy(alpha = 0.85f)
    }

    val petals = remember(petalCount) {
        val rng = Random(77)
        val canopyAnchors = listOf(
            Offset(0.88f, 0.05f),
            Offset(0.73f, 0.08f),
            Offset(0.56f, 0.10f),
            Offset(0.93f, 0.12f),
            Offset(0.78f, 0.14f),
            Offset(0.62f, 0.17f),
            Offset(0.45f, 0.15f)
        )
        List(petalCount) { idx ->
            val anchor = canopyAnchors[idx % canopyAnchors.size]
            PetalParticle(
                originXRatio = (anchor.x + (rng.nextFloat() - 0.5f) * 0.09f).coerceIn(0.36f, 0.97f),
                originYRatio = (anchor.y + (rng.nextFloat() - 0.5f) * 0.05f).coerceIn(0.03f, 0.20f),
                fallHeightRatio = 0.52f + rng.nextFloat() * 0.32f,
                speed = 0.10f + rng.nextFloat() * 0.09f,
                phaseOffset = rng.nextFloat(),
                driftLeftRatio = 0.10f + rng.nextFloat() * 0.22f,
                swayAmp = 14f + rng.nextFloat() * 20f,
                swayFreq = 1.4f + rng.nextFloat() * 1.6f,
                size = 7f + rng.nextFloat() * 7f,
                rotSpeed = (rng.nextFloat() - 0.5f) * 90f,
                useSoftTone = idx % 2 == 0
            )
        }
    }

    var elapsedNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                elapsedNanos = frameNanos - startNanos
            }
        }
    }

    val t = elapsedNanos / 1_000_000_000f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val petalPath = Path()

        petals.forEach { p ->
            val progress = (p.phaseOffset + t * p.speed) % 1f
            val y = (p.originYRatio + progress * p.fallHeightRatio) * h
            val x = (p.originXRatio - progress * p.driftLeftRatio) * w +
                sin(t * p.swayFreq + p.phaseOffset * 6.28f) * p.swayAmp

            val fadeEdge = when {
                progress < 0.12f -> (progress / 0.12f).coerceIn(0f, 1f)
                progress > 0.78f -> ((1f - progress) / 0.22f).coerceIn(0f, 1f)
                else -> 1f
            }

            val rotationDeg = t * p.rotSpeed + p.phaseOffset * 180f
            val baseColor = if (p.useSoftTone) petalSoft else petalMain

            rotate(degrees = rotationDeg, pivot = Offset(x, y)) {
                petalPath.reset()
                petalPath.moveTo(x, y - p.size)
                petalPath.quadraticTo(x + p.size * 0.90f, y - p.size * 0.1f, x, y + p.size)
                petalPath.quadraticTo(x - p.size * 0.90f, y - p.size * 0.1f, x, y - p.size)
                drawPath(
                    path = petalPath,
                    color = baseColor.copy(alpha = baseColor.alpha * fadeEdge * alpha)
                )
            }
        }
    }
}
