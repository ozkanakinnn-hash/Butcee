package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DavetimEvent
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.InvitationThemePreset
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.ThemeButtonStyle
import com.example.ui.theme.ThemeOverlayMode
import com.example.ui.theme.bodyFontFamilyForKey
import com.example.ui.theme.fontFamilyForKey
import com.example.ui.viewmodel.DavetimViewModel
import com.example.util.QrAndMediaUtils

@Composable
fun InvitationCardPreview(
    event: DavetimEvent,
    modifier: Modifier = Modifier,
    showInteractiveRsvpButtons: Boolean = false,
    rsvpSelection: String? = null,
    onRsvpSelect: (String) -> Unit = {},
    onOpenMaps: () -> Unit = {}
) {
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
    val parsedAccent = parseHexOrDefault(event.accentColorHex, preset.accentHex)
    val titleFont = fontFamilyForKey(event.fontStyleKey)
    val bodyFont = bodyFontFamilyForKey(event.fontStyleKey)
    val placement = event.textPlacement.lowercase()

    val darkScrim = isDarkOverlay(preset.overlayMode)
    val panelColor = when (preset.overlayMode) {
        ThemeOverlayMode.VELVET_BORDEAUX -> Color(0xCC2C0610)
        ThemeOverlayMode.MIDNIGHT_NAVY -> Color(0xCC0D182E)
        ThemeOverlayMode.DARK_SCRIM -> Color(0xBF1A120E)
        ThemeOverlayMode.SOFT_CREAM_VEIL -> Color(0xE8FCF8F4)
        ThemeOverlayMode.FROSTED_LIGHT -> Color(0xEAFFFFFF)
    }
    val onPanelPrimary = if (darkScrim) Color(0xFFFDF8F0) else Color(0xFF281C16)
    val onPanelSecondary = if (darkScrim) Color(0xFFEBDAC6) else Color(0xFF5D4B41)

    val buttonShape = when (preset.buttonStyle) {
        ThemeButtonStyle.PILL_GOLD, ThemeButtonStyle.SOFT_PASTEL -> RoundedCornerShape(999.dp)
        ThemeButtonStyle.VIBRANT_POP -> RoundedCornerShape(16.dp)
        ThemeButtonStyle.NEON_GLOW -> RoundedCornerShape(12.dp)
        else -> RoundedCornerShape(14.dp)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, parsedAccent.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 390.dp)
        ) {
            // Full-bleed photographic backdrop with graceful fallback
            EventCoverImage(
                coverImageUri = event.coverImageUri,
                preset = preset,
                contentDescription = "${event.eventType} davetiye kapak görseli",
                modifier = Modifier.matchParentSize()
            )

            // Protective gradient scrim preserving photo top/focal details while ensuring readable typography
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(overlayScrimBrush(preset.overlayMode, placement))
            )

            // Top brand & category header pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.75.dp, parsedAccent.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DavetimHeartsLogo(size = 16.dp, tint = parsedAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${preset.badgeEmoji} ${event.eventType.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = bodyFont,
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }

                val daysLeft = DavetimViewModel.computeDaysRemaining(event.eventDateMillis)
                if (daysLeft != null) {
                    Surface(
                        color = parsedAccent.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (daysLeft == 0L) "Bugün!" else "$daysLeft gün kaldı",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Positioned translucent editorial text panel
            val contentAlignment = when (placement) {
                "top" -> Alignment.TopCenter
                "center" -> Alignment.Center
                else -> Alignment.BottomCenter
            }
            val topPad = if (placement == "top") 56.dp else 64.dp

            Surface(
                color = panelColor,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, parsedAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(contentAlignment)
                    .padding(start = 16.dp, end = 16.dp, top = topPad, bottom = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = event.title.ifBlank { "${event.hostNames} ${event.eventType}" },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = bodyFont,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = parsedAccent,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = event.hostNames,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp,
                            lineHeight = 33.sp
                        ),
                        color = onPanelPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = event.invitationMessage?.takeIf { it.isNotBlank() }
                            ?: DavetimThemeCatalog.defaultMessageForCategory(event.eventType),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = bodyFont,
                            lineHeight = 20.sp
                        ),
                        color = onPanelSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = parsedAccent.copy(alpha = 0.35f), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = "Tarih ve Saat",
                            tint = parsedAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${event.eventDate}  •  ${event.startTime}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFont),
                            color = onPanelPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "Mekân",
                            tint = parsedAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = event.venueName,
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFont),
                            color = onPanelPrimary,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!event.address.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = event.address,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFont),
                            color = onPanelSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!event.eventProgram.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = parsedAccent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Program: ${event.eventProgram}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = bodyFont),
                                color = onPanelPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (!event.rsvpDeadline.isNullOrBlank() || !event.contactInfo.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val footerLine = listOfNotNull(
                            event.rsvpDeadline?.takeIf { it.isNotBlank() }?.let { "LCV Son: $it" },
                            event.contactInfo?.takeIf { it.isNotBlank() }?.let { "İletişim: $it" }
                        ).joinToString("  •  ")
                        Text(
                            text = footerLine,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = bodyFont),
                            color = parsedAccent,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (showInteractiveRsvpButtons) {
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onOpenMaps,
                            border = BorderStroke(1.dp, parsedAccent),
                            shape = buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("invitation_directions_button")
                        ) {
                            Icon(Icons.Filled.Directions, contentDescription = null, tint = parsedAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Haritada Yol Tarifi Aç", color = onPanelPrimary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onRsvpSelect("Katılıyorum") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (rsvpSelection == "Katılıyorum") SageSuccess else parsedAccent
                                ),
                                shape = buttonShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("rsvp_accept_button")
                            ) {
                                Text("Katılıyorum", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onRsvpSelect("Katılamıyorum") },
                                border = BorderStroke(1.dp, parsedAccent),
                                shape = buttonShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("rsvp_decline_button")
                            ) {
                                Text(
                                    "Katılamıyorum",
                                    color = if (rsvpSelection == "Katılamıyorum") parsedAccent else onPanelPrimary,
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
}

/**
 * Full-screen mobile-web-style guest invitation experience with hero backdrop, countdown,
 * DAVETİM crest, date/time, venue & Google Maps link, Add to Calendar, RSVP, WhatsApp share,
 * and optional Event Program.
 */
@Composable
fun FullScreenGuestInvitationDialog(
    event: DavetimEvent,
    rsvpSelection: String?,
    onRsvpSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val preset = DavetimThemeCatalog.resolvePreset(event.templateCategory, event.eventType)
    val accent = parseHexOrDefault(event.accentColorHex, preset.accentHex)
    val titleFont = fontFamilyForKey(event.fontStyleKey)
    val bodyFont = bodyFontFamilyForKey(event.fontStyleKey)
    val daysLeft = DavetimViewModel.computeDaysRemaining(event.eventDateMillis)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = CreamBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Full-bleed Hero Invitation Section
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    EventCoverImage(
                        coverImageUri = event.coverImageUri,
                        preset = preset,
                        contentDescription = "Tam ekran davetiye görseli",
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.52f),
                                        Color.Black.copy(alpha = 0.18f),
                                        Color.Black.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DavetimHeartsLogo(size = 18.dp, tint = accent)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DAVETİM",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        letterSpacing = 2.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .testTag("fullscreen_preview_close")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Önizlemeyi Kapat", tint = Color.White)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${preset.badgeEmoji} ${event.eventType.uppercase()}" +
                                    (daysLeft?.let { if (it == 0L) " • BUGÜN!" else " • $it GÜN KALDI" } ?: ""),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = bodyFont,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = event.hostNames,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                lineHeight = 38.sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = event.title.ifBlank { "${event.hostNames} ${event.eventType}" },
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = bodyFont),
                            color = Color(0xFFF3E2C7),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Editorial Details Sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = preset.surfaceBgColor),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = event.invitationMessage?.takeIf { it.isNotBlank() }
                                    ?: DavetimThemeCatalog.defaultMessageForCategory(event.eventType),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = bodyFont,
                                    lineHeight = 23.sp
                                ),
                                color = preset.surfaceTextColor,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = accent.copy(alpha = 0.3f))
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = accent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${event.eventDate} • ${event.startTime}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = bodyFont),
                                    color = preset.surfaceTextColor
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = accent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = event.venueName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = bodyFont),
                                    color = preset.surfaceTextColor,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (!event.address.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = event.address,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFont),
                                    color = preset.surfaceTextColor.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (!event.eventProgram.isNullOrBlank()) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Etkinlik Programı", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = event.eventProgram,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    VenueMapCard(
                        venueName = event.venueName,
                        address = event.address,
                        mapsUrl = event.mapsUrl,
                        allowMapPinSelection = false,
                        onOpenExternalMaps = { QrAndMediaUtils.openGoogleMapsDirections(context, event) }
                    )

                    // Add to Calendar + WhatsApp Share actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { addToDeviceCalendar(context, event) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fullscreen_add_to_calendar")
                        ) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Takvime Ekle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { QrAndMediaUtils.shareInvitationText(context, event, "com.whatsapp") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fullscreen_whatsapp_share")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Interactive RSVP Section
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Katılım Bildirimi (LCV)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onRsvpSelect("Katılıyorum") },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (rsvpSelection == "Katılıyorum") SageSuccess else accent
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Katılıyorum")
                                }
                                OutlinedButton(
                                    onClick = { onRsvpSelect("Katılamıyorum") },
                                    border = BorderStroke(1.dp, accent),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Katılamıyorum")
                                }
                            }
                            if (rsvpSelection != null) {
                                Text(
                                    text = "Önizleme seçimi: \"$rsvpSelection\" • Bağlantı: ${QrAndMediaUtils.buildInvitationUrl(event.shareToken)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SageSuccess
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                }
            }
        }
    }
}

