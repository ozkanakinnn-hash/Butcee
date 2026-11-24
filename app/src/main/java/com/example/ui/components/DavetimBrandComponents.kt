package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.InvitationThemePreset
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold

/**
 * DAVETİM Brand Emblem:
 * Two interlocking union rings cradling a refined central heart crest,
 * representing invitation, togetherness, and shared memories.
 * Cleanly legible from 20.dp badges up to 64.dp splash/header marks.
 */
@Composable
fun DavetimHeartsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tint: Color = WarmGold,
    secondaryTint: Color = tint.copy(alpha = 0.72f)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = (w * 0.068f).coerceAtLeast(1.8f)

        // Two interlocking rings representing union & celebration
        val ringRadius = w * 0.25f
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

        // Delicate crown heart formed above the union of the rings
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
    val titleColor = if (darkSurface) Color(0xFFFDF8F0) else EspressoDark
    val sloganColor = if (darkSurface) Color(0xFFE7D3B7) else TaupeMuted
    val emblemTint = if (darkSurface) BrightGold else WarmGold

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DavetimHeartsLogo(size = 56.dp, tint = emblemTint)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "DAVETİM",
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = PlayfairDisplayFamily,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.Bold
            ),
            color = titleColor
        )
        if (showSubtitle) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(
                    modifier = Modifier.width(24.dp),
                    thickness = 1.dp,
                    color = emblemTint.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Davet et, anılarını biriktir.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = CormorantGaramondFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    ),
                    color = sloganColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                HorizontalDivider(
                    modifier = Modifier.width(24.dp),
                    thickness = 1.dp,
                    color = emblemTint.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * Renders an event cover background using either a bundled curated photographic preset,
 * a user-picked/AI URI with a luxury gradient fallback if loading fails, or the theme's gradient.
 */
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

enum class DavetimTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Ana Sayfa", Icons.Filled.Home, Icons.Outlined.Home),
    EVENTS("events", "Etkinlikler", Icons.Filled.Celebration, Icons.Outlined.Celebration),
    MEMORIES("memories", "Anılar", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
    PROFILE("profile", "Profil", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun DavetimBottomBar(
    currentRoute: String?,
    onSelectTab: (DavetimTab) -> Unit,
    onCreateClick: () -> Unit
) {
    Surface(
        color = AlabasterSurface,
        shadowElevation = 12.dp,
        border = BorderStroke(0.5.dp, ChampagneBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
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

            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(52.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BrightGold, DeepGold)))
                    .clickable(onClick = onCreateClick)
                    .testTag("bottom_create_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Yeni Organizasyon Oluştur",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            BottomNavTabItem(
                tab = DavetimTab.MEMORIES,
                selected = currentRoute == DavetimTab.MEMORIES.route,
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
    val tint = if (selected) DeepGold else TaupeMuted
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
                .background(if (selected) WarmGold.copy(alpha = 0.14f) else Color.Transparent)
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = DeepGold,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = EspressoDark,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TaupeMuted,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(actionLabel)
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
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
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
