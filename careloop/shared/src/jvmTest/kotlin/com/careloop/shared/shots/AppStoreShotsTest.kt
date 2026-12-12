package com.careloop.shared.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.careloop.shared.data.*
import com.careloop.shared.i18n.*
import com.careloop.shared.model.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.components.CareLoopTab
import com.careloop.shared.ui.viewmodel.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/** Mağaza görselleri: SHOTS_OUT verilmezse çalışmaz. 1320×2868 (6,9" iPhone). */
class AppStoreShotsTest {
    @Test
    fun capture() {
        val out = System.getenv("SHOTS_OUT") ?: return
        val lang = System.getenv("SHOTS_LANG") ?: "tr"
        File(out).mkdirs()
        val strings = runBlocking { LocalizationManager.loadStrings(lang) }
        val ctx = Context()
        val prefs = AuthPreferencesRepository(ctx)
        val vm = GuestCareLoopViewModel(prefs, { "" })
        vm.completeOnboarding("Ayşe Yılmaz", "1956-04-12", "", "Yılmaz Ailesi", "STANDARD", lang, false, "light")
        val patient = (vm.uiState.value as UiState.Success).data.activePatient!!
        val meds = listOf(
            Medication(name = "Metformin", dosage = "500", medType = "tablet", colorToken = "teal",
                scheduledTimes = listOf("08:00", "20:00"), stockQuantity = 42, instructions = "Yemekle birlikte"),
            Medication(name = "Ramipril", dosage = "5", medType = "tablet", shapeType = "pill_round", colorToken = "coral",
                scheduledTimes = listOf("09:00"), stockQuantity = 4, lowStockThreshold = 5),
            Medication(name = "D Vitamini", dosage = "1000", dosageUnit = "IU", medType = "capsule", colorToken = "amber",
                scheduledTimes = listOf("13:00"), stockQuantity = 25),
            Medication(name = "Atorvastatin", dosage = "20", medType = "tablet", colorToken = "lavender",
                scheduledTimes = listOf("21:30"), stockQuantity = 18)
        )
        meds.forEach { vm.saveMedication(ctx, patient, it.copy(patientId = patient.id)) }
        val saved = (vm.uiState.value as UiState.Success).data.medications
        saved.firstOrNull { it.name == "Metformin" }?.let {
            vm.recordDoseStatus(ctx, patient, it, "08:00", 0, DoseStatus.TAKEN, null, strings, 0, null)
        }
        saved.firstOrNull { it.name == "Ramipril" }?.let {
            vm.recordDoseStatus(ctx, patient, it, "09:00", 0, DoseStatus.TAKEN, null, strings, 0, null)
        }
        val now = System.currentTimeMillis(); val day = 86_400_000L
        listOf(128.0 to 82.0, 134.0 to 85.0, 126.0 to 80.0, 131.0 to 84.0, 124.0 to 79.0, 129.0 to 83.0, 122.0 to 78.0)
            .forEachIndexed { i, (s, d) ->
                vm.addVital(patient, "blood_pressure", s, d, "mmHg", "Manual", "", false, strings, now - (6 - i) * day)
            }
        listOf(112.0, 106.0, 118.0, 101.0, 109.0).forEachIndexed { i, g ->
            vm.addVital(patient, "blood_sugar", g, null, "mg/dL", "Manual", "", false, strings, now - (4 - i) * day)
        }
        vm.saveAppointment(ctx, patient, Appointment(patientId = patient.id, doctorName = "Dr. Selin Kaya",
            clinicName = "Kardiyoloji Polikliniği", specialty = "Kardiyoloji", appointmentEpochMs = now + 3 * day))
        vm.updateRoutine(patient, 1250, 25, false, "", null)

        val owner = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
        val tabs = (System.getenv("SHOTS_TABS") ?: "TODAY,MEDICATIONS,HEALTH,FAMILY,SETTINGS").split(",").map { CareLoopTab.valueOf(it.trim()) }
        tabs.forEachIndexed { idx, tab ->
            val scene = ImageComposeScene(1320, 2868, Density(3f)) {
                CompositionLocalProvider(LocalStrings provides strings, LocalViewModelStoreOwner provides owner) {
                    val ui by vm.uiState.collectAsState()
                    val data = (ui as UiState.Success).data
                    CareLoopTheme(themeMode = "light") {
                        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            Box(Modifier.fillMaxWidth().height(54.dp).padding(start = 40.dp), contentAlignment = Alignment.CenterStart) {
                                Text("9:41", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground)
                            }
                            Box(Modifier.weight(1f)) {
                                MainCareLoopScaffold(
                                    state = data, currentUid = GuestCareLoopViewModel.GUEST_UID,
                                    userDisplayName = "Ayşe Yılmaz", userEmail = "", hasChildPin = false,
                                    uiMode = UiMode.STANDARD, themeMode = "light", use24Hour = true, tempUnit = "C",
                                    glucoseUnit = "mg/dL", weightUnit = "kg", followDeviceLocale = false,
                                    aiConsentAccepted = true, onAcceptAiConsent = {}, snackbarHostState = remember { SnackbarHostState() },
                                    initialDeepLink = null, vm = vm, onSignOut = {}, initialTab = tab
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
            var t = 0L
            repeat(40) { t += 100_000_000L; scene.render(t) }
            val img = scene.render(t)
            File(out, "${lang}_%02d_${tab.name.lowercase()}.png".format(idx + 1)).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            scene.close()
        }
    }
}
