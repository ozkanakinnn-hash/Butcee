package com.careloop.shared.ui.components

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
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class CareLoopTab(val route: String) {
    TODAY("today"),
    MEDICATIONS("medications"),
    HEALTH("health"),
    FAMILY("family"),
    SETTINGS("settings")
}

object SoftCareMetrics {
    val CardRadius = 22.dp
    val ButtonRadius = 18.dp
    val StandardButtonHeight = 54.dp
    val SimpleButtonHeight = 64.dp

    @Composable
    fun buttonMinHeight(uiMode: UiMode = CareLoopTheme.uiMode): Dp =
        if (uiMode == UiMode.SIMPLE) SimpleButtonHeight else StandardButtonHeight
}

/**
 * Custom CareLoop infinity-heart mark drawn on Compose Canvas in Soft Care Teal -> Mint gradient.
 */
@Composable
fun CareLoopInfinityLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = CareLoopTheme.extended.mintAccent
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.14f
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.58f)
            cubicTo(w * 0.30f, h * 0.14f, w * 0.06f, h * 0.30f, w * 0.10f, h * 0.58f)
            cubicTo(w * 0.14f, h * 0.84f, w * 0.38f, h * 0.82f, w * 0.50f, h * 0.58f)
            cubicTo(w * 0.62f, h * 0.34f, w * 0.86f, h * 0.30f, w * 0.90f, h * 0.58f)
            cubicTo(w * 0.94f, h * 0.84f, w * 0.70f, h * 0.86f, w * 0.50f, h * 0.58f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(primary, SoftCarePrimary, SoftCareMint.copy(alpha = 0.95f), accent),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun CareLoopAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = CareLoopTheme.extended
    Box(
        modifier = modifier.background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    ext.heroGlowTop.copy(alpha = 0.65f),
                    MaterialTheme.colorScheme.background,
                    ext.heroGlowBottom.copy(alpha = 0.85f)
                )
            )
        )
    ) {
        Column(content = content)
    }
}

