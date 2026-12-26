package com.neonnoir.presentation.onboarding

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.neonnoir.R

internal object Noir {
    val Surface = Color(0xFF0A1013)
    val ContainerLow = Color(0xFF0F171B)
    val Container = Color(0xFF141E23)
    val ContainerHigh = Color(0xFF1B272D)
    val ContainerHighest = Color(0xFF243239)
    val Primary = Color(0xFFFF6B3D)
    val PrimarySoft = Color(0x24FF6B3D)
    val OnPrimary = Color(0xFF1C0A03)
    val OnSurface = Color(0xFFF2F4F1)
    val OnSurfaceVariant = Color(0xFF9DADB2)
    val Glass = Color(0x0FFFFFFF)
    val GlassStrong = Color(0x1FFFFFFF)
    val Stroke = Color(0x14FFFFFF)
    val Success = Color(0xFF86D6A4)

    // Reading face
    val Sans = FontFamily(
        Font(R.font.sofia_regular, FontWeight.Normal),
        Font(R.font.sofia_medium, FontWeight.Medium),
        Font(R.font.sofia_semibold, FontWeight.SemiBold),
        Font(R.font.sofia_bold, FontWeight.Bold)
    )

    // Title face, set like the credit block on a poster
    val Display = FontFamily(
        Font(R.font.sofia_cond_bold, FontWeight.Bold),
        Font(R.font.sofia_cond_extrabold, FontWeight.ExtraBold)
    )
}

// Wraps onboarding content in the app's dark palette
@Composable
internal fun NoirTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Noir.Primary,
            onPrimary = Noir.OnPrimary,
            background = Noir.Surface,
            surface = Noir.Surface,
            onBackground = Noir.OnSurface,
            onSurface = Noir.OnSurface
        ),
        // Sofia Sans is already spaced for reading, so Material's extra tracking is removed
        typography = Typography(bodyLarge = TextStyle(letterSpacing = 0.sp)),
        content = content
    )
}
