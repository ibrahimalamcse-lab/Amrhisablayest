package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.model.ThemeStyle

val IncomeGreen = Color(0xFF147D4B)
val IncomeGreenDark = Color(0xFF5CE096)
val ExpenseRed = Color(0xFFC23030)
val ExpenseRedDark = Color(0xFFFF8585)
val GoldAccent = Color(0xFFB77B14)
val GoldAccentDark = Color(0xFFFFD166)

@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun incomeAccentColor(): Color = if (isDarkSurface()) IncomeGreenDark else IncomeGreen

@Composable
fun expenseAccentColor(): Color = if (isDarkSurface()) ExpenseRedDark else ExpenseRed

@Composable
fun warningAccentColor(): Color = if (isDarkSurface()) GoldAccentDark else GoldAccent

fun themeSwatchColors(style: ThemeStyle): List<Color> = when (style) {
    ThemeStyle.EMERALD -> listOf(Color(0xFF145C46), Color(0xFF5ED4A5))
    ThemeStyle.LEAVES -> listOf(Color(0xFF2B6146), Color(0xFF72C697))
    ThemeStyle.SEA -> listOf(Color(0xFF0E626B), Color(0xFF5DC4CA))
    ThemeStyle.MOUNTAINS -> listOf(Color(0xFF2E5B53), Color(0xFF84B8A8))
    ThemeStyle.DUSK -> listOf(Color(0xFF8C4A32), Color(0xFFE89F71))
    ThemeStyle.TERRACOTTA -> listOf(Color(0xFFA64B32), Color(0xFFE58C71))
    ThemeStyle.SLATE -> listOf(Color(0xFF2B4360), Color(0xFF8CB4EA))
    ThemeStyle.ROYAL_VIOLET -> listOf(Color(0xFF6A2EE8), Color(0xFFEC4899))
    ThemeStyle.SUNSET_CORAL -> listOf(Color(0xFFE84A27), Color(0xFFF59E0B))
    ThemeStyle.NEON_AURORA -> listOf(Color(0xFF00897B), Color(0xFF06B6D4))
    ThemeStyle.BERRY_ROSE -> listOf(Color(0xFFBE185D), Color(0xFF8B5CF6))
    ThemeStyle.COBALT_GOLD -> listOf(Color(0xFF1D4ED8), Color(0xFFF59E0B))
}

