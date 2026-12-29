package dev.musyc.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.musyc.app.data.Song
import dev.musyc.app.play.AudioSpectrum
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Orange
import dev.musyc.app.ui.theme.PanelEdge
import dev.musyc.app.ui.theme.PanelFill
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

// Metal / grain design language adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors)

private val grainTile: ImageBitmap by lazy {
    val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    val random = Random(61)
    val pixels = IntArray(128 * 128)
    for (i in pixels.indices) {
        val light = random.nextBoolean()
        val alpha = random.nextInt(3, 24)
        pixels[i] = if (light) {
            (alpha shl 24) or 0x00FFFFFF
        } else {
            (alpha shl 24)
        }
    }
    bitmap.setPixels(pixels, 0, 128, 0, 0, 128, 128)
    bitmap.asImageBitmap()
}

fun Modifier.metalPanel(radius: Dp = 10.dp): Modifier = this
    .clip(RoundedCornerShape(radius))
    .drawWithCache {
        val corner = CornerRadius(radius.toPx())
        val grain = ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
        val stroke = 2.dp.toPx()
        val inner = 4.dp.toPx()
        onDrawWithContent {
            drawRoundRect(color = PanelFill, cornerRadius = corner)
            drawRect(brush = grain, alpha = 0.55f)
            drawContent()
            drawRoundRect(
                color = PanelEdge,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = corner,
                style = Stroke(width = stroke),
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(inner, inner),
                size = Size(size.width - inner * 2, size.height - inner * 2),
                cornerRadius = CornerRadius((radius - 2.dp).toPx().coerceAtLeast(0f)),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }

fun Modifier.blackPanel(radius: Dp = 8.dp, fill: Color = Ink): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(fill)
    .border(1.dp, Color(0xFF353633), RoundedCornerShape(radius))

@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Muted,
    size: Int = 9,
    fontFamily: FontFamily = PixelFontFamily,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        lineHeight = (size + 3).sp,
        letterSpacing = 1.1.sp,
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun TapeMark(
    modifier: Modifier = Modifier,
    color: Color = Amber,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cutout = Ink
        // 磁带外壳：圆角矩形实心磁带，深色卷轴窗 + 底部梯形磁头缺口。
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.04f, h * 0.14f),
            size = Size(w * 0.92f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.10f),
        )
        drawRoundRect(
            color = cutout,
            topLeft = Offset(w * 0.16f, h * 0.25f),
            size = Size(w * 0.68f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.055f),
        )
        // 卷轴之间露出的磁带
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.26f, h * 0.52f),
            size = Size(w * 0.48f, h * 0.035f),
            cornerRadius = CornerRadius(w * 0.02f),
        )
        val reelY = h * 0.42f
        val reelR = w * 0.105f
        listOf(w * 0.33f, w * 0.67f).forEach { reelX ->
            val center = Offset(reelX, reelY)
            drawCircle(color = color, radius = reelR, center = center)
            drawCircle(color = cutout, radius = reelR * 0.53f, center = center)
            drawCircle(color = color, radius = reelR * 0.18f, center = center)
        }
        val notch = Path().apply {
            moveTo(w * 0.25f, h * 0.86f)
            lineTo(w * 0.34f, h * 0.68f)
            lineTo(w * 0.66f, h * 0.68f)
            lineTo(w * 0.75f, h * 0.86f)
            close()
        }
        drawPath(path = notch, color = cutout)
        listOf(
            Offset(w * 0.14f, h * 0.22f),
            Offset(w * 0.86f, h * 0.22f),
            Offset(w * 0.14f, h * 0.78f),
            Offset(w * 0.86f, h * 0.78f),
        ).forEach { dot ->
            drawCircle(color = cutout, radius = w * 0.025f, center = dot)
        }
    }
}

enum class TransportKind { Play, Pause, Next, Previous }

