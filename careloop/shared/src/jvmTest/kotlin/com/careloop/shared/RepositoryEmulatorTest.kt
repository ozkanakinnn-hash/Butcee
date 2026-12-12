package com.careloop.shared

import com.careloop.shared.data.CareLoopHealthRepository
import com.careloop.shared.data.CareLoopUserFamilyRepository
import com.careloop.shared.model.DoseStatus
import com.careloop.shared.model.Medication
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebasePlatform
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Ortak veri katmanını gerçek Firestore + Auth emülatörüne (güvenlik kuralları açık) karşı çalıştırır:
 * kayıt → ilk kurulum → ilaç ekleme → doz alma → stok düşmesi ve geçmiş kaydı.
 * Emülatör yoksa atlanır.
 */
class RepositoryEmulatorTest {
    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
    @Test
    fun onboardingMedicationAndDoseFlow() = runBlocking {
        Dispatchers.setMain(newSingleThreadContext("main"))
        val fsHost = System.getenv("FIRESTORE_EMULATOR_HOST") ?: return@runBlocking println("Emülatör yok, atlandı")
        val authHost = System.getenv("FIREBASE_AUTH_EMULATOR_HOST") ?: "127.0.0.1:9099"
        FirebasePlatform.initializeFirebasePlatform(object : FirebasePlatform() {
            val storage = mutableMapOf<String, String>()
            override fun store(key: String, value: String) { storage[key] = value }
            override fun retrieve(key: String) = storage[key]
            override fun clear(key: String) { storage.remove(key) }
            override fun log(msg: String) {}
        })
        val app = FirebaseApp.initializeApp(
            android.app.Application(),
            FirebaseOptions.Builder().setProjectId("demo-careloop").setApplicationId("1:1:ios:1").setApiKey("demo-key").build()
        )
        val db = FirebaseFirestore.getInstance(app)
        db.useEmulator(fsHost.substringBefore(':'), fsHost.substringAfter(':').toInt())
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator(authHost.substringBefore(':'), authHost.substringAfter(':').toInt())
        auth.createUserWithEmailAndPassword("ios-test-${System.nanoTime()}@example.com", "secret123").await()
        val uid = assertNotNull(auth.currentUser?.uid)

        withTimeout(60_000) {
            val users = CareLoopUserFamilyRepository(db, auth)
            val health = CareLoopHealthRepository(db, auth)
            users.completeOnboarding("Ayşe", "1950-01-01", "", "Aile", "standard", "tr", true, "system").getOrThrow()
            val patient = users.observePatientProfiles(uid).first { it.isNotEmpty() }.first()
            assertTrue(patient.id.isNotBlank(), "@DocumentId dolmadı")
            assertEquals(uid, patient.ownerUid)

            val medId = health.saveMedication(
                patient,
                Medication(name = "Test İlaç", dosage = "5 mg", scheduledTimes = listOf("08:00"), stockQuantity = 10, startDate = "2026-12-01")
            ).getOrThrow()
            val med = health.observeMedications(patient.id, uid).first { list -> list.any { it.id == medId } }.first { it.id == medId }
            assertEquals(10L, med.stockQuantity.toLong())

            val out = health.recordDoseAction(patient, med, "2026-12-12", "08:00", 1_797_062_400_000L, DoseStatus.TAKEN).getOrThrow()
            assertEquals(9L, out.finalStock)
            val after = health.observeMedications(patient.id, uid).first { list -> list.any { it.id == medId && it.stockQuantity.toLong() == 9L } }
            assertNotNull(after.first { it.id == medId }.createdAt, "@ServerTimestamp/createdAt okunamadı")
            val history = withTimeout(20_000) { health.observeStockHistory(patient.id, uid).first { list -> list.any { it.reason == "dose_taken" } } }
            assertTrue(history.any { it.reason == "initial" }, "ilk stok kaydı yok: ${history.map { it.reason }}")
        }
    }
}
