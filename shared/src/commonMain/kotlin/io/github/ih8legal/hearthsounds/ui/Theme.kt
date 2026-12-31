package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colors that Material 3 has no role for. */
@Immutable
data class ExtraColors(
    val bar: Color,
    val onBar: Color,
    val field: Color,
    val card: Color,
    val heading: Color,
    val gold: Color,
    val onGold: Color,
    val mana: Color,
    val onMana: Color,
    val health: Color,
    val onHealth: Color,
    /** Also for the durability of weapons and locations. */
    val armor: Color,
    val onArmor: Color,
    val wavePlayed: Color,
    val waveIdle: Color,
    val waveTrack: Color,
    /** Around the page that is chosen at the top. */
    val ring: Color,
)

private val lightExtra =
    ExtraColors(
        bar = Color(0xFF571415),
        onBar = Color(0xFFFFE9D9),
        field = Color(0xFFFFF2DB),
        card = Color(0xFFFFF8F1),
        heading = Color(0xFF7E2A2A),
        gold = Color(0xFFFBC953),
        onGold = Color(0xFF3F2E00),
        mana = Color(0xFF3C5E98),
        onMana = Color(0xFFFFFFFF),
        health = Color(0xFFA3221C),
        onHealth = Color(0xFFFFFFFF),
        armor = Color(0xFF5B5F66),
        onArmor = Color(0xFFFFFFFF),
        wavePlayed = Color(0xFF7E2A2A),
        waveIdle = Color(0xFFA07B3A),
        waveTrack = Color(0xFFDBC491),
        ring = Color(0xFFFBC953),
    )

private val darkExtra =
    ExtraColors(
        bar = Color(0xFF3D0D0D),
        onBar = Color(0xFFFFDAD7),
        field = Color(0xFF2F291D),
        card = Color(0xFF2F291D),
        heading = Color(0xFFF0C04E),
        gold = Color(0xFFF0C04E),
        onGold = Color(0xFF3F2E00),
        mana = Color(0xFF21467E),
        onMana = Color(0xFFD7E2FF),
        health = Color(0xFF8C1D18),
        onHealth = Color(0xFFFFDAD6),
        armor = Color(0xFF4A4E55),
        onArmor = Color(0xFFE2E2E9),
        wavePlayed = Color(0xFFFFB3AF),
        waveIdle = Color(0xFFA8946A),
        waveTrack = Color(0xFF5C5136),
        ring = Color(0xFFF0C04E),
    )

/** What nobody can collect is blue instead of red, so that everybody knows at once where they are. */
private val lightNpcExtra =
    lightExtra.copy(
        bar = Color(0xFF12394B),
        onBar = Color(0xFFE3F5FC),
        field = Color(0xFFEDF6FA),
        card = Color(0xFFF7FCFE),
        heading = Color(0xFF14506A),
        wavePlayed = Color(0xFF14506A),
        waveIdle = Color(0xFF5F8596),
        waveTrack = Color(0xFFABC4CE),
        ring = Color(0xFF7CC9E0),
    )

private val darkNpcExtra =
    darkExtra.copy(
        bar = Color(0xFF0D2633),
        onBar = Color(0xFFCDEAF5),
        field = Color(0xFF1C2B31),
        card = Color(0xFF16262D),
        heading = Color(0xFF9AD7EA),
        wavePlayed = Color(0xFF9AD7EA),
        waveIdle = Color(0xFF7D98A3),
        waveTrack = Color(0xFF31464F),
        ring = Color(0xFF7CC9E0),
    )

private val lightScheme =
    lightColorScheme(
        primary = Color(0xFF7E2A2A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF571415),
        onPrimaryContainer = Color(0xFFFFE9D9),
        secondary = Color(0xFF6B5D2F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFCE5B),
        onSecondaryContainer = Color(0xFF3F2E00),
        tertiary = Color(0xFF3C5E98),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF8E6C3),
        onBackground = Color(0xFF231B05),
        surface = Color(0xFFF8E6C3),
        onSurface = Color(0xFF231B05),
        surfaceVariant = Color(0xFFEBD8AF),
        onSurfaceVariant = Color(0xFF54451D),
        surfaceTint = Color(0xFF7E2A2A),
        surfaceContainerLowest = Color(0xFFFFF8F1),
        surfaceContainerLow = Color(0xFFFFF2DB),
        surfaceContainer = Color(0xFFFFF2DB),
        surfaceContainerHigh = Color(0xFFFFF2DB),
        surfaceContainerHighest = Color(0xFFEBD8AF),
        outline = Color(0xFF887549),
        outlineVariant = Color(0xFFDBC491),
    )