@Composable
fun TransportIcon(
    kind: TransportKind,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (kind) {
            TransportKind.Play -> {
                val p = Path().apply {
                    moveTo(w * 0.30f, h * 0.18f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.30f, h * 0.82f)
                    close()
                }
                drawPath(p, tint)
            }
            TransportKind.Pause -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.27f, h * 0.18f),
                    size = Size(w * 0.15f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.03f),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.58f, h * 0.18f),
                    size = Size(w * 0.15f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.03f),
                )
            }
            TransportKind.Previous -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.20f, h * 0.20f),
                    size = Size(w * 0.10f, h * 0.60f),
                    cornerRadius = CornerRadius(w * 0.02f),
                )
                val p = Path().apply {
                    moveTo(w * 0.78f, h * 0.20f)
                    lineTo(w * 0.78f, h * 0.80f)
                    lineTo(w * 0.36f, h * 0.50f)
                    close()
                }
                drawPath(p, tint)
            }
            TransportKind.Next -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.70f, h * 0.20f),
                    size = Size(w * 0.10f, h * 0.60f),
                    cornerRadius = CornerRadius(w * 0.02f),
                )
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.20f)
                    lineTo(w * 0.22f, h * 0.80f)
                    lineTo(w * 0.64f, h * 0.50f)
                    close()
                }
                drawPath(p, tint)
            }
        }
    }
}

