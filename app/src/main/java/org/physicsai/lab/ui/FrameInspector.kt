package org.physicsai.lab.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.physicsai.core.Track

@Composable
fun FrameInspector(track: Track, index: Int, seek: (Int) -> Unit) {
    var show by remember(track) { mutableStateOf(false) }
    val frames = track.frames
    TextButton({ show = !show }) {
        Text(if (show) "Hide camera frames" else "View camera frames (${frames.size})")
    }
    if (!show) return
    val frameIndex = frames.indexOfLast { it.sampleIndex <= index }
    // Navigate relative to the displayed image, even when the cursor is between captures.
    val before = frames.getOrNull(frameIndex - 1)
    val after = frames.firstOrNull { it.sampleIndex > index }
    val frame = frames.getOrNull(frameIndex)
    if (frame != null) {
        val sample = track.samples[frame.sampleIndex]
        val seconds = (sample.ns - track.samples.first().ns) * 1e-9
        Hint("Latest frame at or before cursor · sample ${frame.sampleIndex+1} · ${seconds.f(3)} s")
        key(frame) {
            val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, frame) {
                value = withContext(Dispatchers.Default) {
                    val bytes = frame.bytes()
                    val colors = IntArray(bytes.size) { i ->
                        val y = bytes[i].toInt() and 255
                        android.graphics.Color.rgb(y, y, y)
                    }
                    Bitmap.createBitmap(colors, frame.width, frame.height, Bitmap.Config.ARGB_8888).asImageBitmap()
                }
            }
            Canvas(Modifier.fillMaxWidth().aspectRatio(frame.width.toFloat() / frame.height)
                .semantics { contentDescription = "Grayscale camera frame at ${seconds.f(3)} seconds. Ring marks the position tracked in this image." }) {
                val image = bitmap ?: return@Canvas
                drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                val pt = Offset((sample.position.x / track.widthPx * size.width).toFloat(),
                    (sample.position.y / track.heightPx * size.height).toFloat())
                drawCircle(Color.Black, 9.dp.toPx(), pt, style = Stroke(4.dp.toPx()))
                drawCircle(Mint, 9.dp.toPx(), pt, style = Stroke(2.dp.toPx()))
            }
        }
    } else Hint("No image yet at this time.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ before?.let { seek(it.sampleIndex) } }, enabled = before != null) { Text("Earlier frame") }
        TextButton({ after?.let { seek(it.sampleIndex) } }, enabled = after != null) { Text("Later frame") }
    }
    Hint("The ring uses the image’s own tracked point. Images stay local when exporting JSON or CSV.")
}
