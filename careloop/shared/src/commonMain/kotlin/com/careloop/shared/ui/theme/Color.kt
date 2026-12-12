package com.careloop.shared.ui.theme

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// CARELOOP 2.0 – Soft Care Color Palette
val SoftCarePrimary = Color(0xFF008F83)
val SoftCarePrimaryDeep = Color(0xFF006D64)
val SoftCarePrimaryDark = Color(0xFF39C6B9)

val SoftCareMint = Color(0xFFBCEBDD)
val SoftCareMintSoft = Color(0xFFE2F5EE)
val SoftCareMintContainerDark = Color(0xFF153B38)

val SoftCareDarkPetrol = Color(0xFF103E46)
val SoftCareDarkPetrolSoft = Color(0xFF1B525B)

val SoftCareLightBg = Color(0xFFF4F8F7)
val SoftCareLightSurface = Color(0xFFFFFFFF)
val SoftCareLightSurfaceVariant = Color(0xFFE6F0EE)
val SoftCareLightText = Color(0xFF103E46)
val SoftCareLightMuted = Color(0xFF426267)

val SoftCareDarkBg = Color(0xFF101819)
val SoftCareDarkSurface = Color(0xFF162224)
val SoftCareDarkSurfaceVariant = Color(0xFF1E2D30)
val SoftCareDarkText = Color(0xFFEBF4F2)
val SoftCareDarkMuted = Color(0xFF9AB7B3)

val SoftCareWarning = Color(0xFFF0B36B)
val SoftCareWarningTextLight = Color(0xFF8C510A)
val SoftCareWarningContainerLight = Color(0xFFFFF2E0)
val SoftCareWarningContainerDark = Color(0xFF3B2813)

// Colorblind-safe Semantic Status Palette tuned for Soft Care contrast
val StatusTaken = SoftCarePrimaryDeep
val StatusTakenDark = Color(0xFF45D6C7)
val StatusTakenContainerLight = Color(0xFFDDF5EC)
val StatusTakenContainerDark = Color(0xFF123632)

val StatusSnoozed = SoftCareWarningTextLight
val StatusSnoozedDark = SoftCareWarning
val StatusSnoozedContainerLight = SoftCareWarningContainerLight
val StatusSnoozedContainerDark = SoftCareWarningContainerDark

val StatusAlert = Color(0xFFC83737)
val StatusAlertDark = Color(0xFFFF8383)
val StatusAlertContainerLight = Color(0xFFFDEBEB)
val StatusAlertContainerDark = Color(0xFF42191B)

val StatusSkipped = Color(0xFF546D71)
val StatusSkippedDark = Color(0xFF9FB6B9)
val StatusSkippedContainerLight = Color(0xFFEAF1F0)
val StatusSkippedContainerDark = Color(0xFF212E30)

@Immutable
data class CareLoopExtendedColors(
    val brandPrimary: Color,
    val darkPetrol: Color,
    val mintAccent: Color,
    val mintContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color,
    val warningOnContainer: Color,
    val taken: Color,
    val takenContainer: Color,
    val snoozed: Color,
    val snoozedContainer: Color,
    val alert: Color,
    val alertContainer: Color,
    val skipped: Color,
    val skippedContainer: Color,
    val cardBorder: Color,
    val ringTrack: Color,
    val heroGlowTop: Color,
    val heroGlowBottom: Color
)

val LightExtendedColors = CareLoopExtendedColors(
    brandPrimary = SoftCarePrimary,
    darkPetrol = SoftCareDarkPetrol,
    mintAccent = SoftCareMint,
    mintContainer = SoftCareMintSoft,
    warningAccent = SoftCareWarning,
    warningContainer = SoftCareWarningContainerLight,
    warningOnContainer = SoftCareWarningTextLight,
    taken = StatusTaken,
    takenContainer = StatusTakenContainerLight,
    snoozed = StatusSnoozed,
    snoozedContainer = StatusSnoozedContainerLight,
    alert = StatusAlert,
    alertContainer = StatusAlertContainerLight,
    skipped = StatusSkipped,
    skippedContainer = StatusSkippedContainerLight,
    cardBorder = Color(0xFFDCEAE6),
    ringTrack = Color(0xFFDDF0EB),
    heroGlowTop = Color(0xFFE6F6F1),
    heroGlowBottom = Color(0xFFF4F8F7)
)

val DarkExtendedColors = CareLoopExtendedColors(
    brandPrimary = SoftCarePrimaryDark,
    darkPetrol = SoftCareDarkPetrol,
    mintAccent = SoftCareMint,
    mintContainer = SoftCareMintContainerDark,
    warningAccent = SoftCareWarning,
    warningContainer = SoftCareWarningContainerDark,
    warningOnContainer = SoftCareWarning,
    taken = StatusTakenDark,
    takenContainer = StatusTakenContainerDark,
    snoozed = StatusSnoozedDark,
    snoozedContainer = StatusSnoozedContainerDark,
    alert = StatusAlertDark,
    alertContainer = StatusAlertContainerDark,
    skipped = StatusSkippedDark,
    skippedContainer = StatusSkippedContainerDark,
    cardBorder = Color(0xFF273A3D),
    ringTrack = Color(0xFF203639),
    heroGlowTop = Color(0xFF103E46),
    heroGlowBottom = Color(0xFF101819)
)

val LocalCareLoopColors = staticCompositionLocalOf { LightExtendedColors }