@Composable
fun TransportButton(
    kind: TransportKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Paper,
    iconSize: Dp = 22.dp,
    buttonSize: Dp = 48.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        TransportIcon(
            kind = kind,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun CassetteArt(
    song: Song?,
    playing: Boolean,
    modifier: Modifier = Modifier,
    miniature: Boolean = false,
) {
    BoxWithConstraints(modifier.aspectRatio(1.42f).metalPanel(10.dp)) {
        val panelWidth = maxWidth
        val panelHeight = maxHeight
        val small = miniature || panelWidth < 160.dp
        var angle by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(playing) {
            if (!playing) return@LaunchedEffect
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    val dt = (now - last) / 1_000_000_000f
                    last = now
                    angle = (angle + dt * 120f) % 360f
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
                .clip(RoundedCornerShape(9.dp)),
        ) {
            val cover = song?.coverUrl
            if (cover.isNullOrBlank()) {
                SunsetTapeLabel(Modifier.matchParentSize())
            } else {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            // Warm label band, keeps text readable over both cover art and fallback.
            if (!small) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(panelHeight * 0.42f)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xEAF1D8B0), Color(0xDDE8C69B), Color(0x00E8C69B)),
                            ),
                        ),
                )
                Column(Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                    Text(
                        text = song?.title ?: "YOUR MUSIC",
                        color = Color(0xFF2A2019),
                        fontFamily = PixelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (panelWidth < 230.dp) 12.sp else 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = (song?.artists ?: "MUSYC RECORDING").uppercase(),
                        color = Color(0xB33A2A1F),
                        fontFamily = PixelFontFamily,
                        fontSize = if (panelWidth < 230.dp) 7.sp else 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "A",
                    color = Color(0xB33A2A1F),
                    fontFamily = PixelFontFamily,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(1.dp, Color(0xFF8C775E), RoundedCornerShape(9.dp)),
            )
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val housingW = w * 0.62f
                val housingH = h * 0.35f
                val left = (w - housingW) / 2f
                val top = h * 0.47f
                drawRoundRect(
                    color = Color(0xF2161210),
                    topLeft = Offset(left, top),
                    size = Size(housingW, housingH),
                    cornerRadius = CornerRadius(h * 0.07f),
                )
                drawRoundRect(
                    color = Color(0xFF83705B),
                    topLeft = Offset(left, top),
                    size = Size(housingW, housingH),
                    cornerRadius = CornerRadius(h * 0.07f),
                    style = Stroke(width = w * 0.008f),
                )
                val r = housingH * 0.36f
                val centers = listOf(
                    Offset(w * 0.345f, top + housingH * 0.50f),
                    Offset(w * 0.655f, top + housingH * 0.50f),
                )
                centers.forEach { c ->
                    drawCircle(Color(0xFF070605), r * 1.05f, c)
                    drawCircle(Color(0xFF9F8A70), r, c, style = Stroke(w * 0.010f))
                    rotate(angle, pivot = c) {
                        drawCircle(Color(0xFFD7C8AE), r * 0.58f, c)
                        drawCircle(Color(0xFF4C3C2E), r * 0.29f, c)
                        for (k in 0 until 3) {
                            val a = k * (2.0 * Math.PI / 3.0)
                            val end = Offset(
                                c.x + cos(a).toFloat() * r * 0.56f,
                                c.y + sin(a).toFloat() * r * 0.56f,
                            )
                            drawLine(
                                color = Color(0xFF4C3C2E),
                                start = c,
                                end = end,
                                strokeWidth = w * 0.013f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
                // Bottom centre tape-head window / label strip.
                val path = Path().apply {
                    moveTo(w * 0.36f, h * 0.995f)
                    lineTo(w * 0.40f, h * 0.87f)
                    lineTo(w * 0.60f, h * 0.87f)
                    lineTo(w * 0.64f, h * 0.995f)
                    close()
                }
                drawPath(path, Color(0xCC211C18))
                drawPath(
                    path,
                    Color(0xFF6F5D4A),
                    style = Stroke(width = w * 0.006f, join = StrokeJoin.Round),
                )
            }
        }
    }
}

@Composable
private fun SunsetTapeLabel(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFE7C7A0),
                    Color(0xFFDDA37F),
                    Color(0xFFC17B75),
                    Color(0xFF80546F),
                    Color(0xFF30243B),
                ),
            ),
        )
        // Sun and layered hills, a tiny nod to the Sublaky tape label.
        drawCircle(
            color = Color(0xFFF4C48B),
            radius = h * 0.18f,
            center = Offset(w * 0.68f, h * 0.42f),
        )
        val farHills = Path().apply {
            moveTo(0f, h * 0.70f)
            lineTo(w * 0.18f, h * 0.55f)
            lineTo(w * 0.34f, h * 0.68f)
            lineTo(w * 0.52f, h * 0.50f)
            lineTo(w * 0.74f, h * 0.68f)
            lineTo(w, h * 0.54f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(farHills, Color(0xFF4C3955))
        val nearHills = Path().apply {
            moveTo(0f, h * 0.82f)
            lineTo(w * 0.26f, h * 0.68f)
            lineTo(w * 0.48f, h * 0.82f)
            lineTo(w * 0.72f, h * 0.66f)
            lineTo(w, h * 0.84f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(nearHills, Color(0xFF2A2030))
    }
}

@Composable
fun SpectrumView(
    playing: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    var frame by remember { mutableStateOf(FloatArray(AudioSpectrum.BAND_COUNT)) }
    LaunchedEffect(playing) {
        if (!playing) {
            frame = FloatArray(AudioSpectrum.BAND_COUNT)
            return@LaunchedEffect
        }
        AudioSpectrum.observers.incrementAndGet()
        try {
            while (true) {
                withFrameNanos { }
                delay(32)
                val target = FloatArray(AudioSpectrum.BAND_COUNT)
                AudioSpectrum.copyInto(target)
                val previous = frame
                frame = FloatArray(AudioSpectrum.BAND_COUNT) { i ->
                    max(target[i], previous[i] * 0.76f)
                }
            }
        } finally {
            AudioSpectrum.observers.decrementAndGet()
            frame = FloatArray(AudioSpectrum.BAND_COUNT)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF070809))
            .border(1.dp, Color(0xFF30312E), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val cols = AudioSpectrum.BAND_COUNT
            val rows = if (compact) 10 else 16
            val gap = 1.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val low = Color(0xFFFFB84F)
            val high = Color(0xFFFF542B)
            val off = Color(0xFF241B12)
            val radius = CornerRadius(0.7.dp.toPx())
            for (c in 0 until cols) {
                val level = frame.getOrElse(c) { 0f }.coerceIn(0f, 1f)
                val lit = (level * rows).toInt().coerceIn(0, rows)
                val tint = lerp(low, high, c.toFloat() / (cols - 1))
                for (r in 0 until rows) {
                    val x = c * (cellW + gap)
                    val y = size.height - (r + 1) * cellH - r * gap
                    drawRoundRect(
                        color = if (r < lit) tint else off,
                        topLeft = Offset(x, y),
                        size = Size(cellW, cellH),
                        cornerRadius = radius,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("60 Hz", size = if (compact) 7 else 8, color = Color(0xFF8E8C87))
            Spacer(Modifier.weight(1f))
            Eyebrow("AUDIO SPECTRUM", size = if (compact) 7 else 8, color = Color(0xFF8E8C87))
            Spacer(Modifier.weight(1f))
            Eyebrow("16 kHz", size = if (compact) 7 else 8, color = Color(0xFF8E8C87))
        }
    }
}

@Composable
fun RetroProgress(
    value: Float,
    enabled: Boolean,
    onSeekFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(0f) }
    val shown = if (dragging) local else value.coerceIn(0f, 1f)
    var widthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val thumbRadius = with(density) { 8.dp.toPx() }
    fun fractionAt(x: Float): Float {
        val usable = (widthPx - thumbRadius * 2).coerceAtLeast(1f)
        return ((x - thumbRadius) / usable).coerceIn(0f, 1f)
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(enabled, widthPx) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    local = fractionAt(down.position.x)
                    drag(down.id) { change ->
                        local = fractionAt(change.position.x)
                        change.consume()
                    }
                    dragging = false
                    onSeekFinished(local)
                }
            },
    ) {
        val r = 8.dp.toPx()
        val x0 = r
        val x1 = size.width - r
        val cy = size.height / 2f
        val trackH = 4.dp.toPx()
        val cx = x0 + (x1 - x0) * shown
        val inactive = if (enabled) Color(0xFF474641) else Color(0xFF31322F)
        drawRoundRect(
            color = inactive,
            topLeft = Offset(x0, cy - trackH / 2f),
            size = Size((x1 - x0).coerceAtLeast(1f), trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        if (cx > x0) {
            val fill = Brush.horizontalGradient(
                colors = if (enabled) {
                    listOf(Color(0xFFFFC87D), Color(0xFFFF9846), Color(0xFFDD5E2C))
                } else {
                    listOf(Color(0xFF4A3B2F), Color(0xFF493426))
                },
                startX = x0,
                endX = x1,
            )
            drawRoundRect(
                brush = fill,
                topLeft = Offset(x0, cy - trackH / 2f),
                size = Size((cx - x0).coerceAtLeast(trackH), trackH),
                cornerRadius = CornerRadius(trackH / 2f),
            )
        }
        if (enabled) {
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = r + 1.dp.toPx(),
                center = Offset(cx, cy + 1.2.dp.toPx()),
            )
        }
        drawCircle(
            brush = Brush.verticalGradient(
                colors = if (enabled) {
                    listOf(Color(0xFFFFF8EA), Color(0xFFC8BBA4))
                } else {
                    listOf(Color(0xFF8B867C), Color(0xFF5E5A52))
                },
                startY = cy - r,
                endY = cy + r,
            ),
            radius = r,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = if (enabled) Color(0xFF3F3A32) else Color(0xFF2E2D2A),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
fun RetroTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    eyebrow: String? = null,
    titleFontFamily: FontFamily = PixelFontFamily,
    eyebrowFontFamily: FontFamily = PixelFontFamily,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Paper,
                    modifier = Modifier.size(24.dp),
                )
            }
        } else {
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Paper,
                fontFamily = titleFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!eyebrow.isNullOrBlank()) {
                Eyebrow(text = eyebrow, color = Color(0xFF9C958A), fontFamily = eyebrowFontFamily)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
fun RetroTopAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Paper,
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) color else Muted.copy(alpha = 0.5f),
            fontFamily = PixelFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun RetroActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    eyebrow: String? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (primary) {
                    Modifier
                        .background(Amber)
                        .border(1.dp, Color(0xFFFFC38E), RoundedCornerShape(6.dp))
                } else {
                    Modifier
                        .metalPanel(6.dp)
                        .border(1.dp, Color(0xFF5C5D58), RoundedCornerShape(6.dp))
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = text,
                color = if (primary) Ink else if (enabled) Paper else Muted.copy(alpha = 0.5f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            if (eyebrow != null) {
                Eyebrow(
                    text = eyebrow,
                    color = if (primary) Color(0xCC3A1900) else Muted.copy(alpha = 0.7f),
                    size = 8,
                )
            }
        }
    }
}

@Composable
fun RetroEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: @Composable BoxScope.() -> Unit = {
        TapeMark(modifier = Modifier.size(38.dp), color = Muted.copy(alpha = 0.55f))
    },
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.025f))
            .border(1.dp, Color(0xFF2D2E2D), RoundedCornerShape(12.dp))
            .padding(horizontal = 22.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, content = icon)
        Text(
            text = title,
            color = Paper,
            fontFamily = PixelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
        )
        if (!message.isBlank()) {
            Text(
                text = message,
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun RetroLoading(
    modifier: Modifier = Modifier,
    text: String = "LOADING",
) {
    Row(
        modifier = modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(
            color = Amber,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
        )
        Eyebrow(text = text, color = Muted)
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(text = text, color = Amber, size = 10)
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Eyebrow(text = trailing, color = Muted, size = 9)
        }
    }
}

@Composable
fun CollectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (text.isNotBlank()) {
            Text(
                text = text,
                color = Paper,
                fontFamily = PixelFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.weight(1f))
        if (actions != null) {
            actions()
            Spacer(Modifier.width(8.dp))
        }
        if (trailing != null) {
            Text(
                text = trailing,
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun HorizontalHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xFF4B4C48), Color.Transparent),
                ),
            ),
    )
}

@Composable
fun ScrollableColumn(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.verticalScroll(scrollState),
    ) {
        content()
    }
}
