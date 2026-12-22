package com.local.videolib.player

import android.app.PendingIntent
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.media3.common.Player
import java.lang.ref.WeakReference

/**
 * 小窗（画中画）里的三个系统按钮。
 * 图标直接取自播放页使用的 ImageVector，保证两边视觉完全一致。
 */
internal object PipActions {
    const val ACTION_REWIND = "com.local.videolib.pip.REWIND"
    const val ACTION_TOGGLE = "com.local.videolib.pip.TOGGLE"
    const val ACTION_FORWARD = "com.local.videolib.pip.FORWARD"

    private var active = WeakReference<Player>(null)

    fun bind(player: Player) {
        active = WeakReference(player)
    }

    fun unbind(player: Player?) {
        if (active.get() === player) active.clear()
    }

    fun dispatch(action: String?) {
        val player = active.get() ?: return
        when (action) {
            ACTION_REWIND -> player.seekBack()
            ACTION_TOGGLE -> if (player.isPlaying) player.pause() else player.resumeVideo()
            ACTION_FORWARD -> player.seekForward()
        }
    }
}

class PipActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PipActions.dispatch(intent.action)
    }
}

internal fun pipRemoteActions(context: Context, playing: Boolean): List<RemoteAction> {
    fun action(code: Int, action: String, vector: ImageVector, label: String): RemoteAction {
        val intent = Intent(context, PipActionReceiver::class.java).setAction(action)
        val pending = PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val bitmap = vector.toTintedBitmap(sizePx = 96, color = Color.WHITE)
        return RemoteAction(Icon.createWithBitmap(bitmap), label, label, pending)
    }

    return listOf(
        action(1, PipActions.ACTION_REWIND, Icons.Default.Replay10, "快退 10 秒"),
        action(
            2,
            PipActions.ACTION_TOGGLE,
            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            if (playing) "暂停" else "播放",
        ),
        action(3, PipActions.ACTION_FORWARD, Icons.Default.Forward10, "快进 10 秒"),
    )
}

/** 把 Compose 的 ImageVector 渲染成单色位图，供系统小窗按钮使用 */
private fun ImageVector.toTintedBitmap(sizePx: Int, color: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    // Compose 内置 Material 图标 viewport 固定为 24
    val scale = sizePx.toFloat() / 24f
    canvas.scale(scale, scale)
    drawGroup(canvas, paint, root)
    return bitmap
}

private fun drawGroup(canvas: Canvas, paint: Paint, group: VectorGroup) {
    group.forEach { node ->
        when (node) {
            is VectorGroup -> drawGroup(canvas, paint, node)
            is VectorPath -> canvas.drawPath(node.toAndroidPath(), paint)
            else -> Unit
        }
    }
}

private fun VectorPath.toAndroidPath(): Path {
    val path = Path()
    var lastX = 0f
    var lastY = 0f
    path.fillType = if (pathFillType == PathFillType.EvenOdd) {
        Path.FillType.EVEN_ODD
    } else {
        Path.FillType.WINDING
    }

    pathData.forEach { n ->
        when (n) {
            is PathNode.MoveTo -> { path.moveTo(n.x, n.y); lastX = n.x; lastY = n.y }
            is PathNode.LineTo -> { path.lineTo(n.x, n.y); lastX = n.x; lastY = n.y }
            is PathNode.HorizontalTo -> { path.lineTo(n.x, lastY); lastX = n.x }
            is PathNode.VerticalTo -> { path.lineTo(lastX, n.y); lastY = n.y }
            is PathNode.CurveTo -> {
                path.cubicTo(n.x1, n.y1, n.x2, n.y2, n.x3, n.y3)
                lastX = n.x3; lastY = n.y3
            }
            is PathNode.ReflectiveCurveTo -> {
                path.cubicTo(lastX, lastY, n.x1, n.y1, n.x2, n.y2)
                lastX = n.x2; lastY = n.y2
            }
            is PathNode.QuadTo -> { path.quadTo(n.x1, n.y1, n.x2, n.y2); lastX = n.x2; lastY = n.y2 }
            is PathNode.ReflectiveQuadTo -> { path.quadTo(lastX, lastY, n.x, n.y); lastX = n.x; lastY = n.y }
            is PathNode.ArcTo -> Unit
            is PathNode.RelativeMoveTo -> { path.rMoveTo(n.dx, n.dy); lastX += n.dx; lastY += n.dy }
            is PathNode.RelativeLineTo -> { path.rLineTo(n.dx, n.dy); lastX += n.dx; lastY += n.dy }
            is PathNode.RelativeHorizontalTo -> { path.rLineTo(n.dx, 0f); lastX += n.dx }
            is PathNode.RelativeVerticalTo -> { path.rLineTo(0f, n.dy); lastY += n.dy }
            is PathNode.RelativeCurveTo -> {
                path.rCubicTo(n.dx1, n.dy1, n.dx2, n.dy2, n.dx3, n.dy3)
                lastX += n.dx3; lastY += n.dy3
            }
            is PathNode.RelativeReflectiveCurveTo -> {
                path.rCubicTo(0f, 0f, n.dx1, n.dy1, n.dx2, n.dy2)
                lastX += n.dx2; lastY += n.dy2
            }
            is PathNode.RelativeQuadTo -> {
                path.rQuadTo(n.dx1, n.dy1, n.dx2, n.dy2)
                lastX += n.dx2; lastY += n.dy2
            }
            is PathNode.RelativeReflectiveQuadTo -> {
                path.rQuadTo(0f, 0f, n.dx, n.dy)
                lastX += n.dx; lastY += n.dy
            }
            is PathNode.Close -> path.close()
            else -> Unit
        }
    }
    return path
}
