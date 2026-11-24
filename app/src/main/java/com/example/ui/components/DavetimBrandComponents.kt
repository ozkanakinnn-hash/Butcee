package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.material3.OutlinedButton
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DavetimCatalog
import com.example.data.model.DavetimEvent
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold

@Composable
fun DavetimHeartsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    tint: Color = WarmGold
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.07f

        fun drawHeart(cx: Float, cy: Float, scale: Float, strokeColor: Color) {
            val path = Path().apply {
                moveTo(cx, cy + 9f * scale)
                cubicTo(cx - 11f * scale, cy + 1f * scale, cx - 12f * scale, cy - 8f * scale, cx - 5f * scale, cy - 10f * scale)
                cubicTo(cx - 1.5f * scale, cy - 11f * scale, cx, cy - 7.5f * scale, cx, cy - 6f * scale)
                cubicTo(cx, cy - 7.5f * scale, cx + 1.5f * scale, cy - 11f * scale, cx + 5f * scale, cy - 10f * scale)
                cubicTo(cx + 12f * scale, cy - 8f * scale, cx + 11f * scale, cy + 1f * scale, cx, cy + 9f * scale)
                close()
            }
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        val scale = w / 34f
        drawHeart(cx = w * 0.41f, cy = h * 0.47f, scale = scale, strokeColor = tint)
        drawHeart(cx = w * 0.59f, cy = h * 0.53f, scale = scale, strokeColor = tint.copy(alpha = 0.85f))
    }
}

@Composable
fun DavetimBrandHeader(
    modifier: Modifier = Modifier,
    showSubtitle: Boolean = true
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DavetimHeartsLogo(size = 54.dp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "DAVETİM",
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = PlayfairDisplayFamily,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            ),
            color = EspressoDark
        )
        if (showSubtitle) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Davet et, anılarını biriktir.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontStyle = FontStyle.Italic
                ),
                color = TaupeMuted
            )
        }
    }
}

@Composable
fun InvitationCardPreview(
    event: DavetimEvent,
    modifier: Modifier = Modifier,
    showInteractiveRsvpButtons: Boolean = false,
    rsvpSelection: String? = null,
    onRsvpSelect: (String) -> Unit = {},
    onOpenMaps: () -> Unit = {}
) {
    val template = DavetimCatalog.templates.firstOrNull {
        it.name.equals(event.templateCategory, ignoreCase = true) ||
            it.id.equals(event.templateCategory, ignoreCase = true)
    } ?: DavetimCatalog.templates.first()

    val parsedAccent = try {
        Color(AndroidColor.parseColor(event.accentColorHex))
    } catch (_: Exception) {
        Color(template.borderHex)
    }

    val cardBg = Color(template.bgHex)
    val textColor = Color(template.textHex)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.5.dp, parsedAccent.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle decorative gold corner flourish
            Canvas(modifier = Modifier.matchParentSize()) {
                val c = parsedAccent.copy(alpha = 0.25f)
                drawCircle(color = c, radius = 64.dp.toPx(), center = Offset(0f, 0f))
                drawCircle(color = c, radius = 76.dp.toPx(), center = Offset(size.width, size.height))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
                    .border(1.dp, parsedAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${template.badgeEmoji} ${event.eventType.uppercase()}",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                    color = parsedAccent
                )

                if (!event.coverImageUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val presetRes = when (event.coverImageUri) {
                        "preset://floral" -> R.drawable.img_cover_floral
                        "preset://gold" -> R.drawable.img_cover_gold
                        "preset://garden" -> R.drawable.img_cover_garden
                        else -> null
                    }
                    if (presetRes != null) {
                        Image(
                            painter = painterResource(id = presetRes),
                            contentDescription = "Davetiye kapak görseli",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, parsedAccent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        )
                    } else {
                        AsyncImage(
                            model = event.coverImageUri,
                            contentDescription = "Davetiye kapak fotoğrafı",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, parsedAccent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    DavetimHeartsLogo(size = 40.dp, tint = parsedAccent)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = event.hostNames,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = event.invitationMessage?.takeIf { it.isNotBlank() }
                        ?: "Bu özel günümüzde sizleri de aramızda görmekten mutluluk duyarız.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = parsedAccent.copy(alpha = 0.35f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = "Tarih ve Saat",
                        tint = parsedAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${event.eventDate}  •  ${event.startTime}",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = "Mekân",
                        tint = parsedAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = event.venueName,
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }

                if (!event.address.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = event.address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                }

                if (!event.rsvpDeadline.isNullOrBlank() || !event.contactInfo.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val footerLine = listOfNotNull(
                        event.rsvpDeadline?.takeIf { it.isNotBlank() }?.let { "LCV Son Tarih: $it" },
                        event.contactInfo?.takeIf { it.isNotBlank() }?.let { "İletişim: $it" }
                    ).joinToString("  •  ")
                    Text(
                        text = footerLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = parsedAccent,
                        textAlign = TextAlign.Center
                    )
                }

                if (showInteractiveRsvpButtons) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onOpenMaps,
                        border = BorderStroke(1.dp, parsedAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invitation_directions_button")
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, tint = parsedAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Haritada Yol Tarifi Aç", color = textColor)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onRsvpSelect("Katılıyorum") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (rsvpSelection == "Katılıyorum") SageSuccess else parsedAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rsvp_accept_button")
                        ) {
                            Text("Katılıyorum", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onRsvpSelect("Katılamıyorum") },
                            border = BorderStroke(1.dp, parsedAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rsvp_decline_button")
                        ) {
                            Text(
                                "Katılamıyorum",
                                color = if (rsvpSelection == "Katılamıyorum") parsedAccent else textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class DavetimTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Ana Sayfa", Icons.Filled.Home, Icons.Outlined.Home),
    EVENTS("events", "Organizasyonlar", Icons.Filled.Celebration, Icons.Outlined.Celebration),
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
        shadowElevation = 10.dp,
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

            // Center Gold '+' Button matching the mockup
            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(52.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(BrightGold, DeepGold))
                    )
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("nav_tab_${tab.route}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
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
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold)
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