fun buildColorScheme(style: ThemeStyle, darkTheme: Boolean): ColorScheme {
    return when (style) {
        ThemeStyle.EMERALD -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF66E2B0),
                onPrimary = Color(0xFF04261B),
                primaryContainer = Color(0xFF163D30),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFF9AD0BD),
                onSecondary = Color(0xFF0D261E),
                secondaryContainer = Color(0xFF20342D),
                onSecondaryContainer = Color.White,
                tertiary = GoldAccentDark,
                onTertiary = Color(0xFF2D1E00),
                background = Color(0xFF0F1412),
                onBackground = Color.White,
                surface = Color(0xFF161D1A),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF242E2A),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5E6D67),
                outlineVariant = Color(0xFF333D39)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF145C46),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDCF2E8),
                onPrimaryContainer = Color(0xFF0A2A1F),
                secondary = Color(0xFF2C6E58),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE6EFEA),
                onSecondaryContainer = Color(0xFF102820),
                tertiary = GoldAccent,
                onTertiary = Color.White,
                background = Color(0xFFF6F7F5),
                onBackground = Color(0xFF101513),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF101513),
                surfaceVariant = Color(0xFFECEFE9),
                onSurfaceVariant = Color(0xFF47524D),
                outline = Color(0xFFAEB8B2),
                outlineVariant = Color(0xFFDDE2DC)
            )
        }

        ThemeStyle.LEAVES -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF7BE0A8),
                onPrimary = Color(0xFF052814),
                primaryContainer = Color(0xFF183D27),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFA7D6BA),
                onSecondary = Color(0xFF0C2617),
                secondaryContainer = Color(0xFF213328),
                onSecondaryContainer = Color.White,
                tertiary = GoldAccentDark,
                onTertiary = Color(0xFF2D1E00),
                background = Color(0xFF0F1511),
                onBackground = Color.White,
                surface = Color(0xFF171E19),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF242E26),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5E6D62),
                outlineVariant = Color(0xFF343F36)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2B6146),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE1F0E6),
                onPrimaryContainer = Color(0xFF0C2619),
                secondary = Color(0xFF437A5E),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE9F2EC),
                onSecondaryContainer = Color(0xFF163324),
                tertiary = Color(0xFF8C694D),
                background = Color(0xFFF5F7F4),
                onBackground = Color(0xFF121713),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF121713),
                surfaceVariant = Color(0xFFEAEFEA),
                onSurfaceVariant = Color(0xFF49564B),
                outline = Color(0xFFB0BCB2),
                outlineVariant = Color(0xFFDCE3DC)
            )
        }

        ThemeStyle.SEA -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF67D7DF),
                onPrimary = Color(0xFF042629),
                primaryContainer = Color(0xFF143A3F),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFF97CED4),
                onSecondary = Color(0xFF0B2427),
                secondaryContainer = Color(0xFF1D3034),
                onSecondaryContainer = Color.White,
                tertiary = GoldAccentDark,
                onTertiary = Color(0xFF2D1E00),
                background = Color(0xFF0E1417),
                onBackground = Color.White,
                surface = Color(0xFF151D21),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF222D32),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5A6C75),
                outlineVariant = Color(0xFF323E44)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF0E626B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDDF0F2),
                onPrimaryContainer = Color(0xFF062529),
                secondary = Color(0xFF297882),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE7F2F4),
                onSecondaryContainer = Color(0xFF0B2F34),
                tertiary = Color(0xFFB87054),
                background = Color(0xFFF4F7F8),
                onBackground = Color(0xFF101618),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF101618),
                surfaceVariant = Color(0xFFE7EEF0),
                onSurfaceVariant = Color(0xFF48575B),
                outline = Color(0xFFAEBDC2),
                outlineVariant = Color(0xFFD9E2E5)
            )
        }

        ThemeStyle.MOUNTAINS -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF8FD1BD),
                onPrimary = Color(0xFF09231C),
                primaryContainer = Color(0xFF1C3833),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFADC4D9),
                onSecondary = Color(0xFF10202C),
                secondaryContainer = Color(0xFF232F36),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFE5C483),
                onTertiary = Color(0xFF291D00),
                background = Color(0xFF101416),
                onBackground = Color.White,
                surface = Color(0xFF171D1F),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF242D30),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5E6D74),
                outlineVariant = Color(0xFF343E42)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2E5B53),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDFEBE8),
                onPrimaryContainer = Color(0xFF0E2622),
                secondary = Color(0xFF4C6B7A),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE7EEF2),
                onSecondaryContainer = Color(0xFF152933),
                tertiary = Color(0xFF9E7B42),
                background = Color(0xFFF4F6F6),
                onBackground = Color(0xFF121819),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF121819),
                surfaceVariant = Color(0xFFE8ECEE),
                onSurfaceVariant = Color(0xFF4B575B),
                outline = Color(0xFFB1BCC0),
                outlineVariant = Color(0xFFD9E0E3)
            )
        }

        ThemeStyle.DUSK -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFF5AB7D),
                onPrimary = Color(0xFF331605),
                primaryContainer = Color(0xFF42281E),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFB0BCEB),
                onSecondary = Color(0xFF151C38),
                secondaryContainer = Color(0xFF282B3E),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFF0C97E),
                onTertiary = Color(0xFF2B1D00),
                background = Color(0xFF131217),
                onBackground = Color.White,
                surface = Color(0xFF1B1922),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF292634),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF675F75),
                outlineVariant = Color(0xFF3C3747)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF8C4A32),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF8E5DC),
                onPrimaryContainer = Color(0xFF331409),
                secondary = Color(0xFF4B5682),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE9ECF5),
                onSecondaryContainer = Color(0xFF171E38),
                tertiary = Color(0xFFB57B32),
                background = Color(0xFFF9F6F4),
                onBackground = Color(0xFF1A161A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1A161A),
                surfaceVariant = Color(0xFFF0EAE9),
                onSurfaceVariant = Color(0xFF5A5156),
                outline = Color(0xFFC0B6BA),
                outlineVariant = Color(0xFFE4DCE0)
            )
        }

        ThemeStyle.TERRACOTTA -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFF29A7E),
                onPrimary = Color(0xFF331006),
                primaryContainer = Color(0xFF45241B),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFE8BF7E),
                onSecondary = Color(0xFF2B1C06),
                secondaryContainer = Color(0xFF33291F),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFF86C99B),
                onTertiary = Color(0xFF0A2715),
                background = Color(0xFF141110),
                onBackground = Color.White,
                surface = Color(0xFF1D1816),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF2B2421),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF6B5B54),
                outlineVariant = Color(0xFF3D332F)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFA64B32),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF7E4DE),
                onPrimaryContainer = Color(0xFF341108),
                secondary = Color(0xFFB37A32),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF5ECE0),
                onSecondaryContainer = Color(0xFF38230A),
                tertiary = Color(0xFF2E7D70),
                background = Color(0xFFF8F6F4),
                onBackground = Color(0xFF1A1412),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1A1412),
                surfaceVariant = Color(0xFFF0EAE6),
                onSurfaceVariant = Color(0xFF5B4D48),
                outline = Color(0xFFC2B4AE),
                outlineVariant = Color(0xFFE5DDD9)
            )
        }

        ThemeStyle.SLATE -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF96C0F7),
                onPrimary = Color(0xFF081C36),
                primaryContainer = Color(0xFF1E2D42),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFB1C4DB),
                onSecondary = Color(0xFF111E2C),
                secondaryContainer = Color(0xFF242B36),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFC5B1F0),
                onTertiary = Color(0xFF1E1138),
                background = Color(0xFF101216),
                onBackground = Color.White,
                surface = Color(0xFF171B21),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF242A33),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5F6878),
                outlineVariant = Color(0xFF343B46)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF2B4360),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE2EAF4),
                onPrimaryContainer = Color(0xFF0F1D2E),
                secondary = Color(0xFF446182),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE9EEF4),
                onSecondaryContainer = Color(0xFF182636),
                tertiary = Color(0xFF5A5EA6),
                background = Color(0xFFF5F6F8),
                onBackground = Color(0xFF11151B),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF11151B),
                surfaceVariant = Color(0xFFE9ECF0),
                onSurfaceVariant = Color(0xFF49525E),
                outline = Color(0xFFB3BAC4),
                outlineVariant = Color(0xFFDCE0E6)
            )
        }

        ThemeStyle.ROYAL_VIOLET -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFC09BFF),
                onPrimary = Color(0xFF23064D),
                primaryContainer = Color(0xFF341E5C),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFF48FB1),
                onSecondary = Color(0xFF3B0920),
                secondaryContainer = Color(0xFF3C2035),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFFFCE67),
                onTertiary = Color(0xFF2B1C00),
                background = Color(0xFF110E19),
                onBackground = Color.White,
                surface = Color(0xFF191524),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF272136),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF6B5F84),
                outlineVariant = Color(0xFF3B334D)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF6A2EE8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEDE3FF),
                onPrimaryContainer = Color(0xFF22005D),
                secondary = Color(0xFFD63384),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFCE2EF),
                onSecondaryContainer = Color(0xFF3D0622),
                tertiary = Color(0xFFD97706),
                onTertiary = Color.White,
                background = Color(0xFFF8F5FF),
                onBackground = Color(0xFF181226),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF181226),
                surfaceVariant = Color(0xFFEEE8FA),
                onSurfaceVariant = Color(0xFF534968),
                outline = Color(0xFFB9AECA),
                outlineVariant = Color(0xFFE2DAF0)
            )
        }

        ThemeStyle.SUNSET_CORAL -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFFF8F6B),
                onPrimary = Color(0xFF3C0E02),
                primaryContainer = Color(0xFF4D2114),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFFFC15E),
                onSecondary = Color(0xFF2F1C00),
                secondaryContainer = Color(0xFF3D2C16),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFFF7597),
                onTertiary = Color(0xFF380716),
                background = Color(0xFF151010),
                onBackground = Color.White,
                surface = Color(0xFF1E1716),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF2E2321),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF705C56),
                outlineVariant = Color(0xFF423430)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFE04826),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE2DA),
                onPrimaryContainer = Color(0xFF3D0C02),
                secondary = Color(0xFFD97706),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFEF0D6),
                onSecondaryContainer = Color(0xFF381C00),
                tertiary = Color(0xFFDB2777),
                onTertiary = Color.White,
                background = Color(0xFFFFF8F5),
                onBackground = Color(0xFF211411),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF211411),
                surfaceVariant = Color(0xFFF9EAE4),
                onSurfaceVariant = Color(0xFF634B45),
                outline = Color(0xFFCBB5AE),
                outlineVariant = Color(0xFFEDDCD6)
            )
        }

        ThemeStyle.NEON_AURORA -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF3CE6D0),
                onPrimary = Color(0xFF022622),
                primaryContainer = Color(0xFF0E3D38),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFF56D2FF),
                onSecondary = Color(0xFF042230),
                secondaryContainer = Color(0xFF133344),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFFA5B4FC),
                onTertiary = Color(0xFF141B4D),
                background = Color(0xFF0B1316),
                onBackground = Color.White,
                surface = Color(0xFF121D21),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF1D2D33),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF54737B),
                outlineVariant = Color(0xFF2B3F45)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF00897B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD2F5F0),
                onPrimaryContainer = Color(0xFF002722),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFD9F0FC),
                onSecondaryContainer = Color(0xFF042638),
                tertiary = Color(0xFF4F46E5),
                onTertiary = Color.White,
                background = Color(0xFFF2FBFA),
                onBackground = Color(0xFF0B1C1E),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0B1C1E),
                surfaceVariant = Color(0xFFE0F1F0),
                onSurfaceVariant = Color(0xFF3C595B),
                outline = Color(0xFF9EC0C2),
                outlineVariant = Color(0xFFCDE4E5)
            )
        }

        ThemeStyle.BERRY_ROSE -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFFF7EB6),
                onPrimary = Color(0xFF3E0521),
                primaryContainer = Color(0xFF4F1A34),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFC49BFF),
                onSecondary = Color(0xFF230A47),
                secondaryContainer = Color(0xFF32204B),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFF64E3B7),
                onTertiary = Color(0xFF04281C),
                background = Color(0xFF140E14),
                onBackground = Color.White,
                surface = Color(0xFF1D151D),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF2D212D),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF70596E),
                outlineVariant = Color(0xFF423140)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFBE185D),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFCE0EC),
                onPrimaryContainer = Color(0xFF3D041C),
                secondary = Color(0xFF7C3AED),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFEDE4FF),
                onSecondaryContainer = Color(0xFF240654),
                tertiary = Color(0xFF0D9488),
                onTertiary = Color.White,
                background = Color(0xFFFFF5FA),
                onBackground = Color(0xFF21111B),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF21111B),
                surfaceVariant = Color(0xFFF7E7F0),
                onSurfaceVariant = Color(0xFF614555),
                outline = Color(0xFFC9AFC0),
                outlineVariant = Color(0xFFECD8E4)
            )
        }

        ThemeStyle.COBALT_GOLD -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF78A9FF),
                onPrimary = Color(0xFF041D4A),
                primaryContainer = Color(0xFF18315E),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFFFC94D),
                onSecondary = Color(0xFF2D1E00),
                secondaryContainer = Color(0xFF3A2D12),
                onSecondaryContainer = Color.White,
                tertiary = Color(0xFF5CE0C4),
                onTertiary = Color(0xFF032820),
                background = Color(0xFF0D111A),
                onBackground = Color.White,
                surface = Color(0xFF141A26),
                onSurface = Color.White,
                surfaceVariant = Color(0xFF21293A),
                onSurfaceVariant = Color.White,
                outline = Color(0xFF5A6985),
                outlineVariant = Color(0xFF2E384D)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1D4ED8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDBE7FF),
                onPrimaryContainer = Color(0xFF061B54),
                secondary = Color(0xFFD97706),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFEF0D1),
                onSecondaryContainer = Color(0xFF361B00),
                tertiary = Color(0xFF0D9488),
                onTertiary = Color.White,
                background = Color(0xFFF4F7FF),
                onBackground = Color(0xFF0F172A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0F172A),
                surfaceVariant = Color(0xFFE5ECFA),
                onSurfaceVariant = Color(0xFF44526E),
                outline = Color(0xFFABB8D1),
                outlineVariant = Color(0xFFD7E0F2)
            )
        }
    }
}
