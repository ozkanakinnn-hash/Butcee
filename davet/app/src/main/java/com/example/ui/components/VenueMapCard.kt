package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.WarmGold
import com.example.util.QrAndMediaUtils
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val DEFAULT_ISTANBUL = LatLng(41.0082, 28.9784)

fun isGoogleMapsApiKeyConfigured(): Boolean {
    val key = BuildConfig.MAPS_API_KEY.trim()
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
    val extras = DavetimThemeExtras.colors
    val scope = rememberCoroutineScope()
    val hasMapsApiKey = remember { isGoogleMapsApiKeyConfigured() }
    val playServicesReady = remember(context) {
        runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
    }

    var resolvedCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isGeocoding by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }
    var isMapLoaded by remember(retryCount) { mutableStateOf(false) }
    var mapLoadTimedOut by remember(retryCount) { mutableStateOf(false) }

    LaunchedEffect(hasMapsApiKey, playServicesReady, retryCount) {
        if (hasMapsApiKey && playServicesReady) {
            runCatching { MapsInitializer.initialize(context.applicationContext) }
            isMapLoaded = false
            mapLoadTimedOut = false
            delay(5500L)
            if (!isMapLoaded) {
                mapLoadTimedOut = true
            }
        }
    }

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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extras.cardBorder)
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
                        tint = extras.goldDeep,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (allowMapPinSelection) "Google Maps Mekân Konumu" else "Mekân Haritası",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = venueName.ifBlank { "Haritadan nokta seçin veya mekân adı girin" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isGeocoding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = extras.goldAccent
                    )
                }
            }

            val markerLatLng = resolvedCoords?.let { LatLng(it.first, it.second) } ?: DEFAULT_ISTANBUL

            if (hasMapsApiKey && playServicesReady && !mapLoadTimedOut) {
                key(retryCount) {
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
                            onMapLoaded = {
                                isMapLoaded = true
                                mapLoadTimedOut = false
                            },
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (mapLoadTimedOut) extras.amberContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, extras.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (mapLoadTimedOut) Icons.Filled.WarningAmber else Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = if (mapLoadTimedOut) extras.amberText else extras.goldDeep,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    mapLoadTimedOut -> "Harita Karoları Yetkilendirilemedi"
                                    resolvedCoords != null -> String.format(
                                        Locale.US,
                                        "Konum Koordinatları: %.5f, %.5f",
                                        resolvedCoords!!.first,
                                        resolvedCoords!!.second
                                    )
                                    else -> "Mekân konumu Google Haritalar üzerinden açılmaya hazır"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = when {
                                mapLoadTimedOut ->
                                    "Google Cloud Console'da \"Maps SDK for Android\" API'sini etkinleştirip MAPS_API_KEY kısıtlamasına uygulama paketi (${context.packageName}) ve SHA-1 parmak izini ekleyin. Harici Google Haritalar ile konumu açmaya devam edebilirsiniz."
                                !playServicesReady ->
                                    "Bu cihazda Google Play Services harita desteği hazır değil; konumu doğrudan Google Haritalar uygulamasında açabilirsiniz."
                                else ->
                                    "Uygulama içi harita karoları için AI Studio Gizli Anahtarlar (Secrets) panelinden MAPS_API_KEY ekleyin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (mapLoadTimedOut) {
                            TextButton(
                                onClick = { retryCount++ },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.goldDeep)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Haritayı Tekrar Dene", color = extras.goldDeep)
                            }
                        }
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
                            tint = extras.goldDeep,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        Text("Adresten Bul", color = extras.goldDeep, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenExternalMaps,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extras.goldAccent)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = null,
                            tint = extras.goldDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Google Haritalar'da Aç", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