@Composable
fun CareLoopCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: Dp = 16.dp,
    cornerRadius: Dp = SoftCareMetrics.CardRadius,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = CareLoopTheme.extended
    val shape = RoundedCornerShape(cornerRadius)
    val border = BorderStroke(1.dp, borderColor ?: ext.cardBorder)
    val elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 4.dp)
    // Tema dışı (harmanlanmış/yarı saydam) kart renklerinde içerik rengi, kökteki varsayılan siyah yerine
    // temanın onSurface rengine düşer; koyu temada metinler okunur kalır.
    val schemeContent = contentColorFor(containerColor)
    val contentColor = if (schemeContent == LocalContentColor.current) MaterialTheme.colorScheme.onSurface else schemeContent

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor),
            border = border,
            elevation = elevation
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor),
            border = border,
            elevation = elevation
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun AdherenceProgressRing(
    progress: Float,
    percentageText: String,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 9.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "adherence_ring_progress"
    )
    val trackColor = CareLoopTheme.extended.ringTrack

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = percentageText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun CareLoopStatusBadge(
    status: DoseStatus,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val (bg, fg, icon, label) = when (status) {
        DoseStatus.TAKEN -> Quad(ext.takenContainer, ext.taken, Icons.Filled.CheckCircle, strings.get("badge_taken"))
        DoseStatus.UPCOMING -> Quad(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Icons.Filled.Schedule, strings.get("badge_upcoming"))
        DoseStatus.SNOOZED -> Quad(ext.snoozedContainer, ext.snoozed, Icons.Filled.Snooze, strings.get("badge_snoozed"))
        DoseStatus.SKIPPED -> Quad(ext.skippedContainer, ext.skipped, Icons.Outlined.Cancel, strings.get("badge_skipped"))
        DoseStatus.NOT_CONFIRMED -> Quad(ext.alertContainer, ext.alert, Icons.Filled.WarningAmber, strings.get("badge_not_confirmed"))
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(15.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun CareLoopAvatar(
    photoUri: String,
    name: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    if (photoUri.isNotBlank()) {
        AsyncImage(
            model = photoUri,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString()
                if (initial != null) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = name,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileSwitcherPill(
    activeName: String,
    isCaregiverView: Boolean,
    hasMultipleProfiles: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val bgColor = if (isCaregiverView) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
    val textColor = if (isCaregiverView) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("profile_switcher_pill"),
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, CareLoopTheme.extended.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = activeName,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasMultipleProfiles) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = strings.get("switch_profile"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun CareLoopBottomBar(
    currentTab: CareLoopTab,
    uiMode: UiMode = UiMode.STANDARD,
    onSelectTab: (CareLoopTab) -> Unit,
    onQuickAddClick: () -> Unit
) {
    val strings = LocalStrings.current
    val ext = CareLoopTheme.extended
    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(0.5.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (uiMode != UiMode.STANDARD) {
                val items = if (uiMode == UiMode.SIMPLE) {
                    listOf(
                        Triple(CareLoopTab.TODAY, Icons.Filled.Home, strings.get("nav_today")),
                        Triple(CareLoopTab.MEDICATIONS, Icons.Filled.Medication, strings.get("nav_meds")),
                        Triple(CareLoopTab.HEALTH, Icons.Filled.Favorite, strings.get("nav_health")),
                        Triple(CareLoopTab.SETTINGS, Icons.Filled.Person, strings.get("nav_profile"))
                    )
                } else {
                    listOf(
                        Triple(CareLoopTab.TODAY, Icons.Filled.Home, strings.get("nav_today")),
                        Triple(CareLoopTab.MEDICATIONS, Icons.Filled.Medication, strings.get("nav_meds")),
                        Triple(CareLoopTab.SETTINGS, Icons.Filled.Person, strings.get("nav_profile"))
                    )
                }
                items.forEach { (tab, icon, label) ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { onSelectTab(tab) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = navItemColors,
                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                    )
                }
            } else {
                // Exact 5-slot Soft Care Bottom Bar: Bugün | İlaçlar | Ekle | Sağlık | Profil
                NavigationBarItem(
                    selected = currentTab == CareLoopTab.TODAY,
                    onClick = { onSelectTab(CareLoopTab.TODAY) },
                    icon = { Icon(Icons.Filled.Home, contentDescription = strings.get("nav_today")) },
                    label = {
                        Text(
                            text = strings.get("nav_today"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_tab_${CareLoopTab.TODAY.route}")
                )
                NavigationBarItem(
                    selected = currentTab == CareLoopTab.MEDICATIONS,
                    onClick = { onSelectTab(CareLoopTab.MEDICATIONS) },
                    icon = { Icon(Icons.Filled.Medication, contentDescription = strings.get("nav_meds")) },
                    label = {
                        Text(
                            text = strings.get("nav_meds"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_tab_${CareLoopTab.MEDICATIONS.route}")
                )

                // Center Soft Care Quick-Add Action ("Ekle")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onQuickAddClick)
                        .padding(vertical = 4.dp)
                        .testTag("quick_add_fab")
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(width = 52.dp, height = 38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = strings.get("nav_add"),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = strings.get("nav_add"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                NavigationBarItem(
                    selected = currentTab == CareLoopTab.HEALTH,
                    onClick = { onSelectTab(CareLoopTab.HEALTH) },
                    icon = { Icon(Icons.Filled.Favorite, contentDescription = strings.get("nav_health")) },
                    label = {
                        Text(
                            text = strings.get("nav_health"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_tab_${CareLoopTab.HEALTH.route}")
                )
                NavigationBarItem(
                    selected = currentTab == CareLoopTab.SETTINGS,
                    onClick = { onSelectTab(CareLoopTab.SETTINGS) },
                    icon = { Icon(Icons.Filled.Person, contentDescription = strings.get("nav_profile")) },
                    label = {
                        Text(
                            text = strings.get("nav_profile"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_tab_${CareLoopTab.SETTINGS.route}")
                )
            }
        }
    }
}

@Composable
fun CareLoopNavRail(
    currentTab: CareLoopTab,
    uiMode: UiMode = UiMode.STANDARD,
    onSelectTab: (CareLoopTab) -> Unit,
    onQuickAddClick: () -> Unit
) {
    val strings = LocalStrings.current
    val items = when (uiMode) {
        UiMode.CHILD -> listOf(
            Triple(CareLoopTab.TODAY, Icons.Filled.Home, strings.get("nav_today")),
            Triple(CareLoopTab.MEDICATIONS, Icons.Filled.Medication, strings.get("nav_meds")),
            Triple(CareLoopTab.SETTINGS, Icons.Filled.Person, strings.get("nav_profile"))
        )
        UiMode.SIMPLE -> listOf(
            Triple(CareLoopTab.TODAY, Icons.Filled.Home, strings.get("nav_today")),
            Triple(CareLoopTab.MEDICATIONS, Icons.Filled.Medication, strings.get("nav_meds")),
            Triple(CareLoopTab.HEALTH, Icons.Filled.Favorite, strings.get("nav_health")),
            Triple(CareLoopTab.SETTINGS, Icons.Filled.Person, strings.get("nav_profile"))
        )
        UiMode.STANDARD -> listOf(
            Triple(CareLoopTab.TODAY, Icons.Filled.Home, strings.get("nav_today")),
            Triple(CareLoopTab.MEDICATIONS, Icons.Filled.Medication, strings.get("nav_meds")),
            Triple(CareLoopTab.HEALTH, Icons.Filled.Favorite, strings.get("nav_health")),
            Triple(CareLoopTab.FAMILY, Icons.Filled.FamilyRestroom, strings.get("nav_family")),
            Triple(CareLoopTab.SETTINGS, Icons.Filled.Person, strings.get("nav_profile"))
        )
    }
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                CareLoopInfinityLogo(size = 40.dp)
                if (uiMode == UiMode.STANDARD) {
                    Spacer(Modifier.height(12.dp))
                    FloatingActionButton(
                        onClick = onQuickAddClick,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                        modifier = Modifier.testTag("quick_add_rail_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.get("nav_add"))
                    }
                }
            }
        }
    ) {
        items.forEach { (tab, icon, label) ->
            NavigationRailItem(
                selected = currentTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("rail_tab_${tab.route}")
            )
        }
    }
}

@Composable
fun CareLoopLoadingState(modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Box(modifier = modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(strings.get("loading"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CareLoopErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val btnHeight = SoftCareMetrics.buttonMinHeight()
    CareLoopCard(modifier = modifier.padding(16.dp), containerColor = MaterialTheme.colorScheme.errorContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(
                text = message.ifBlank { strings.get("error_generic") },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                modifier = Modifier.heightIn(min = btnHeight).testTag("retry_button")
            ) {
                Text(strings.get("retry"))
            }
        }
    }
}

@Composable
fun CareLoopEmptyState(
    icon: ImageVector,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val btnHeight = SoftCareMetrics.buttonMinHeight()
    CareLoopCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(SoftCareMetrics.ButtonRadius),
                    modifier = Modifier.heightIn(min = btnHeight).testTag("empty_action_button")
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
