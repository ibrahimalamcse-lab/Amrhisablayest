package com.example.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.model.DarkModeOption
import com.example.model.FontChoice
import com.example.model.ThemeStyle

@Composable
fun AmarHishabTheme(
    themeStyle: ThemeStyle = ThemeStyle.EMERALD,
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    fontChoice: FontChoice = FontChoice.PLUS_JAKARTA,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (darkModeOption) {
        DarkModeOption.SYSTEM -> isSystemInDarkTheme()
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    }
    val colorScheme = remember(themeStyle, isDark) { buildColorScheme(themeStyle, isDark) }
    val typography = remember(fontChoice, fontScale) { buildAppTypography(fontChoice, fontScale) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography
    ) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}

@Composable
fun ThemedBackground(
    themeStyle: ThemeStyle,
    darkModeOption: DarkModeOption,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = when (darkModeOption) {
        DarkModeOption.SYSTEM -> isSystemInDarkTheme()
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    }
    val bgRes = when (themeStyle) {
        ThemeStyle.LEAVES -> R.drawable.img_bg_leaves
        ThemeStyle.SEA -> R.drawable.img_bg_sea
        ThemeStyle.MOUNTAINS -> R.drawable.img_bg_mountains
        ThemeStyle.DUSK -> R.drawable.img_bg_dusk
        else -> null
    }

    val bgColor = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val isColorfulGradient = themeStyle in setOf(
        ThemeStyle.ROYAL_VIOLET,
        ThemeStyle.SUNSET_CORAL,
        ThemeStyle.NEON_AURORA,
        ThemeStyle.BERRY_ROSE,
        ThemeStyle.COBALT_GOLD
    )

    val overlayBrush = remember(bgColor, primary, secondary, tertiary, isDark, isColorfulGradient, bgRes) {
        if (isColorfulGradient) {
            Brush.verticalGradient(
                colors = listOf(
                    primary.copy(alpha = if (isDark) 0.22f else 0.14f),
                    bgColor,
                    secondary.copy(alpha = if (isDark) 0.16f else 0.10f),
                    tertiary.copy(alpha = if (isDark) 0.12f else 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    bgColor.copy(alpha = if (isDark) 0.78f else 0.65f),
                    bgColor.copy(alpha = if (isDark) 0.68f else 0.52f),
                    bgColor.copy(alpha = if (isDark) 0.84f else 0.72f)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (bgRes != null) {
            Image(
                painter = painterResource(id = bgRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isDark) 0.14f else 0.20f)
            )
            Box(modifier = Modifier.fillMaxSize().background(overlayBrush))
        } else if (isColorfulGradient) {
            Box(modifier = Modifier.fillMaxSize().background(overlayBrush))
        }
        content()
    }
}
