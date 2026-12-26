package com.sanad.hadith

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Lapis and gold, after illuminated hadith manuscripts.
private val Light = lightColorScheme(
    primary = Color(0xFF1D3A73), onPrimary = Color.White, primaryContainer = Color(0xFFDCE5F8), onPrimaryContainer = Color(0xFF11264F),
    secondary = Color(0xFF8A6412), onSecondary = Color.White, secondaryContainer = Color(0xFFDCE5F8), onSecondaryContainer = Color(0xFF11264F),
    background = Color(0xFFF4F6FA), onBackground = Color(0xFF151B28), surface = Color(0xFFF4F6FA), onSurface = Color(0xFF151B28),
    surfaceVariant = Color(0xFFE6EAF2), onSurfaceVariant = Color(0xFF4D576B), outline = Color(0xFF7A849A), outlineVariant = Color(0xFFD3D9E5),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerLow = Color.White, surfaceContainerHighest = Color(0xFFE6EAF2),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA9C1F5), onPrimary = Color(0xFF0E2350), primaryContainer = Color(0xFF243B6B), onPrimaryContainer = Color(0xFFDCE5F8),
    secondary = Color(0xFFE3B959), onSecondary = Color(0xFF3A2A00), secondaryContainer = Color(0xFF243B6B), onSecondaryContainer = Color(0xFFDCE5F8),
    background = Color(0xFF0D1422), onBackground = Color(0xFFE6EAF3), surface = Color(0xFF0D1422), onSurface = Color(0xFFE6EAF3),
    surfaceVariant = Color(0xFF222C40), onSurfaceVariant = Color(0xFFAAB4C8), outline = Color(0xFF7F8AA1), outlineVariant = Color(0xFF2C374D),
    surfaceContainer = Color(0xFF162033), surfaceContainerHigh = Color(0xFF1B2640), surfaceContainerLow = Color(0xFF162033), surfaceContainerHighest = Color(0xFF222C40),
)

/** Android's serif fallback for Arabic is Noto Naskh, the reading face; the interface keeps the default. */
val Naskh = FontFamily.Serif

@Composable
fun HadithTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Typography()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}

/** text colour and background of a grade badge */
@Composable
@ReadOnlyComposable
fun GradeClass.colors(): Pair<Color, Color> {
    val d = MaterialTheme.colorScheme.background == Dark.background
    return when (this) {
        GradeClass.SAHIH -> if (d) Color(0xFF8FDDB4) to Color(0xFF123A2A) else Color(0xFF0B5E3B) to Color(0xFFD9F1E4)
        GradeClass.HASAN -> if (d) Color(0xFF8AD6DE) to Color(0xFF10373D) else Color(0xFF0A5560) to Color(0xFFD7EFF2)
        GradeClass.DAIF -> if (d) Color(0xFFF2BE7A) to Color(0xFF402A0C) else Color(0xFF7D4300) to Color(0xFFFCE7CC)
        GradeClass.MAWDU -> if (d) Color(0xFFFFB0A6) to Color(0xFF4A1712) else Color(0xFF94200F) to Color(0xFFFCDDD8)
        else -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }
}

object Icons {
    private fun icon(d: String, mirror: Boolean = false) = ImageVector.Builder("i", 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
        .addPath(addPathNodes(d), fill = SolidColor(Color.Black)).build()

    val Book = icon("M12,6.2C10.2,4.9 7.7,4.3 4,4.3c-0.6,0 -1,0.4 -1,1v12.6c0,0.6 0.4,1 1,1c3.4,0 5.7,0.6 7.4,1.8c0.4,0.2 0.8,0.2 1.2,0c1.7,-1.2 4,-1.8 7.4,-1.8c0.6,0 1,-0.4 1,-1V5.3c0,-0.6 -0.4,-1 -1,-1C16.3,4.3 13.8,4.9 12,6.2zM11,18.3c-1.5,-0.8 -3.5,-1.3 -6,-1.4V6.3c2.9,0.1 4.8,0.7 6,1.7V18.3zM19,16.9c-2.5,0.1 -4.5,0.6 -6,1.4V8c1.2,-1 3.1,-1.6 6,-1.7V16.9z")
    val Shuffle = icon("M10.59,9.17L5.41,4L4,5.41l5.17,5.17L10.59,9.17zM14.5,4l2.04,2.04L4,18.59L5.41,20L17.96,7.46L20,9.5V4H14.5zM14.83,13.41l-1.41,1.41l3.13,3.13L14.5,20H20v-5.5l-2.04,2.04L14.83,13.41z")
    val Search = icon("M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3S3,5.91 3,9.5S5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19L15.5,14zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5S14,7.01 14,9.5S11.99,14 9.5,14z")
    val Star = icon("M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2L9.19,8.63L2,9.24l5.46,4.73L5.82,21z")
    val StarOutline = icon("M22,9.24l-7.19,-0.62L12,2L9.19,8.63L2,9.24l5.46,4.73L5.82,21L12,17.27L18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27l1,-4.28l-3.32,-2.88l4.38,-0.38L12,6.1l1.71,4.04l4.38,0.38l-3.32,2.88l1,4.28L12,15.4z")
    val Back = icon("M20,11H7.83l5.59,-5.59L12,4l-8,8l8,8l1.41,-1.41L7.83,13H20v-2z", mirror = true)
    val Share = icon("M18,16.08c-0.76,0 -1.44,0.3 -1.96,0.77L8.91,12.7c0.05,-0.23 0.09,-0.46 0.09,-0.7s-0.04,-0.47 -0.09,-0.7l7.05,-4.11c0.54,0.5 1.25,0.81 2.04,0.81c1.66,0 3,-1.34 3,-3s-1.34,-3 -3,-3s-3,1.34 -3,3c0,0.24 0.04,0.47 0.09,0.7L8.04,9.81C7.5,9.31 6.79,9 6,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3c0.79,0 1.5,-0.31 2.04,-0.81l7.12,4.16c-0.05,0.21 -0.08,0.43 -0.08,0.65c0,1.61 1.31,2.92 2.92,2.92s2.92,-1.31 2.92,-2.92S19.61,16.08 18,16.08z")
    val Copy = icon("M16,1H4C2.9,1 2,1.9 2,3v14h2V3h12V1zM19,5H8C6.9,5 6,5.9 6,7v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7C21,5.9 20.1,5 19,5zM19,21H8V7h11V21z")
    val Info = icon("M11,7h2v2h-2zM11,11h2v6h-2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10s10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8s8,3.59 8,8S16.41,20 12,20z")
    val Close = icon("M19,6.41L17.59,5L12,10.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L12,13.41L17.59,19L19,17.59L13.41,12z")
}
