package com.neonnoir.presentation.onboarding

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.neonnoir.R

internal object Noir {
    val Surface = Color(0xFF0A0A0A)
    val ContainerLow = Color(0xFF121214)
    val Container = Color(0xFF18181A)
    val ContainerHigh = Color(0xFF1F1F22)
    val ContainerHighest = Color(0xFF26262A)
    val Primary = Color(0xFFD6263A)
    val PrimarySoft = Color(0x33D6263A)
    val PrimaryText = Color(0xFFFF8B9B)
    val OnSurface = Color(0xFFFAFAFA)
    val OnSurfaceVariant = Color(0xFF9A9A9F)
    val Stroke = Color(0x14FAFAFA)
    val Success = Color(0xFF8FD9A0)

    val Manrope = FontFamily(
        Font(R.font.manrope_regular, FontWeight.Normal),
        Font(R.font.manrope_medium, FontWeight.Medium),
        Font(R.font.manrope_semibold, FontWeight.SemiBold),
        Font(R.font.manrope_bold, FontWeight.Bold),
        Font(R.font.manrope_extrabold, FontWeight.ExtraBold)
    )
}

// Wraps onboarding content in the app's dark palette
@Composable
internal fun NoirTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Noir.Primary,
            onPrimary = Color.White,
            background = Noir.Surface,
            surface = Noir.Surface,
            onBackground = Noir.OnSurface,
            onSurface = Noir.OnSurface
        ),
        content = content
    )
}
