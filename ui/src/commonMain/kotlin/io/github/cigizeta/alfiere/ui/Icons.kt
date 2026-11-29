package io.github.cigizeta.alfiere.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The navigation bar's icons, drawn for alfiere with no icon library: each filled when its
 * screen is selected and outlined otherwise, as Material does. Black here; the bar tints them.
 */
object AlfiereIcons {
    /** Radar: the logo's bishop head (ball, and mitre with its open slit), as a silhouette. */
    val RadarFilled: ImageVector = bishop(filled = true)
    val RadarOutlined: ImageVector = bishop(filled = false)

    /** Settings: an eight-toothed gear with a round hole. */
    val SettingsFilled: ImageVector = gear(filled = true)
    val SettingsOutlined: ImageVector = gear(filled = false)
}

private const val OUTLINE = 1.6f

/**
 * The logo's drawing (logo/logo-*-small.svg, on its 45-unit box), shifted by (-10, -3) into a
 * 25-unit viewport, so the head fills its height with room for the outline. Update it when the
 * logo changes.
 */
private fun bishop(filled: Boolean): ImageVector {
    val ball = PathBuilder().apply { circle(12.5f, 4f, 3f) }.nodes
    val mitre = PathBuilder().apply {
        moveTo(12.5f, 7f)
        curveTo(14.375f, 8f, 15.906f, 9.25f, 17.086f, 10.64f)
        lineTo(12.5f, 17f)
        lineTo(19.563f, 15.125f)
        curveTo(20.5f, 18.25f, 20f, 21.5f, 18f, 24f)
        lineTo(7f, 24f)
        curveTo(3f, 19f, 5f, 11f, 12.5f, 7f)
        close()
    }.nodes
    return ImageVector.Builder(
        name = if (filled) "RadarFilled" else "RadarOutlined",
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 25f, viewportHeight = 25f,
    ).apply {
        for (part in listOf(ball, mitre)) {
            if (filled) addPath(part, fill = SolidColor(Color.Black))
            else addPath(part, stroke = SolidColor(Color.Black), strokeLineWidth = OUTLINE, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()
}

/**
 * A gear on a 24-unit viewport: eight trapezoid teeth around the centre and a round hole, the
 * outline slightly smaller than the filled form so its stroke stays inside the viewport.
 */
private fun gear(filled: Boolean): ImageVector {
    val outer = if (filled) 10.5f else 9.6f
    val root = if (filled) 7.8f else 7.2f
    val hole = if (filled) 3.2f else 2.9f
    val teeth = 8
    val pitch = 2 * PI / teeth
    val nodes = PathBuilder().apply {
        fun at(radius: Float, angle: Double) = (12 + radius * cos(angle)).toFloat() to (12 + radius * sin(angle)).toFloat()
        for (i in 0 until teeth) {
            val centre = i * pitch - PI / 2
            // Each tooth: up the left flank, across the top, down the right flank, then along the root.
            val points = listOf(
                at(root, centre - pitch * 0.28),
                at(outer, centre - pitch * 0.17),
                at(outer, centre + pitch * 0.17),
                at(root, centre + pitch * 0.28),
            )
            points.forEachIndexed { k, (x, y) -> if (i == 0 && k == 0) moveTo(x, y) else lineTo(x, y) }
        }
        close()
        circle(12f, 12f, hole)
    }.nodes
    return ImageVector.Builder(
        name = if (filled) "SettingsFilled" else "SettingsOutlined",
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).apply {
        if (filled) addPath(nodes, fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
        else addPath(nodes, stroke = SolidColor(Color.Black), strokeLineWidth = OUTLINE, strokeLineJoin = StrokeJoin.Round)
    }.build()
}

/** A full circle as two half arcs, closed. */
private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
    arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
    close()
}
