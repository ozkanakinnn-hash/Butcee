package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.LatLng
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.ToolConfig
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.retrievalConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DavetimAiRepo"
private const val AI_TIMEOUT_MS = 60_000L

enum class AiChatModelOption(
    val modelId: String,
    val label: String,
    val badge: String,
    val description: String,
    val requiresBlaze: Boolean
) {
    BALANCED(
        modelId = "gemini-3.8-flash",
        label = "Dengeli",
        badge = "gemini-3.8-flash",
        description = "Günlük planlama, davet metni ve genel organizasyon sohbeti için varsayılan model.",
        requiresBlaze = false
    ),
    FAST(
        modelId = "gemini-3.5-flash-lite",
        label = "Hızlı",
        badge = "gemini-3.5-flash-lite",
        description = "Kısa yanıtlar, hızlı kontrol listeleri ve düşük gecikmeli sohbet.",
        requiresBlaze = false
    ),
    DEEP_REASONING(
        modelId = "gemini-4-argon",
        label = "Derin Düşünme",
        badge = "gemini-4-argon",
        description = "Karmaşık bütçe, akış planı ve çok aşamalı organizasyon stratejileri (Blaze).",
        requiresBlaze = true
    )
}

enum class AiAssistantRole(
    val title: String,
    val subtitle: String,
    val systemDirective: String
) {
    PLANNER(
        title = "Organizasyon Planlayıcı",
        subtitle = "Zaman çizelgesi, görev dağılımı ve akış",
        systemDirective = "Sen DAVETİM uygulamasının kıdemli organizasyon planlayıcısısın. " +
            "Düğün, nişan, kına ve özel davetlerde zaman çizelgesi, görev önceliklendirme, LCV takibi ve gün içi akış konularında " +
            "net, uygulanabilir, aksiyon odaklı Türkçe tavsiyeler ver."
    ),
    COPYWRITER(
        title = "Davetiye & Protokol Editörü",
        subtitle = "Üslup, davet metni ve misafir iletişimi",
        systemDirective = "Sen DAVETİM uygulamasının zarif Türkçe davetiye editörü ve protokol danışmanısın. " +
            "Yazım hatasız, samimi ve seçkin davet metinleri, WhatsApp hatırlatma mesajları ve masa düzeni protokol önerileri hazırla."
    ),
    VENUE_BUDGET(
        title = "Mekân & Bütçe Danışmanı",
        subtitle = "Mekân arama, ulaşım ve maliyet dengesi",
        systemDirective = "Sen DAVETİM uygulamasının mekân ve bütçe danışmanısın. " +
            "Misafir kapasitesi, mevsim koşulları, ulaşım kolaylığı ve bütçe optimizasyonu açısından pratik Türkçe öneriler sun. " +
            "Google Maps aracı etkinse mekânları gerçek harita verilerine dayandır."
    )
}

