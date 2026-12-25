package com.example.ui.dialogs

import com.example.i18n.t
import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.tx
import kotlinx.coroutines.launch
import com.example.data.LocationsData
import com.example.data.TurkeyProvinces
import com.example.data.WorldCountry
import java.util.Locale

@Composable
fun LocationSelectorDialog(
  currentCountry: String = "Türkiye",
  currentCity: String,
  currentDistrict: String,
  onLocationSelected: (country: String, city: String, district: String) -> Unit,
  /** "Konumumu bul": koordinatıyla birlikte bulunan yer (yurt dışında vakitler koordinata göre alınır). */
  onDetected: (com.example.util.AutoLocation.Detected) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }

  var selectedCountry by remember {
    mutableStateOf(LocationsData.countries.find { it.name.equals(currentCountry, ignoreCase = true) } ?: LocationsData.countries.first())
  }
  var selectedCity by remember { mutableStateOf(currentCity) }
  var selectedDistrict by remember { mutableStateOf(currentDistrict) }

  // Step navigation: 0 = Choose Country, 1 = Choose City/Province, 2 = Choose District (if Turkey)
  var selectionStep by remember { mutableStateOf(1) } // Default to city selection

  val scope = androidx.compose.runtime.rememberCoroutineScope()
  var searching by remember { mutableStateOf(false) }
  fun findMe() {
    if (searching) return
    searching = true
    scope.launch {
      // Eskiden yalnız telefonun hafızasındaki son konuma bakılıyordu; yoksa düğme hiçbir şey yapmıyordu
      val d = com.example.util.AutoLocation.detect(context)
      searching = false
      if (d != null) { onDetected(d); onDismiss() }
      else Toast.makeText(context, tx("Konum alınamadı, lütfen listeden seçin.", "Couldn't get your location, please choose from the list."), Toast.LENGTH_LONG).show()
    }
  }
  val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    if (com.example.util.AutoLocation.hasPermission(context)) findMe()
    else Toast.makeText(context, tx("Konum izni verilmedi. Listeden seçebilirsiniz.", "Location permission denied. You can choose from the list."), Toast.LENGTH_SHORT).show()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .fillMaxHeight(0.85f)
        .clip(RoundedCornerShape(24.dp))
        .testTag("location_selector_dialog"),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = when (selectionStep) {
                0 -> tx("Ülke seçin", "Choose country")
                2 -> tx("$selectedCity: ilçe seçin", "$selectedCity: choose district")
                else -> tx("${selectedCountry.label()}: şehir seçin", "${selectedCountry.label()}: choose city")
              },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = t("Tüm dünya şehirleri"),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(imageVector = Icons.Default.Close, contentDescription = tx("Kapat", "Close"))
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Step breadcrumb / Country toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          OutlinedButton(
            onClick = {
              if (selectionStep > 0) selectionStep = 0 else selectionStep = 1
            },
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(imageVector = Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (selectionStep == 0) tx("Şehirlere dön", "Back to cities") else tx("Ülke: ${selectedCountry.label()} ▾", "Country: ${selectedCountry.label()} ▾"),
              fontSize = 12.sp
            )
          }

          if (selectionStep == 2) {
            OutlinedButton(
              onClick = { selectionStep = 1 },
              shape = RoundedCornerShape(10.dp)
            ) {
              Text(tx("‹ İl değiştir", "‹ Change province"), fontSize = 12.sp)
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // GPS Quick Option
        OutlinedButton(
          onClick = {
            if (com.example.util.AutoLocation.hasPermission(context)) findMe()
            else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
          },
          enabled = !searching,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("use_gps_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(
            imageVector = Icons.Default.MyLocation,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (searching) tx("Konumun bulunuyor…", "Finding your location…") else tx("Konumumu bul", "Find my location"), fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Input
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = {
            Text(
              when (selectionStep) {
                0 -> tx("Ülke ara (ör. Almanya)", "Search country")
                2 -> tx("İlçe ara", "Search district")
                else -> tx("Şehir ara", "Search city")
              }
            )
          },
          leadingIcon = {
            Icon(imageVector = Icons.Default.Search, contentDescription = null)
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("search_location_input"),
          shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Lists based on step
        when (selectionStep) {
          0 -> {
            // Country List
            val filteredCountries = remember(searchQuery) {
              if (searchQuery.isBlank()) LocationsData.countries
              else LocationsData.countries.filter { it.name.matches(searchQuery) || it.label().matches(searchQuery) }
            }
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
              items(filteredCountries) { country ->
                val isSelected = country.code == selectedCountry.code
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable {
                      selectedCountry = country
                      selectedCity = country.cities.firstOrNull() ?: "Merkez"
                      selectionStep = 1
                      searchQuery = ""
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = country.label(), fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                  }
                  Text(text = "${country.cities.size} " + tx("şehir ›", "cities ›"), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
          }
          1 -> {
            // City List
            if (selectedCountry.code == "TR") {
              // 81 Provinces of Turkey
              val filteredProvinces = remember(searchQuery) {
                if (searchQuery.isBlank()) TurkeyProvinces.list
                else TurkeyProvinces.list.filter {
                  it.name.matches(searchQuery) || it.districts.any { d -> d.matches(searchQuery) }
                }
              }
              LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(filteredProvinces) { province ->
                  val isSelected = province.name.equals(selectedCity, ignoreCase = true)
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                      .clickable {
                        selectedCity = province.name
                        selectedDistrict = ""
                        selectionStep = 2
                        searchQuery = ""
                      }
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                      Spacer(modifier = Modifier.width(10.dp))
                      Text(text = province.name, fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                    }
                    Text(text = "${province.districts.size} " + tx("ilçe ›", "districts ›"), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                  }
                }
              }
            } else {
              // World cities of selected country
              val filteredCities = remember(searchQuery, selectedCountry) {
                if (searchQuery.isBlank()) selectedCountry.cities
                else selectedCountry.cities.filter { it.matches(searchQuery) }
              }
              LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(filteredCities) { city ->
                  val isSelected = city.equals(selectedCity, ignoreCase = true)
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                      .clickable {
                        selectedCity = city
                        selectedDistrict = "Merkez"
                        onLocationSelected(selectedCountry.name, city, "Merkez")
                        Toast.makeText(context, "${selectedCountry.label()} / $city", Toast.LENGTH_SHORT).show()
                        onDismiss()
                      }
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                      Spacer(modifier = Modifier.width(10.dp))
                      Text(text = city, fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                    }
                    if (isSelected) {
                      Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
          2 -> {
            // District Selection for Turkey
            val currentProvinceObj = TurkeyProvinces.list.find { it.name.equals(selectedCity, ignoreCase = true) } ?: TurkeyProvinces.list.first()
            val filteredDistricts = remember(searchQuery) {
              if (searchQuery.isBlank()) currentProvinceObj.districts
              else currentProvinceObj.districts.filter { it.matches(searchQuery) }
            }
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
              items(filteredDistricts) { district ->
                val isSelected = district.equals(selectedDistrict, ignoreCase = true)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable {
                      selectedDistrict = district
                      onLocationSelected("Türkiye", selectedCity, district)
                      Toast.makeText(context, "$selectedCity / $district", Toast.LENGTH_SHORT).show()
                      onDismiss()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(text = district, fontSize = 14.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                  if (isSelected) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

/** Aramada Türkçe harf farkı gözetilmez: "sanliurfa" → "Şanlıurfa". */
private fun String.matches(query: String) = com.example.util.AutoLocation.norm(this).contains(com.example.util.AutoLocation.norm(query))

/** Ülke adı kayıtta Türkçe tutulur; İngilizce arayüzde İngilizcesi gösterilir. */
private fun WorldCountry.label() =
  if (com.example.i18n.AppLanguage.isEnglish) Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { name } else name
