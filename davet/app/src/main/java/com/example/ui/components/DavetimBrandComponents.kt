package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.EditorialCoralAccent
import com.example.ui.theme.EditorialCoralPressed
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.InvitationThemePreset
import com.example.ui.theme.PlayfairDisplayFamily

/**
 * DAVETİM Brand Emblem:
 * Two interlocking union rings cradling a refined central heart crest,
 * representing invitation, togetherness, and shared memories.
 */
@Composable
fun DavetimHeartsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tint: Color = EditorialCoralAccent,
    secondaryTint: Color = tint.copy(alpha = 0.65f)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (w * 0.064f).coerceAtLeast(1.8f)

        val ringRadius = w * 0.24f
        val leftCenter = Offset(w * 0.37f, h * 0.56f)
        val rightCenter = Offset(w * 0.63f, h * 0.56f)

        drawCircle(
            color = secondaryTint,
            radius = ringRadius,
            center = leftCenter,
            style = Stroke(width = strokeWidth * 0.92f)
        )
        drawCircle(
            color = tint,
            radius = ringRadius,
            center = rightCenter,
            style = Stroke(width = strokeWidth * 0.92f)
        )

        val s = w / 36f
        val hx = w * 0.5f
        val hy = h * 0.34f
        val heartPath = Path().apply {
            moveTo(hx, hy + 5.6f * s)
            cubicTo(hx - 6.8f * s, hy + 0.6f * s, hx - 7.4f * s, hy - 5.2f * s, hx - 3.2f * s, hy - 6.2f * s)
            cubicTo(hx - 0.9f * s, hy - 6.8f * s, hx, hy - 4.5f * s, hx, hy - 3.4f * s)
            cubicTo(hx, hy - 4.5f * s, hx + 0.9f * s, hy - 6.8f * s, hx + 3.2f * s, hy - 6.2f * s)
            cubicTo(hx + 7.4f * s, hy - 5.2f * s, hx + 6.8f * s, hy + 0.6f * s, hx, hy + 5.6f * s)
            close()
        }
        drawPath(
            path = heartPath,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun DavetimBrandHeader(
    modifier: Modifier = Modifier,
    showSubtitle: Boolean = true,
    darkSurface: Boolean = false
) {
    val extras = DavetimThemeExtras.colors
    val titleColor = if (darkSurface) Color(0xFFFDF8F0) else MaterialTheme.colorScheme.onBackground
    val sloganColor = if (darkSurface) Color(0xFFEBD6CE) else MaterialTheme.colorScheme.onSurfaceVariant
    val emblemTint = if (darkSurface) Color(0xFFF47D67) else extras.coralAccent

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DavetimHeartsLogo(size = 52.dp, tint = emblemTint)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "DAVETİM",
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = PlayfairDisplayFamily,
                letterSpacing = 5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = titleColor
        )
        if (showSubtitle) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(
                    modifier = Modifier.width(22.dp),
                    thickness = 0.8.dp,
                    color = emblemTint.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Davet et, anılarını biriktir.",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GreatVibesFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 22.sp
                    ),
                    color = sloganColor
                )
                Spacer(modifier = Modifier.width(10.dp))
                HorizontalDivider(
                    modifier = Modifier.width(22.dp),
                    thickness = 0.8.dp,
                    color = emblemTint.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = DavetimThemeExtras.colors.cardBorder,
    shape: Shape = RoundedCornerShape(22.dp),
    elevationDp: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(0.9.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevationDp),
        content = content
    )
}

@Composable
fun EditorialPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = Color.White,
    shape: Shape = RoundedCornerShape(18.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "editorialBtnScale"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
        contentPadding = contentPadding,
        modifier = modifier
            .scale(scale)
            .height(48.dp),
        content = content
    )
}

@Composable
fun EditorialSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable RowScope.() -> Unit
) {
    val extras = DavetimThemeExtras.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        border = BorderStroke(1.dp, extras.cardBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier.height(48.dp),
        content = content
    )
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    scriptEyebrow: String? = null,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val extras = DavetimThemeExtras.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!scriptEyebrow.isNullOrBlank()) {
                Text(
                    text = scriptEyebrow,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GreatVibesFamily,
                        fontSize = 20.sp
                    ),
                    color = extras.coralAccent
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = extras.coralAccent
                )
            }
        }
    }
}