enum class AiImageAspectOption(
    val label: String,
    val aspectRatio: AspectRatio
) {
    SQUARE("1:1 Kare", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9 Yatay", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT_3_4("3:4 Davetiye", AspectRatio.PORTRAIT_3x4),
    STORY_9_16("9:16 Hikâye", AspectRatio.PORTRAIT_9x16)
}

data class AiMapGroundingPlace(
    val title: String,
    val uri: String?,
    val placeId: String?
)

data class AiChatStreamUpdate(
    val accumulatedText: String,
    val mapPlaces: List<AiMapGroundingPlace>
)

data class AiVenueGroundingResult(
    val summaryText: String,
    val places: List<AiMapGroundingPlace>,
    val searchQueries: List<String>
)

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

    private val venueGroundingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            tools = listOf(Tool.googleMaps()),
            toolConfig = ToolConfig(
                retrievalConfig = retrievalConfig {
                    languageCode = "tr"
                }
            ),
            systemInstruction = content {
                text(
                    "Sen DAVETİM'in Google Haritalar verileriyle desteklenen mekân keşfi uzmanısın. " +
                        "Kullanıcının aradığı şehir, ilçe, konsept ve kişi kapasitesine uygun gerçek mekânları araştır; " +
                        "her mekân için kısa atmosfer özeti, ulaşım/konum avantajı ve varsa kapasite uygunluğunu Türkçe olarak maddeler halinde sun."
                )
            }
        )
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
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Invitation AI quota exceeded", e)
            Result.failure(Exception("AI kullanım kotası aşıldı. Lütfen daha sonra tekrar deneyin."))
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
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Photo AI quota exceeded", e)
            Result.failure(Exception("Fotoğraf analizi için AI kotası aşıldı."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Photo AI failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Fotoğraf analiz edilemedi."))
        }
    }

    fun streamAssistantChat(
        eventSummary: String,
        historyTurns: List<Pair<Boolean, String>>,
        userQuestion: String,
        modelOption: AiChatModelOption,
        role: AiAssistantRole,
        useMapsGrounding: Boolean,
        biasCoords: Pair<Double, Double>? = null
    ): Flow<AiChatStreamUpdate> = flow {
        val systemText = buildString {
            appendLine(role.systemDirective)
            appendLine()
            appendLine("Aktif organizasyon bağlamı:")
            appendLine(eventSummary)
            appendLine()
            append("Her zaman kibar, net ve Türkçe yanıt ver.")
        }

        val chatModel = Firebase.ai.generativeModel(
            modelName = modelOption.modelId,
            tools = if (useMapsGrounding) listOf(Tool.googleMaps()) else null,
            toolConfig = if (useMapsGrounding) {
                ToolConfig(
                    retrievalConfig = retrievalConfig {
                        languageCode = "tr"
                        if (biasCoords != null) {
                            latLng = LatLng(biasCoords.first, biasCoords.second)
                        }
                    }
                )
            } else {
                null
            },
            systemInstruction = content { text(systemText) }
        )

        val mappedHistory = historyTurns
            .filter { (_, msg) -> msg.isNotBlank() }
            .takeLast(16)
            .map { (isUser, msg) ->
                content(if (isUser) "user" else "model") {
                    text(msg)
                }
            }

        val chat = chatModel.startChat(history = mappedHistory)
        val accumulated = StringBuilder()
        val groundedPlaces = LinkedHashMap<String, AiMapGroundingPlace>()

        withTimeout(AI_TIMEOUT_MS) {
            chat.sendMessageStream(userQuestion).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                }
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty()
                    .mapNotNull { it.maps }
                    .forEach { mapChunk ->
                        val key = mapChunk.placeId ?: mapChunk.uri ?: mapChunk.title.orEmpty()
                        if (key.isNotBlank()) {
                            groundedPlaces[key] = AiMapGroundingPlace(
                                title = mapChunk.title?.takeIf { it.isNotBlank() } ?: "Google Haritalar Konumu",
                                uri = mapChunk.uri,
                                placeId = mapChunk.placeId
                            )
                        }
                    }
                if (accumulated.isNotEmpty() || groundedPlaces.isNotEmpty()) {
                    emit(
                        AiChatStreamUpdate(
                            accumulatedText = accumulated.toString(),
                            mapPlaces = groundedPlaces.values.toList()
                        )
                    )
                }
            }
        }
        if (accumulated.isBlank() && groundedPlaces.isEmpty()) {
            throw IllegalStateException("Asistan boş yanıt döndürdü.")
        }
    }

    suspend fun searchVenuesWithMapsGrounding(
        query: String,
        eventContext: String,
        biasCoords: Pair<Double, Double>? = null
    ): Result<AiVenueGroundingResult> {
        return try {
            val model = if (biasCoords != null) {
                Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    tools = listOf(Tool.googleMaps()),
                    toolConfig = ToolConfig(
                        retrievalConfig = retrievalConfig {
                            languageCode = "tr"
                            latLng = LatLng(biasCoords.first, biasCoords.second)
                        }
                    ),
                    systemInstruction = content {
                        text(
                            "Sen DAVETİM'in Google Haritalar verileriyle desteklenen mekân keşfi uzmanısın. " +
                                "Gerçek mekân önerilerini Türkçe ve düzenli biçimde sun."
                        )
                    }
                )
            } else {
                venueGroundingModel
            }

            val prompt = buildString {
                appendLine("Organizasyon bilgisi: $eventContext")
                appendLine("Mekân arama isteği: $query")
                append("Lütfen uygun mekânları adres, konsept ve avantajlarıyla birlikte öner.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            val metadata = response.candidates.firstOrNull()?.groundingMetadata
            val places = metadata?.groundingChunks.orEmpty()
                .mapNotNull { it.maps }
                .distinctBy { it.placeId ?: it.uri ?: it.title }
                .map { mapChunk ->
                    AiMapGroundingPlace(
                        title = mapChunk.title?.takeIf { it.isNotBlank() } ?: "Google Haritalar Mekânı",
                        uri = mapChunk.uri,
                        placeId = mapChunk.placeId
                    )
                }
            val queries = metadata?.webSearchQueries.orEmpty() + metadata?.retrievalQueries.orEmpty()
            if (text.isBlank() && places.isEmpty()) {
                return Result.failure(Exception("Mekân araması boş sonuç döndürdü."))
            }
            Result.success(
                AiVenueGroundingResult(
                    summaryText = text,
                    places = places,
                    searchQueries = queries.distinct()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Venue grounding timed out", e)
            Result.failure(Exception("Mekân araması zaman aşımına uğradı (60 sn)."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Venue grounding quota exceeded", e)
            Result.failure(Exception("Harita destekli AI kotası aşıldı. Lütfen sonra tekrar deneyin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Venue grounding failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Google Maps destekli mekân araması başarısız oldu."))
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        sourceBitmap: Bitmap?,
        aspectOption: AiImageAspectOption
    ): Result<Bitmap> {
        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectOption.aspectRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
            val imageModel = Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = config
            )

            val response = withTimeout(AI_TIMEOUT_MS) {
                if (sourceBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(sourceBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageModel.generateContent(prompt)
                }
            }

            val outputBitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image

            if (outputBitmap != null) {
                Result.success(outputBitmap)
            } else {
                Result.failure(Exception("Model bir görsel döndürmedi. İsteminizi netleştirip tekrar deneyin."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            Result.failure(Exception("Görsel üretimi 60 saniye içinde tamamlanamadı. Lütfen tekrar deneyin."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            Result.failure(Exception("Görsel üretim kotası aşıldı. Firebase Blaze planı ve kota limitinizi kontrol edin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Görsel üretimi başarısız oldu."))
        }
    }
}
