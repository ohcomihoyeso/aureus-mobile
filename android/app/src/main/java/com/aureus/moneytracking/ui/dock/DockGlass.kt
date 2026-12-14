package com.aureus.moneytracking.ui.dock

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal class Backdrop(val screen: GraphicsLayer, val filter: GlassFilter) {
    var screenOrigin by mutableStateOf(Offset.Zero)
    var dockOrigin by mutableStateOf(Offset.Zero)
}

@Composable
internal fun rememberBackdrop(enabled: Boolean): Backdrop? {
    if (!enabled || Build.VERSION.SDK_INT < 31 || !LocalView.current.isHardwareAccelerated) return null
    val screen = rememberGraphicsLayer()
    val density = LocalDensity.current.density
    return remember(screen, density) { glassFilter(density)?.let { Backdrop(screen, it) } }
}

/** Only the screen is recorded. Its display list is shared by the window and the dock strip. */
internal fun Modifier.captureScreen(backdrop: Backdrop?): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.screenOrigin = it.positionInRoot() }
        .drawWithContent {
            if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                backdrop.screen.record { this@drawWithContent.drawContent() }
                drawLayer(backdrop.screen)
            } else {
                drawContent()
            }
        }
}

internal fun Modifier.glass(
    backdrop: Backdrop?,
    lens: State<Rect>,
    colors: ColorScheme,
    rows: Int,
    rim: Dp,
): Modifier {
    val positioned = if (backdrop == null) this else onGloballyPositioned { backdrop.dockOrigin = it.positionInRoot() }
    return positioned.drawWithCache {
        val strip = if (backdrop != null) obtainGraphicsLayer() else null
        val edge = rim.toPx()
        val radius = if (rows == 1) size.height / 2 else 30.dp.toPx()
        val corners = CornerRadius(radius)
        val inner = Size(size.width - edge * 2, size.height - edge * 2)
        val dark = colors.surface.luminance() < .5f
        val white = Color.White
        val glaze = Brush.verticalGradient(
            0f to white.copy(alpha = if (dark) .10f else .40f),
            .52f to white.copy(alpha = .01f),
            1f to colors.primaryContainer.copy(alpha = if (dark) .04f else .10f),
        )
        val rimLight = Brush.linearGradient(
            0f to white.copy(alpha = .95f),
            .30f to white.copy(alpha = .15f),
            .60f to colors.onSurface.copy(alpha = .16f),
            .86f to white.copy(alpha = .82f),
            1f to white.copy(alpha = .28f),
        )
        val stroke = Stroke(1.dp.toPx())
        val rimStroke = Stroke(2.dp.toPx())
        val padding = 12.dp.toPx().roundToInt()
        val stripSize = IntSize(size.width.roundToInt() + padding * 2, size.height.roundToInt() + padding * 2)
        onDrawWithContent {
            val box = lens.value
            val pill = Rect(
                Offset(edge + box.left * inner.width, edge + box.top * inner.height),
                Size(box.width * inner.width, box.height * inner.height),
            )
            val pillRadius = CornerRadius(minOf(pill.width, pill.height) / 2f)
            val tint = if (backdrop != null && strip != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                val origin = backdrop.screenOrigin - backdrop.dockOrigin
                // Leave a gutter for blur samples beyond the capsule, not a full-screen bitmap.
                strip.record(stripSize) {
                    translate(origin.x + padding, origin.y + padding) { drawLayer(backdrop.screen) }
                }
                strip.renderEffect = backdrop.filter.effect(size, radius, pill, padding.toFloat())
                translate(-padding.toFloat(), -padding.toFloat()) { drawLayer(strip) }
                colors.surface.copy(alpha = if (dark) .78f else .63f)
            } else colors.surfaceContainerLow
            drawRoundRect(tint, cornerRadius = corners)
            drawRoundRect(glaze, cornerRadius = corners)
            drawRoundRect(rimLight, cornerRadius = corners, style = rimStroke)
            drawRoundRect(
                Color.Black.copy(alpha = if (dark) .24f else .09f),
                pill.topLeft + Offset(0f, 1.5.dp.toPx()), pill.size, pillRadius,
            )
            drawRoundRect(
                colors.primaryContainer.copy(alpha = if (dark) .27f else .69f),
                pill.topLeft, pill.size, pillRadius,
            )
            drawRoundRect(rimLight, pill.topLeft, pill.size, pillRadius, style = stroke)
            drawContent()
        }
    }
}
