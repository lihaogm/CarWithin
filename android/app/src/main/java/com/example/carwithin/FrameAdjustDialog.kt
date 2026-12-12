package com.example.carwithin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 春风 450CL-C 圆屏画面调节：四边边距、缩放、位移。拖动即保存并实时作用于投屏画面。 */
@Composable
internal fun FrameAdjustDialog(state: ProjectionState, service: ProjectionService, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("圆屏画面调节 · ${state.model.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // 实时预览：真实投屏画面（无实时帧时用彩条标定图）按当前调节值绘制 + 圆屏观察窗参考圆。
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier.fillMaxWidth().aspectRatio(544f / 512f),
                    factory = { MarginCanvasView(it, service) },
                )
                AdjustSlider("左边距", state.marginLeft, 0f..240f) { service.setFrameMargins(it, state.marginTop, state.marginRight, state.marginBottom) }
                AdjustSlider("上边距", state.marginTop, 0f..240f) { service.setFrameMargins(state.marginLeft, it, state.marginRight, state.marginBottom) }
                AdjustSlider("右边距", state.marginRight, 0f..240f) { service.setFrameMargins(state.marginLeft, state.marginTop, it, state.marginBottom) }
                AdjustSlider("下边距", state.marginBottom, 0f..240f) { service.setFrameMargins(state.marginLeft, state.marginTop, state.marginRight, it) }
                TextButton(onClick = { service.setFrameMargins(0, 0, 0, 0) }) { Text("重置边距为 0") }
                AdjustSlider("缩放 ${state.zoom}%", state.zoom, 50f..200f) { service.setFrameZoom(it) }
                TextButton(onClick = { service.setFrameZoom(100) }) { Text("重置为 100%") }
                AdjustSlider("左右 ${state.offsetX}", state.offsetX, -100f..100f) { service.setFrameOffset(it, state.offsetY) }
                AdjustSlider("上下 ${state.offsetY}", state.offsetY, -100f..100f) { service.setFrameOffset(state.offsetX, it) }
                TextButton(onClick = { service.setFrameOffset(0, 0) }) { Text("重置位移为 0") }
                Text("100% = 恰好填满边距安全区；缩放调大放大画面（超出被裁掉），调小留黑。位移正值 = 画面往右／往下。调节实时生效于投屏画面。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("完成") } },
    )
}

@Composable
private fun AdjustSlider(label: String, value: Int, range: ClosedFloatingPointRange<Float>, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(top = 10.dp), style = MaterialTheme.typography.bodySmall)
        Slider(value = value.toFloat(), onValueChange = { set(it.toInt()) },
            valueRange = range, modifier = Modifier.weight(2f).height(36.dp))
    }
}

/** 圆屏调节实时预览：真实画面（无实时帧时用标定图）按当前边距/缩放/位移绘制，叠加圆屏观察窗参考圆。 */
private class MarginCanvasView(context: android.content.Context, private val service: ProjectionService) : android.view.View(context) {
    private val circleStroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9FB0C0.toInt(); style = android.graphics.Paint.Style.STROKE; strokeWidth = 4f
    }
    private var invalidateScheduled = false

    private val tick = object : Runnable {
        override fun run() {
            invalidateScheduled = false
            invalidate()
        }
    }

    init { setWillNotDraw(false) }

    private fun schedule() {
        if (invalidateScheduled) return
        invalidateScheduled = true
        postOnAnimation(tick)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        schedule()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val w = width; val h = height
        if (w <= 0 || h <= 0) return
        service.renderPreviewFrame(canvas, w, h)
        val r = minOf(w, h) / 2f
        canvas.drawCircle(w / 2f, h / 2f, r, circleStroke)
        // 只要挂着就持续刷新，跟随实时解码画面。
        schedule()
    }
}