@Composable
fun DavetimUtilityBarActions(
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    avatarInitial: String = "D",
    unreadAlertCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null
) {
    val extras = DavetimThemeExtras.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.cardBorder)
            ) {
                IconButton(
                    onClick = { onOpenNotifications?.invoke() ?: onOpenSettings() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Bildirimler ve Ayarlar",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            if (unreadAlertCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = extras.coralAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(if (unreadAlertCount > 9) 18.dp else 16.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (unreadAlertCount > 9) "9+" else unreadAlertCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
        Surface(
            shape = CircleShape,
            color = extras.blushAccent,
            border = BorderStroke(1.dp, extras.coralAccent.copy(alpha = 0.35f)),
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenProfile)
                .testTag("top_profile_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = avatarInitial.take(1).uppercase().ifBlank { "D" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
fun EventCoverImage(
    coverImageUri: String?,
    preset: InvitationThemePreset,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val presetDrawable = DavetimThemeCatalog.resolveCoverDrawable(coverImageUri, preset)
    if (presetDrawable != null) {
        Image(
            painter = painterResource(id = presetDrawable),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        SubcomposeAsyncImage(
            model = coverImageUri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(preset.fallbackGradient))
                )
            },
            error = {
                Image(
                    painter = painterResource(id = preset.coverDrawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}

/**
 * Section 11 Bottom Navigation:
 * Ana Sayfa | Etkinliklerim | [Oluştur (+)] | Anılar | Profil
 */
enum class DavetimTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Ana Sayfa", Icons.Filled.Home, Icons.Outlined.Home),
    EVENTS("events", "Etkinliklerim", Icons.Filled.Celebration, Icons.Outlined.Celebration),
    MEMORIES("memories", "Anılar", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
    PROFILE("profile", "Profil", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun DavetimBottomBar(
    currentRoute: String?,
    onSelectTab: (DavetimTab) -> Unit,
    onCreateClick: () -> Unit
) {
    val extras = DavetimThemeExtras.colors
    val memoriesActive = currentRoute == DavetimTab.MEMORIES.route || currentRoute == "photos"
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(0.8.dp, extras.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            BottomNavTabItem(
                tab = DavetimTab.HOME,
                selected = currentRoute == DavetimTab.HOME.route,
                onClick = { onSelectTab(DavetimTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTabItem(
                tab = DavetimTab.EVENTS,
                selected = currentRoute == DavetimTab.EVENTS.route,
                onClick = { onSelectTab(DavetimTab.EVENTS) },
                modifier = Modifier.weight(1f)
            )

            // Prominent center "Oluştur" button
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onCreateClick)
                    .padding(vertical = 2.dp)
                    .testTag("bottom_create_fab"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-2).dp)
                        .size(46.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(EditorialCoralAccent, EditorialCoralPressed))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Etkinlik Oluştur",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Oluştur",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    ),
                    color = extras.coralAccent,
                    maxLines = 1
                )
            }

            BottomNavTabItem(
                tab = DavetimTab.MEMORIES,
                selected = memoriesActive,
                onClick = { onSelectTab(DavetimTab.MEMORIES) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTabItem(
                tab = DavetimTab.PROFILE,
                selected = currentRoute == DavetimTab.PROFILE.route,
                onClick = { onSelectTab(DavetimTab.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavTabItem(
    tab: DavetimTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = DavetimThemeExtras.colors
    val tint = if (selected) extras.coralAccent else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("nav_tab_${tab.route}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) extras.coralAccent.copy(alpha = 0.13f) else Color.Transparent)
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.5.sp
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val extras = DavetimThemeExtras.colors
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        borderColor = extras.cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = extras.coralAccent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                EditorialPrimaryButton(onClick = onAction) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun KvkkAiConsentDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "KVKK ve AI Fotoğraf Analizi İzni",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Text(
                text = "Fotoğraflarınız yalnızca dans, pasta, eğlence, aile ve arkadaşlar gibi sahne kategorilerine ayırmak, " +
                    "bulanık kareleri işaretlemek ve en iyi anıları önermek amacıyla Gemini yapay zekâ modeline gönderilir.\n\n" +
                    "• Yüz tanıma veya kişi kimliklendirmesi yapılmaz.\n" +
                    "• Analiz sonucunu istediğiniz zaman silebilir veya ayarlardan izni kapatabilirsiniz.\n\n" +
                    "Devam etmek için onay veriyor musunuz?",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White),
                modifier = Modifier.testTag("kvkk_accept_button")
            ) {
                Text("Onaylıyorum ve Analiz Et")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}
