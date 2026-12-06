package it.cvto.diario.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.data.db.ServiceBucket
import it.cvto.diario.data.db.ShiftGridCategory

// Colori istituzionali Croce Verde Torino
val CvGreenPrimary = Color(0xFF1B6E3A)
val CvGreenSelected = Color(0xFF047857)
val CvGreenContainer = Color(0xFFD7F3DF)
val CvGreenOnContainer = Color(0xFF072914)

// Palette unificata e morbida (niente rosa, nessuna differenza tra Home, Calendario, Widget e Statistiche)
val ColorBaseBlue = Color(0xFF5B9BD5)
val ColorBaseBlueDark = Color(0xFF4A83BA)
val ColorAvanzataRed = Color(0xFFDC5A56)
val ColorAvanzataRedDark = Color(0xFFC94D49)
val ColorSecondariGreen = Color(0xFF52A869)
val ColorSecondariGreenDark = Color(0xFF428E56)
val ColorAssistenzaViolet = Color(0xFF8E6BC8)
val ColorAssistenzaVioletDark = Color(0xFF7D5AB8)
val ColorGrayShift = Color(0xFFA7B6BE)
val ColorGrayShiftDark = Color(0xFF4D5960)
val ColorFutureShift = Color(0xFFD7F3DF)
val ColorFutureShiftDark = Color(0xFF1B4329)

// Colori gravità / codici 118
val SeverityWhiteBg = Color(0xFFF5F5F5)
val SeverityWhiteText = Color(0xFF263238)
val SeverityGreenBg = Color(0xFF2E7D32)
val SeverityYellowBg = Color(0xFFF9A825)
val SeverityRedBg = Color(0xFFC62828)
val SeverityBlackBg = Color(0xFF1C1C1C)

private val LightColors = lightColorScheme(
    primary = CvGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = CvGreenContainer,
    onPrimaryContainer = CvGreenOnContainer,
    secondary = CvGreenPrimary,
    onSecondary = Color.White,
    secondaryContainer = CvGreenSelected,
    onSecondaryContainer = Color.White,
    background = Color(0xFFF7F9F7),
    onBackground = Color(0xFF191C1A),
    surface = Color.White,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFE7EDE8),
    onSurfaceVariant = Color(0xFF414942)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD896),
    onPrimary = Color(0xFF003919),
    primaryContainer = Color(0xFF0A5127),
    onPrimaryContainer = Color(0xFFC6F7D4),
    secondary = Color(0xFF7AD896),
    onSecondary = Color(0xFF003919),
    secondaryContainer = CvGreenSelected,
    onSecondaryContainer = Color.White,
    background = Color(0xFF111412),
    onBackground = Color(0xFFE1E3DF),
    surface = Color(0xFF1C221E),
    onSurface = Color(0xFFE1E3DF),
    surfaceVariant = Color(0xFF232A25),
    onSurfaceVariant = Color(0xFFA7B2A8)
)

@Composable
private fun Color.animateTheme(): Color = animateColorAsState(
    targetValue = this,
    animationSpec = tween(320, easing = FastOutSlowInEasing),
    label = "themeColor"
).value

@Composable
fun DiarioCvTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) DarkColors else LightColors
    val animatedScheme = target.copy(
        primary = target.primary.animateTheme(),
        onPrimary = target.onPrimary.animateTheme(),
        primaryContainer = target.primaryContainer.animateTheme(),
        onPrimaryContainer = target.onPrimaryContainer.animateTheme(),
        secondary = target.secondary.animateTheme(),
        onSecondary = target.onSecondary.animateTheme(),
        secondaryContainer = target.secondaryContainer.animateTheme(),
        onSecondaryContainer = target.onSecondaryContainer.animateTheme(),
        background = target.background.animateTheme(),
        onBackground = target.onBackground.animateTheme(),
        surface = target.surface.animateTheme(),
        onSurface = target.onSurface.animateTheme(),
        surfaceVariant = target.surfaceVariant.animateTheme(),
        onSurfaceVariant = target.onSurfaceVariant.animateTheme(),
        outline = target.outline.animateTheme(),
        outlineVariant = target.outlineVariant.animateTheme()
    )
    MaterialTheme(
        colorScheme = animatedScheme,
        content = content
    )
}

fun vehicleColor(type: VehicleType): Color = when (type) {
    VehicleType.MSB -> ColorBaseBlue
    VehicleType.MSA1, VehicleType.MSA2 -> ColorAvanzataRed
    VehicleType.SECONDARI -> ColorSecondariGreen
    VehicleType.ASSISTENZA -> ColorAssistenzaViolet
}

