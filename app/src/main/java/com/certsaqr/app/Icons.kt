package com.certsaqr.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Art(val top: Long, val base: Long, val glyph: String) {
    Home(0xFF5EEAD4, 0xFF0F766E, "M12 25L24 14l12 11v11H28v-8h-8v8h-8z"),
    People(0xFF93C5FD, 0xFF1D4ED8, "M19 23a6 6 0 1 0 0-12 6 6 0 0 0 0 12zM8 36c0-7 5-11 11-11s11 4 11 11zM32 24a5 5 0 1 0 0-10 5 5 0 0 0 0 10zM32 27c5 0 9 3 9 9h-8c0-4-1-7-3-8z"),
    Cert(0xFF6EE7B7, 0xFF047857, "M24 9l14 5v10c0 9-6 14-14 17-8-3-14-8-14-17V14zM18 24l-3 3 7 7 12-12-3-3-9 9z"),
    Plans(0xFFC4B5FD, 0xFF6D28D9, "M9 13h30v24H9zM9 18v5h30v-5zM13 29v3h10v-3z"),
    Chat(0xFFF9A8D4, 0xFFBE185D, "M9 11h30v21H22l-9 8v-8H9zM15 19v3h18v-3zM15 25v2h12v-2z"),
    Mail(0xFF7DD3FC, 0xFF0369A1, "M8 13h32v23H8zM10 15l14 12 14-12z"),
    Company(0xFFCBD5E1, 0xFF475569, "M24 23a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM11 39c0-8 6-13 13-13s13 5 13 13z"),
    Alert(0xFFFCD34D, 0xFFC2410C, "M24 9l17 29H7zM22 20v9h4v-9zM22 32v4h4v-4z")
}

/** Original 3D-style icon: extruded base, gradient face, gloss and shadow. */
@Composable
fun Icon3d(art: Art, size: Dp = 56.dp, modifier: Modifier = Modifier) {
    val path = remember(art) { PathParser().parsePathString(art.glyph).toPath().apply { fillType = PathFillType.EvenOdd } }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 48f, pivot = Offset.Zero) {
            val tile = Size(44f, 41f)
            val corner = CornerRadius(13f)
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(6f, 43f), Size(36f, 5f))
            drawRoundRect(Color(art.base), Offset(2f, 5f), tile, corner)
            drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(2f, 5f), tile, corner)
            drawRoundRect(Brush.linearGradient(listOf(Color(art.top), Color(art.base)), Offset(2f, 1f), Offset(46f, 42f)), Offset(2f, 1f), tile, corner)
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(6f, 3f), Size(36f, 14f), CornerRadius(9f))
            translate(1.5f, 0.5f) { drawPath(path, Color.Black.copy(alpha = 0.25f)) }
            translate(0f, -1f) { drawPath(path, Color.White) }
        }
    }
}
