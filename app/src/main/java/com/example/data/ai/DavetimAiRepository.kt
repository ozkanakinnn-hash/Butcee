package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DavetimAiRepo"
private const val AI_TIMEOUT_MS = 60_000L

data class AiInvitationDesignResult(
    val invitationMessage: String,
    val recommendedTemplate: String,
    val accentColorHex: String,
    val colorPaletteNote: String,
    val grammarAndStyleTip: String
)

data class AiPhotoAnalysisResult(
    val category: String,
    val blurry: Boolean,
    val bestShot: Boolean,
    val summary: String
)

class DavetimAiRepository {

    private val invitationSchema = Schema.obj(
        properties = mapOf(
            "invitationMessage" to Schema.string("Zarif, akıcı ve hatasız Türkçe davetiye metni."),
            "recommendedTemplate" to Schema.enumeration(
                values = listOf(
                    "Çiçekli",
                    "Gold ve Lüks",
                    "Klasik Düğün",
                    "Modern Düğün",
                    "Minimalist",
                    "Bohem",
                    "Geleneksel & Kına",
                    "Nişan & Söz",
                    "Doğum Günü & Bebek",
                    "Mezuniyet"
                ),
                description = "Organizasyona en uygun davetiye şablon kategorisi"
            ),
            "accentColorHex" to Schema.string("Önerilen ana vurgu rengi HEX kodu, örn. #C4964C"),
            "colorPaletteNote" to Schema.string("Renk uyumu ve tasarım önerisi açıklaması"),
            "grammarAndStyleTip" to Schema.string("Yazım ve üslup iyileştirme notu")
        )
    )

    private val photoAnalysisSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = listOf("Dans", "Eğlence", "Pasta", "Aile", "Arkadaşlar", "Tören", "Genel"),
                description = "Fotoğrafın etkinlik kategorisi (kişi kimliklendirmesi yapmadan)"
            ),
            "blurry" to Schema.boolean("Fotoğraf bulanık veya düşük netlikte ise true"),
            "bestShot" to Schema.boolean("Işık, kadraj ve atmosfer açısından öne çıkan kare ise true"),
            "summary" to Schema.string("Kısa, gizlilik dostu Türkçe fotoğraf özeti (maks 140 karakter)")
        )
    )

    private val invitationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = invitationSchema
            }
        )
    }

    private val photoAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = photoAnalysisSchema
            }
        )
    }

    private val assistantModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    suspend fun designInvitation(userPrompt: String, eventContext: String): Result<AiInvitationDesignResult> {
        return try {
            val fullPrompt = """
                Sen DAVETİM platformunun zarif, deneyimli Türkçe davetiye tasarımcısı ve editörüsün.
                Kullanıcının isteğini ve varsa organizasyon bilgilerini dikkate alarak:
                1. Yazım hatasız, samimi ve estetik bir Türkçe davetiye metni yaz.
                2. En uygun şablonu seç.
                3. Krem, beyaz, şampanya, altın ve pastel tonlarla uyumlu bir vurgu HEX rengi öner.
                Organizasyon Bağlamı: $eventContext
                Kullanıcı İsteği: $userPrompt
            """.trimIndent()

            val response = withTimeout(AI_TIMEOUT_MS) {
                invitationModel.generateContent(fullPrompt)
            }
            val rawJson = response.text ?: error("Yapay zekâ boş yanıt döndürdü.")
            val json = JSONObject(rawJson)
            Result.success(
                AiInvitationDesignResult(
                    invitationMessage = json.optString("invitationMessage", ""),
                    recommendedTemplate = json.optString("recommendedTemplate", "Çiçekli"),
                    accentColorHex = json.optString("accentColorHex", "#C4964C"),
                    colorPaletteNote = json.optString("colorPaletteNote", ""),
                    grammarAndStyleTip = json.optString("grammarAndStyleTip", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Invitation AI timed out", e)
            Result.failure(Exception("İstek zaman aşımına uğradı (60 sn). Lütfen tekrar deneyin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Invitation AI failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI davetiye tasarımı oluşturulamadı."))
        }
    }

    suspend fun analyzeMemoryPhoto(bitmap: Bitmap): Result<AiPhotoAnalysisResult> {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                photoAnalysisModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Bu etkinlik fotoğrafını analiz et. Yüz tanıma veya kişi kimliklendirmesi YAPMA. " +
                                "Sadece sahne kategorisini (Dans, Eğlence, Pasta, Aile, Arkadaşlar, Tören, Genel), " +
                                "bulanıklık durumunu, en iyi kare adaylığını ve kısa Türkçe atmosfer özetini belirle."
                        )
                    }
                )
            }
            val rawJson = response.text ?: error("Fotoğraf analiz yanıtı boş.")
            val json = JSONObject(rawJson)
            Result.success(
                AiPhotoAnalysisResult(
                    category = json.optString("category", "Genel"),
                    blurry = json.optBoolean("blurry", false),
                    bestShot = json.optBoolean("bestShot", false),
                    summary = json.optString("summary", "Etkinlik anısı")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Photo AI timed out", e)
            Result.failure(Exception("Fotoğraf analizi zaman aşımına uğradı."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Photo AI failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Fotoğraf analiz edilemedi."))
        }
    }

    fun streamAssistantReply(eventSummary: String, userQuestion: String): Flow<String> = flow {
        val prompt = """
            Sen DAVETİM uygulamasının akıllı organizasyon asistanısın.
            Organizatöre her zaman Türkçe, net, moral verici ve aksiyon odaklı öneriler sun.
            Mevcut organizasyon verileri:
            $eventSummary

            Kullanıcının sorusu: $userQuestion
        """.trimIndent()

        val accumulated = StringBuilder()
        withTimeout(AI_TIMEOUT_MS) {
            assistantModel.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Asistan boş yanıt döndürdü.")
        }
    }
}