fun vehicleColorFromCode(code: String): Color = when (code) {
    VehicleType.MSA1.name, VehicleType.MSA2.name -> ColorAvanzataRed
    VehicleType.MSB.name -> ColorBaseBlue
    VehicleType.SECONDARI.name -> ColorSecondariGreen
    VehicleType.ASSISTENZA.name -> ColorAssistenzaViolet
    else -> ColorGrayShift
}

fun serviceBucketColor(bucket: ServiceBucket, isDarkTheme: Boolean): Color = when (bucket) {
    ServiceBucket.BASE -> if (isDarkTheme) ColorBaseBlueDark else ColorBaseBlue
    ServiceBucket.AVANZATA -> if (isDarkTheme) ColorAvanzataRedDark else ColorAvanzataRed
    ServiceBucket.SECONDARI -> if (isDarkTheme) ColorSecondariGreenDark else ColorSecondariGreen
    ServiceBucket.ASSISTENZA -> if (isDarkTheme) ColorAssistenzaVioletDark else ColorAssistenzaViolet
}

fun pastelGridBgColor(
    category: ShiftGridCategory,
    isDarkTheme: Boolean,
    emptyColor: Color
): Color = when (category) {
    ShiftGridCategory.BASE_BLUE -> if (isDarkTheme) ColorBaseBlueDark else ColorBaseBlue
    ShiftGridCategory.AVANZATA_RED -> if (isDarkTheme) ColorAvanzataRedDark else ColorAvanzataRed
    ShiftGridCategory.SECONDARI_GREEN -> if (isDarkTheme) ColorSecondariGreenDark else ColorSecondariGreen
    ShiftGridCategory.ASSISTENZA_VIOLET -> if (isDarkTheme) ColorAssistenzaVioletDark else ColorAssistenzaViolet
    ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT -> if (isDarkTheme) ColorGrayShiftDark else ColorGrayShift
    ShiftGridCategory.SCHEDULED_FUTURE -> emptyColor
    ShiftGridCategory.EMPTY -> emptyColor
}

fun pastelGridContentColor(
    category: ShiftGridCategory,
    isDarkTheme: Boolean,
    defaultColor: Color
): Color = when (category) {
    ShiftGridCategory.BASE_BLUE,
    ShiftGridCategory.AVANZATA_RED,
    ShiftGridCategory.SECONDARI_GREEN,
    ShiftGridCategory.ASSISTENZA_VIOLET -> Color.White
    ShiftGridCategory.GRAY_UNASSIGNED_OR_ABSENT ->
        if (isDarkTheme) Color(0xFFE1E3DF) else Color(0xFF263238)
    ShiftGridCategory.SCHEDULED_FUTURE -> defaultColor
    ShiftGridCategory.EMPTY -> defaultColor
}

fun severityBgColor(severity: SeverityCode): Color = when (severity) {
    SeverityCode.BIANCO -> SeverityWhiteBg
    SeverityCode.VERDE -> SeverityGreenBg
    SeverityCode.GIALLO -> SeverityYellowBg
    SeverityCode.ROSSO -> SeverityRedBg
}

fun severityContentColor(severity: SeverityCode): Color = when (severity) {
    SeverityCode.BIANCO -> SeverityWhiteText
    SeverityCode.VERDE -> Color.White
    SeverityCode.GIALLO -> Color(0xFF1A1400)
    SeverityCode.ROSSO -> Color.White
}

fun returnCodeBgColor(outcome: ReturnOutcomeCode): Color = when (outcome) {
    ReturnOutcomeCode.BIANCO -> SeverityWhiteBg
    ReturnOutcomeCode.VERDE -> SeverityGreenBg
    ReturnOutcomeCode.GIALLO -> SeverityYellowBg
    ReturnOutcomeCode.ROSSO -> SeverityRedBg
    ReturnOutcomeCode.NERO -> SeverityBlackBg
    ReturnOutcomeCode.NONE -> Color(0xFFCFD8DC)
}

fun returnCodeContentColor(outcome: ReturnOutcomeCode): Color = when (outcome) {
    ReturnOutcomeCode.BIANCO, ReturnOutcomeCode.NONE -> SeverityWhiteText
    ReturnOutcomeCode.GIALLO -> Color(0xFF1A1400)
    else -> Color.White
}
