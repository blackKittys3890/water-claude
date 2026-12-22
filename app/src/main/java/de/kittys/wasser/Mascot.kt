// Version 0.2.0
package de.kittys.wasser

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/**
 * Tropfi, die grüne Eule mit Wassertropfen auf dem Kopf.
 * cheer = true zeigt Funkeln, wenn das Tagesziel erreicht ist.
 * Die Zeichnung ist auf einem 108er-Raster gebaut, wie das Launcher-Icon.
 */
/** Weihnachtszeit: 1. Dezember bis 6. Januar. */
fun isChristmasSeason(date: LocalDate): Boolean =
    date.monthValue == 12 || (date.monthValue == 1 && date.dayOfMonth <= 6)

@Composable
fun Mascot(cheer: Boolean, hat: Boolean = false, modifier: Modifier = Modifier) {
    val body = Color(0xFF2E9E6B)
    val belly = Color(0xFFBFEBD5)
    val beak = Color(0xFFFFA726)
    val drop = Color(0xFF42A5F5)
    val pupil = Color(0xFF1B1B1B)
    val sparkle = Color(0xFFFFD54F)

    Canvas(modifier = modifier.size(130.dp)) {
        val s = size.minDimension / 108f
        fun p(v: Float) = v * s

        // Wassertropfen auf dem Kopf
        val dropPath = Path().apply {
            moveTo(p(54f), p(8f))
            cubicTo(p(54f), p(8f), p(42f), p(22f), p(42f), p(30f))
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(p(42f), p(18f), p(66f), p(42f)),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            cubicTo(p(66f), p(22f), p(54f), p(8f), p(54f), p(8f))
            close()
        }
        drawPath(dropPath, drop)

        // Körper
        drawCircle(body, radius = p(30f), center = Offset(p(54f), p(62f)))
        // Bauch
        drawOval(belly, topLeft = Offset(p(40f), p(70f)), size = Size(p(28f), p(24f)))

        // Augen
        drawCircle(Color.White, radius = p(11f), center = Offset(p(45f), p(52f)))
        drawCircle(Color.White, radius = p(11f), center = Offset(p(65f), p(52f)))
        drawCircle(pupil, radius = p(5f), center = Offset(p(46f), p(54f)))
        drawCircle(pupil, radius = p(5f), center = Offset(p(66f), p(54f)))

        // Schnabel
        val beakPath = Path().apply {
            moveTo(p(54f), p(62f))
            lineTo(p(48f), p(70f))
            lineTo(p(60f), p(70f))
            close()
        }
        drawPath(beakPath, beak)

        if (hat) {
            // Weihnachtsmütze: rot mit weißem Rand und Bommel
            val hatPath = Path().apply {
                moveTo(p(36f), p(38f))
                lineTo(p(72f), p(38f))
                lineTo(p(62f), p(10f))
                close()
            }
            drawPath(hatPath, Color(0xFFC62828))
            drawRect(
                color = Color.White,
                topLeft = Offset(p(32f), p(34f)),
                size = Size(p(44f), p(7f))
            )
            drawCircle(Color.White, radius = p(5f), center = Offset(p(62f), p(10f)))
        }

        if (cheer) {
            drawCircle(sparkle, radius = p(3f), center = Offset(p(14f), p(34f)))
            drawCircle(sparkle, radius = p(3f), center = Offset(p(94f), p(34f)))
            drawCircle(sparkle, radius = p(2.5f), center = Offset(p(20f), p(92f)))
            drawCircle(sparkle, radius = p(2.5f), center = Offset(p(90f), p(92f)))
        }
    }
}
// Version 0.2.0
