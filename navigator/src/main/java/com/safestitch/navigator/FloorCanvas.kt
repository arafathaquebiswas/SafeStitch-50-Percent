package com.safestitch.navigator

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment as UiAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

internal val forest = Color(0xff155b50)
internal val navy = Color(0xff194b9a)
private val safetyRed = Color(0xff993e29)

private data class Frame(val left: Float, val top: Float, val scale: Float) {
    fun screen(p: PlanPoint) = Offset(left + p.x.toFloat() * scale, top + p.y.toFloat() * scale)
    fun plan(p: Offset) = PlanPoint(((p.x - left) / scale).toDouble(), ((p.y - top) / scale).toDouble())
}

/** The floor drawing with its markers. Pinch to zoom, drag to pan, tap a marker to select it. */
@Composable
fun FloorCanvas(floor: FloorPlan, bitmap: Bitmap, selected: Int?, onTap: (Place?) -> Unit) {
    var zoom by remember(floor.id) { mutableFloatStateOf(1f) }
    var pan by remember(floor.id) { mutableStateOf(Offset.Zero) }
    val tapped = rememberUpdatedState(onTap)
    val currentFloor = rememberUpdatedState(floor)
    val imagePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val letterPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true; textAlign = Paint.Align.CENTER } }
    fun fit(w: Float, h: Float) = min(w / floor.width, h / floor.height)
    fun frame(w: Float, h: Float): Frame {
        val s = fit(w, h) * zoom
        return Frame((w - floor.width * s) / 2 + pan.x, (h - floor.height * s) / 2 + pan.y, s)
    }
    Box(Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xffe5ece6))) {
        Canvas(Modifier.fillMaxSize().testTag("floor-map")
            .semantics { contentDescription = "Floor map of " + floor.name }
            .pointerInput(floor.id) {
                detectTransformGestures { center, shift, factor, _ ->
                    val newZoom = (zoom * factor).coerceIn(1f, 8f)
                    val origin = center - Offset(size.width / 2f, size.height / 2f)
                    val raw = origin - (origin - pan) * (newZoom / zoom) + shift
                    val s = fit(size.width.toFloat(), size.height.toFloat()) * newZoom
                    val maxX = max(0f, (floor.width * s - size.width) / 2)
                    val maxY = max(0f, (floor.height * s - size.height) / 2)
                    pan = Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY))
                    zoom = newZoom
                }
            }.pointerInput(floor.id) {
                detectTapGestures { touch ->
                    val f = frame(size.width.toFloat(), size.height.toFloat())
                    val point = f.plan(touch)
                    if (currentFloor.value.contains(point)) tapped.value(currentFloor.value.markerAt(point, 17.dp.toPx() / f.scale.toDouble()))
                }
            }) {
            val f = frame(size.width, size.height)
            val bounds = RectF(f.left, f.top, f.left + floor.width * f.scale, f.top + floor.height * f.scale)
            drawContext.canvas.nativeCanvas.drawBitmap(bitmap, null, bounds, imagePaint)
            for (pin in floor.places) {
                val at = f.screen(pin.point)
                val safety = pin.kind != PlaceKind.Landmark
                val r = (if (safety) 9 else 5).dp.toPx()
                if (pin.id == selected) drawCircle(navy, r + 4.dp.toPx(), at, style = Stroke(2.dp.toPx()))
                drawCircle(Color.White, r + 2.dp.toPx(), at)
                drawCircle(if (safety) safetyRed else forest, r, at)
                if (safety) {
                    letterPaint.color = android.graphics.Color.WHITE
                    letterPaint.textSize = 11.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawText(pin.kind.symbol, at.x, at.y + letterPaint.textSize * 0.35f, letterPaint)
                }
            }
        }
        if (zoom > 1.01f) FilledTonalButton(
            onClick = { zoom = 1f; pan = Offset.Zero },
            modifier = Modifier.align(UiAlignment.TopEnd).padding(4.dp),
        ) { Text("Fit") }
    }
}