private val darkScheme =
    darkColorScheme(
        primary = Color(0xFFF0C04E),
        onPrimary = Color(0xFF3F2E00),
        primaryContainer = Color(0xFF7E2A2A),
        onPrimaryContainer = Color(0xFFFFDAD7),
        secondary = Color(0xFFD9C58D),
        onSecondary = Color(0xFF3A2F05),
        secondaryContainer = Color(0xFF5C4300),
        onSecondaryContainer = Color(0xFFFFDF9B),
        tertiary = Color(0xFFADC6FF),
        onTertiary = Color(0xFF0E2F61),
        background = Color(0xFF171308),
        onBackground = Color(0xFFECE1CF),
        surface = Color(0xFF171308),
        onSurface = Color(0xFFECE1CF),
        surfaceVariant = Color(0xFF3B3426),
        onSurfaceVariant = Color(0xFFD4C5A5),
        surfaceTint = Color(0xFFF0C04E),
        surfaceContainerLowest = Color(0xFF110E05),
        surfaceContainerLow = Color(0xFF211C10),
        surfaceContainer = Color(0xFF211C10),
        surfaceContainerHigh = Color(0xFF2F291D),
        surfaceContainerHighest = Color(0xFF3B3426),
        outline = Color(0xFF9D8F72),
        outlineVariant = Color(0xFF5C5136),
    )

private val lightNpcScheme =
    lightScheme.copy(
        primary = Color(0xFF14506A),
        primaryContainer = Color(0xFF12394B),
        onPrimaryContainer = Color(0xFFE3F5FC),
        secondary = Color(0xFF3F6473),
        secondaryContainer = Color(0xFFA9DDF0),
        onSecondaryContainer = Color(0xFF06303F),
        background = Color(0xFFDCEAF0),
        onBackground = Color(0xFF0C1B21),
        surface = Color(0xFFDCEAF0),
        onSurface = Color(0xFF0C1B21),
        surfaceVariant = Color(0xFFC6DAE3),
        onSurfaceVariant = Color(0xFF3A4E57),
        surfaceTint = Color(0xFF14506A),
        surfaceContainerLowest = Color(0xFFF7FCFE),
        surfaceContainerLow = Color(0xFFEDF6FA),
        surfaceContainer = Color(0xFFEDF6FA),
        surfaceContainerHigh = Color(0xFFEDF6FA),
        surfaceContainerHighest = Color(0xFFC6DAE3),
        outline = Color(0xFF61777F),
        outlineVariant = Color(0xFFABC4CE),
    )

private val darkNpcScheme =
    darkScheme.copy(
        primary = Color(0xFF9AD7EA),
        onPrimary = Color(0xFF00313F),
        primaryContainer = Color(0xFF1F5568),
        onPrimaryContainer = Color(0xFFCDEAF5),
        secondary = Color(0xFFA9C7D1),
        onSecondary = Color(0xFF12313C),
        secondaryContainer = Color(0xFF1F5568),
        onSecondaryContainer = Color(0xFFD8F1FA),
        background = Color(0xFF0B1418),
        onBackground = Color(0xFFDDE9EE),
        surface = Color(0xFF0B1418),
        onSurface = Color(0xFFDDE9EE),
        surfaceVariant = Color(0xFF22343C),
        onSurfaceVariant = Color(0xFFBFD0D7),
        surfaceTint = Color(0xFF9AD7EA),
        surfaceContainerLowest = Color(0xFF080F12),
        surfaceContainerLow = Color(0xFF111D22),
        surfaceContainer = Color(0xFF111D22),
        surfaceContainerHigh = Color(0xFF16262D),
        surfaceContainerHighest = Color(0xFF22343C),
        outline = Color(0xFF7C949E),
        outlineVariant = Color(0xFF3B5560),
    )

private val LocalExtraColors = staticCompositionLocalOf { lightExtra }

val extraColors: ExtraColors
    @Composable get() = LocalExtraColors.current

@Composable
fun AppTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtraColors provides if (dark) darkExtra else lightExtra) {
        MaterialTheme(colorScheme = if (dark) darkScheme else lightScheme) {
            CompositionLocalProvider(LocalIndication provides ShownIndication, content = content)
        }
    }
}

/** Gives something the colors for what nobody can collect, if it [isNpc]. It has to be in an [AppTheme]. */
@Composable
fun NpcTheme(
    isNpc: Boolean = true,
    content: @Composable () -> Unit,
) {
    // The same places in the tree both ways, so that nothing starts anew when only the colors change.
    val usual = extraColors
    val dark = usual.onMana == darkExtra.onMana
    val extra = if (!isNpc) usual else if (dark) darkNpcExtra else lightNpcExtra
    val scheme = if (!isNpc) MaterialTheme.colorScheme else if (dark) darkNpcScheme else lightNpcScheme
    CompositionLocalProvider(LocalExtraColors provides extra) { MaterialTheme(colorScheme = scheme, content = content) }
}

/** A whole screen in these colors. */
@Composable
fun NpcScreen(content: @Composable () -> Unit) {
    NpcTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) }
}