private fun addToDeviceCalendar(context: Context, event: DavetimEvent) {
    val startMs = event.eventDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, event.title.ifBlank { "${event.hostNames} ${event.eventType}" })
        putExtra(
            CalendarContract.Events.DESCRIPTION,
            event.invitationMessage ?: "DAVETİM organizasyonu"
        )
        putExtra(
            CalendarContract.Events.EVENT_LOCATION,
            listOfNotNull(event.venueName, event.address).joinToString(", ")
        )
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 4L * 3_600_000L)
    }
    runCatching { context.startActivity(intent) }
}

private fun parseHexOrDefault(hex: String, fallbackHex: String): Color {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (_: Exception) {
        try {
            Color(AndroidColor.parseColor(fallbackHex))
        } catch (_: Exception) {
            Color(0xFFC4964C)
        }
    }
}

private fun isDarkOverlay(mode: ThemeOverlayMode): Boolean = when (mode) {
    ThemeOverlayMode.DARK_SCRIM,
    ThemeOverlayMode.VELVET_BORDEAUX,
    ThemeOverlayMode.MIDNIGHT_NAVY -> true
    ThemeOverlayMode.FROSTED_LIGHT,
    ThemeOverlayMode.SOFT_CREAM_VEIL -> false
}

private fun overlayScrimBrush(mode: ThemeOverlayMode, placement: String): Brush {
    val base = when (mode) {
        ThemeOverlayMode.VELVET_BORDEAUX -> Color(0xFF3A0915)
        ThemeOverlayMode.MIDNIGHT_NAVY -> Color(0xFF0E1A32)
        ThemeOverlayMode.SOFT_CREAM_VEIL -> Color(0xFFF6EEE5)
        ThemeOverlayMode.FROSTED_LIGHT -> Color(0xFFF2ECE6)
        ThemeOverlayMode.DARK_SCRIM -> Color(0xFF1A120E)
    }
    return when (placement) {
        "top" -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.58f), base.copy(alpha = 0.22f), Color.Transparent)
        )
        "center" -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.22f), base.copy(alpha = 0.45f), base.copy(alpha = 0.28f))
        )
        else -> Brush.verticalGradient(
            listOf(Color.Transparent, base.copy(alpha = 0.28f), base.copy(alpha = 0.65f))
        )
    }
}
