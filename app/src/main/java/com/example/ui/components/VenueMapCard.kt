package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.AlabasterSurface
import com.example.ui.theme.ChampagneBorder
import com.example.ui.theme.ChampagneSurface
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.TaupeMuted
import com.example.ui.theme.WarmGold
import com.example.util.QrAndMediaUtils
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val DEFAULT_ISTANBUL = LatLng(41.0082, 28.9784)

fun isGoogleMapsApiKeyConfigured(): Boolean {
    val key = BuildConfig.MAPS_API_KEY
    return key.isNotBlank() &&
        key != "YOUR_GOOGLE_MAPS_API_KEY" &&
        !key.startsWith("YOUR_", ignoreCase = true)
}

@Composable
fun VenueMapCard(
    venueName: String,
    address: String?,
    mapsUrl: String?,
    modifier: Modifier = Modifier,
    allowMapPinSelection: Boolean = false,
    onOpenExternalMaps: () -> Unit = {},
    onLocationPicked: ((lat: Double, lng: Double, resolvedAddress: String?, mapsUrl: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasMapsApiKey = remember { isGoogleMapsApiKeyConfigured() }

    var resolvedCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isGeocoding by remember { mutableStateOf(false) }

    LaunchedEffect(venueName, address, mapsUrl) {
        val urlCoords = QrAndMediaUtils.parseCoordinatesFromMapsUrl(mapsUrl)
        if (urlCoords != null) {
            resolvedCoords = urlCoords
            return@LaunchedEffect
        }
        val query = listOfNotNull(
            venueName.takeIf { it.isNotBlank() },
            address?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        if (query.isBlank()) {
            resolvedCoords = null
            return@LaunchedEffect
        }
        isGeocoding = true
        resolvedCoords = withContext(Dispatchers.IO) {
            QrAndMediaUtils.geocodeAddress(context, query)
        }
        isGeocoding = false
    }

    Card(
        modifier = modifier.fillMaxWidth().testTag("venue_map_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AlabasterSurface),
        border = BorderStroke(1.dp, ChampagneBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        tint = DeepGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (allowMapPinSelection) "Google Maps Mekân Konumu" else "Mekân Haritası",
                            style = MaterialTheme.typography.titleMedium,
                            color = EspressoDark
                        )
                        Text(
                            text = venueName.ifBlank { "Haritadan nokta seçin veya mekân adı girin" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaupeMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isGeocoding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = WarmGold
                    )
                }
            }

            val markerLatLng = resolvedCoords?.let { LatLng(it.first, it.second) } ?: DEFAULT_ISTANBUL

            if (hasMapsApiKey) {
                val cameraPositionState = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(markerLatLng, if (resolvedCoords != null) 15f else 11f)
                }
                LaunchedEffect(resolvedCoords) {
                    resolvedCoords?.let { (lat, lng) ->
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 15f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(isBuildingEnabled = true),
                        uiSettings = MapUiSettings(
                            zoomControlsEnabled = true,
                            mapToolbarEnabled = true,
                            compassEnabled = true
                        ),
                        onMapClick = { clicked ->
                            if (allowMapPinSelection && onLocationPicked != null) {
                                resolvedCoords = clicked.latitude to clicked.longitude
                                val url = String.format(
                                    Locale.US,
                                    "https://maps.google.com/?q=%.6f,%.6f",
                                    clicked.latitude,
                                    clicked.longitude
                                )
                                scope.launch {
                                    val rev = withContext(Dispatchers.IO) {
                                        QrAndMediaUtils.reverseGeocode(context, clicked.latitude, clicked.longitude)
                                    }
                                    onLocationPicked(clicked.latitude, clicked.longitude, rev, url)
                                }
                            }
                        }
                    ) {
                        if (resolvedCoords != null || allowMapPinSelection) {
                            Marker(
                                state = MarkerState(position = markerLatLng),
                                title = venueName.ifBlank { "Seçilen Mekân Konumu" },
                                snippet = address?.takeIf { it.isNotBlank() }
                            )
                        }
                    }
                }

                if (allowMapPinSelection) {
                    Text(
                        text = "İpucu: Harita üzerinde bir noktaya dokunarak davet koordinatlarını otomatik doldurabilirsiniz.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TaupeMuted
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ChampagneSurface,
                    border = BorderStroke(1.dp, ChampagneBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = DeepGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = resolvedCoords?.let { (lat, lng) ->
                                    String.format(Locale.US, "Konum Koordinatları: %.5f, %.5f", lat, lng)
                                } ?: "Mekân konumu Google Haritalar üzerinden açılmaya hazır",
                                style = MaterialTheme.typography.labelLarge,
                                color = EspressoDark
                            )
                        }
                        Text(
                            text = "Uygulama içi harita karoları için AI Studio Gizli Anahtarlar (Secrets) panelinden MAPS_API_KEY ekleyin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeMuted
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (resolvedCoords != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = DeepGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.4f, %.4f",
                                resolvedCoords!!.first,
                                resolvedCoords!!.second
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TaupeMuted
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (allowMapPinSelection && onLocationPicked != null && resolvedCoords == null && venueName.isNotBlank()) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                isGeocoding = true
                                val query = listOfNotNull(venueName, address?.takeIf { it.isNotBlank() }).joinToString(", ")
                                val found = withContext(Dispatchers.IO) {
                                    QrAndMediaUtils.geocodeAddress(context, query)
                                }
                                isGeocoding = false
                                if (found != null) {
                                    resolvedCoords = found
                                    val url = String.format(
                                        Locale.US,
                                        "https://maps.google.com/?q=%.6f,%.6f",
                                        found.first,
                                        found.second
                                    )
                                    onLocationPicked(found.first, found.second, address, url)
                                }
                            }
                        }
                    ) {
                        Text("Adresten Bul", color = DeepGold, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenExternalMaps,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WarmGold)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = null,
                            tint = DeepGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Google Haritalar'da Aç", color = EspressoDark)
                    }
                }
            }
        }
    }
}
