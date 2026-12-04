package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RsvpStatus(val labelTr: String) {
    ATTENDING("Katılıyor"),
    DECLINED("Katılmıyor"),
    PENDING("Yanıt Bekliyor");

    companion object {
        fun fromRaw(raw: String?): RsvpStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MediaType(val labelTr: String) {
    PHOTO("Fotoğraf"),
    VIDEO("Video");

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: PHOTO
    }
}

enum class TaskPriority(val labelTr: String, val sortRank: Int) {
    HIGH("Yüksek", 0),
    MEDIUM("Orta", 1),
    LOW("Düşük", 2);

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskStatus(val labelTr: String) {
    PENDING("Yapılacak"),
    IN_PROGRESS("Devam Ediyor"),
    COMPLETED("Tamamlandı");

    companion object {
        fun fromRaw(raw: String?, fallbackCompleted: Boolean = false): TaskStatus =
            entries.firstOrNull { it.name == raw }
                ?: if (fallbackCompleted) COMPLETED else PENDING
    }
}

enum class BudgetCategory(val labelTr: String, val hintTr: String) {
    MEKAN("Mekân", "Salon, bahçe ve kira"),
    IKRAM("İkram & Catering", "Menü, pasta ve ikramlar"),
    DEKOR("Dekor & Çiçek", "Süsleme, çiçek ve ışık"),
    FOTOGRAF_VIDEO("Fotoğraf & Video", "Çekim ekibi ve albüm"),
    MUZIK("Müzik & Eğlence", "DJ, orkestra ve ses sistemi"),
    KIYAFET("Kıyafet & Güzellik", "Gelinlik, damatlık, kuaför"),
    DAVETIYE("Davetiye & Baskı", "Baskı, QR kart ve menü"),
    HEDIYE("Hediyelik & İkramlık", "Anı hediyeleri ve kutular"),
    DIGER("Diğer", "Ulaşım ve beklenmedik giderler");

    companion object {
        fun fromRaw(raw: String?): BudgetCategory =
            entries.firstOrNull { it.name == raw } ?: DIGER
    }
}

enum class ExpensePaymentStatus(val labelTr: String) {
    PENDING("Bekleyen Ödeme"),
    PAID("Ödendi");

    companion object {
        fun fromRaw(raw: String?): ExpensePaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val selectedPlan: String = "starter",
    val kvkkAiConsent: Boolean = false,
    val dataRetentionDays: Long = 365L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiPersonalizationProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val enabled: Boolean = true,
    val preferredStyleTone: String = "Romantik & Editoryal",
    val preferredBudgetTier: String = "Dengeli",
    val guestCommunicationTone: String = "Samimi ve zarif",
    val customPreferenceNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toPromptContext(): String {
        if (!enabled) return ""
        val lines = buildList {
            if (preferredStyleTone.isNotBlank()) add("Estetik ve Konsept Tarzı: ${preferredStyleTone.trim()}")
            if (preferredBudgetTier.isNotBlank()) add("Bütçe Yaklaşımı: ${preferredBudgetTier.trim()}")
            if (guestCommunicationTone.isNotBlank()) add("Misafir İletişim Üslubu: ${guestCommunicationTone.trim()}")
            if (customPreferenceNote.isNotBlank()) add("Kullanıcının Özel Tercihi: ${customPreferenceNote.trim()}")
        }
        if (lines.isEmpty()) return ""
        return "Kullanıcı AI Kişiselleştirme Tercihleri (Önerilerini buna göre uyarla):\n" +
            lines.joinToString("\n") { "- $it" }
    }
}

@Keep
@IgnoreExtraProperties
data class DavetimEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val eventType: String = "Düğün",
    val hostNames: String = "",
    val eventDate: String = "",
    val eventDateMillis: Long = 0L,
    val startTime: String = "19:00",
    val venueName: String = "",
    val address: String? = null,
    val mapsUrl: String? = null,
    val invitationMessage: String? = null,
    val contactInfo: String? = null,
    val rsvpDeadline: String? = null,
    val templateCategory: String = "Çiçekli",
    val accentColorHex: String = "#C4964C",
    val coverImageUri: String? = null,
    val fontStyleKey: String = "editorial",
    val textPlacement: String = "center",
    val eventProgram: String? = null,
    val shareToken: String = "",
    val albumOpen: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Guest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val fullName: String = "",
    val phone: String? = null,
    val rsvpStatus: String = RsvpStatus.PENDING.name,
    val partySize: Long = 1L,
    val groupTag: String? = null,
    val tableNumber: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrepTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val title: String = "",
    val description: String? = null,
    val category: String = "Genel",
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.PENDING.name,
    val completed: Boolean = false,
    val dueDateLabel: String? = null,
    val dueDateMillis: Long = 0L,
    val estimatedCostTl: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedPriority(): TaskPriority = TaskPriority.fromRaw(priority)

    fun resolvedStatus(): TaskStatus =
        if (completed) TaskStatus.COMPLETED else TaskStatus.fromRaw(status, false)

    fun isDone(): Boolean = completed || resolvedStatus() == TaskStatus.COMPLETED

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isDone() || dueDateMillis <= 0L) return false
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return dueDateMillis < cal.timeInMillis
    }
}

@Keep
@IgnoreExtraProperties
data class BudgetConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val totalBudgetTl: Long = 0L,
    val warningThresholdPercent: Long = 85L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val title: String = "",
    val category: String = BudgetCategory.MEKAN.name,
    val plannedAmountTl: Long = 0L,
    val actualAmountTl: Long = 0L,
    val paidAmountTl: Long = 0L,
    val paymentStatus: String = ExpensePaymentStatus.PENDING.name,
    val vendorName: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): BudgetCategory = BudgetCategory.fromRaw(category)
    fun resolvedPaymentStatus(): ExpensePaymentStatus = ExpensePaymentStatus.fromRaw(paymentStatus)
    fun effectiveCostTl(): Long = if (actualAmountTl > 0L) actualAmountTl else plannedAmountTl
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val guestName: String? = null,
    val guestMessage: String? = null,
    val mediaType: String = MediaType.PHOTO.name,
    val localFileUri: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String? = null,
    val aiCategory: String = "Genel",
    val blurryFlag: Boolean = false,
    val bestShotFlag: Boolean = false,
    val aiSummary: String? = null,
    val organizerApproved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val guestName: String = "",
    val noteText: String? = null,
    val localAudioPath: String = "",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPackage(
    @DocumentId val id: String = "",
    val code: String = "starter",
    val name: String = "Başlangıç",
    val summary: String = "",
    val priceLabel: String = "Ücretsiz",
    val features: List<String> = emptyList(),
    val sortOrder: Long = 0L
)

data class InvitationTemplateSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val bgHex: Long,
    val borderHex: Long,
    val accentHex: String,
    val textHex: Long,
    val badgeEmoji: String
)

object DavetimCatalog {
    val eventTypes = listOf(
        "Düğün",
        "Nişan",
        "Söz",
        "Kına gecesi",
        "Nikâh",
        "Doğum günü",
        "Çocuk doğum günü",
        "Baby shower",
        "Cinsiyet partisi",
        "Mezuniyet",
        "Bekârlığa veda",
        "Yıl dönümü",
        "Evlilik teklifi",
        "Kurumsal etkinlik",
        "Açılış",
        "Diğer özel etkinlikler"
    )

    val templates = listOf(
        InvitationTemplateSpec(
            id = "cicekli",
            name = "Çiçekli",
            subtitle = "Romantik krem & pastel çiçek çelengi",
            bgHex = 0xFFFFFBF6,
            borderHex = 0xFFD9B166,
            accentHex = "#C4964C",
            textHex = 0xFF3B261D,
            badgeEmoji = "🌸"
        ),
        InvitationTemplateSpec(
            id = "gold_luks",
            name = "Gold ve Lüks",
            subtitle = "Şampanya ışıltısı & varak çerçeve",
            bgHex = 0xFF2D1E17,
            borderHex = 0xFFE8C67D,
            accentHex = "#E8C67D",
            textHex = 0xFFFAF1E4,
            badgeEmoji = "✨"
        ),
        InvitationTemplateSpec(
            id = "klasik",
            name = "Klasik Düğün",
            subtitle = "Zamansız fildişi ve zarif serif hatlar",
            bgHex = 0xFFFAF5EE,
            borderHex = 0xFFB88C4A,
            accentHex = "#A47835",
            textHex = 0xFF38261D,
            badgeEmoji = "💍"
        ),
        InvitationTemplateSpec(
            id = "modern",
            name = "Modern Düğün",
            subtitle = "Dengeli tipografi ve sofistike tonlar",
            bgHex = 0xFFF7F4F0,
            borderHex = 0xFF6B5347,
            accentHex = "#6B5347",
            textHex = 0xFF231814,
            badgeEmoji = "🕊️"
        ),
        InvitationTemplateSpec(
            id = "minimalist",
            name = "Minimalist",
            subtitle = "Sade beyaz alan & ince altın çizgi",
            bgHex = 0xFFFFFFFF,
            borderHex = 0xFFD6C3A8,
            accentHex = "#8C6D46",
            textHex = 0xFF2B211C,
            badgeEmoji = "🤍"
        ),
        InvitationTemplateSpec(
            id = "bohem",
            name = "Bohem",
            subtitle = "Doğal toprak, tarçın ve kuru çiçek dokusu",
            bgHex = 0xFFF5ECE3,
            borderHex = 0xFFB77B5B,
            accentHex = "#B77B5B",
            textHex = 0xFF422C22,
            badgeEmoji = "🌾"
        ),
        InvitationTemplateSpec(
            id = "geleneksel",
            name = "Geleneksel & Kına",
            subtitle = "Sıcak yakut, kadife bordo ve altın motif",
            bgHex = 0xFF4A1822,
            borderHex = 0xFFE6C27A,
            accentHex = "#E6C27A",
            textHex = 0xFFFFF4EA,
            badgeEmoji = "🏮"
        ),
        InvitationTemplateSpec(
            id = "nisan",
            name = "Nişan & Söz",
            subtitle = "Pudra gül ve şampanya uyumu",
            bgHex = 0xFFFBF0EE,
            borderHex = 0xFFC98A84,
            accentHex = "#B5716B",
            textHex = 0xFF3E2623,
            badgeEmoji = "💐"
        ),
        InvitationTemplateSpec(
            id = "kutlama",
            name = "Doğum Günü & Bebek",
            subtitle = "Neşeli pastel şeftali ve krem",
            bgHex = 0xFFFFF6EE,
            borderHex = 0xFFE3A66D,
            accentHex = "#D08444",
            textHex = 0xFF3D2A1D,
            badgeEmoji = "🎉"
        ),
        InvitationTemplateSpec(
            id = "mezuniyet",
            name = "Mezuniyet",
            subtitle = "Prestijli lacivert ve altın detay",
            bgHex = 0xFF1A2538,
            borderHex = 0xFFE0BA6B,
            accentHex = "#E0BA6B",
            textHex = 0xFFF6F7FB,
            badgeEmoji = "🎓"
        )
    )

    val defaultPrepTasks = listOf(
        "Salon ve mekân rezervasyonu" to "Mekân",
        "Fotoğrafçı ve video ekibi seçimi" to "Medya",
        "Müzik, DJ veya orkestra planlaması" to "Eğlence",
        "Dijital davetiye ve QR kart gönderimi" to "Davetiye",
        "Gelinlik / damatlık ve kıyafet provası" to "Hazırlık",
        "Misafir listesi ve masa düzeni onayı" to "Misafirler",
        "Organizasyon günü akış planı" to "Program"
    )

    fun defaultPrepTasksForCategory(eventType: String): List<Pair<String, String>> = when (eventType.lowercase()) {
        "düğün", "nikâh" -> defaultPrepTasks
        "nişan", "söz" -> listOf(
            "Nişan/Söz mekânı veya ev dekorasyonu" to "Mekân",
            "Yüzük, tepsi ve çiçek aranjmanı" to "Hazırlık",
            "Fotoğraf ve video çekim ekibi" to "Medya",
            "İkramlık ve nişan pastası siparişi" to "İkram",
            "Dijital davetiye ve LCV takibi" to "Davetiye",
            "Aile oturma düzeni ve masa planı" to "Misafirler"
        )
        "kına gecesi" -> listOf(
            "Kına mekânı ve geleneksel ışıklandırma" to "Mekân",
            "Kına tepsisi, mumlar ve bindallı/kaftan" to "Hazırlık",
            "Davul şov, DJ ve oyun ekibi" to "Eğlence",
            "Misafir hediyelik çerez & kına keseleri" to "İkram",
            "Kına davetiyesi ve QR albüm paylaşımı" to "Davetiye"
        )
        "doğum günü", "çocuk doğum günü" -> listOf(
            "Parti mekânı ve tema süslemeleri" to "Mekân",
            "Özel tasarım doğum günü pastası & mumlar" to "İkram",
            "Müzik listesi / animasyon planlaması" to "Eğlence",
            "Parti davetiyesi ve LCV onayı" to "Davetiye",
            "Anı köşesi ve QR fotoğraf kartları" to "Medya"
        )
        "baby shower", "cinsiyet partisi" -> listOf(
            "Pastel balon kemeri ve masa dekoru" to "Mekân",
            "Sürpriz konsept pasta ve kurabiyeler" to "İkram",
            "Oyun kartları ve hatıra köşesi" to "Eğlence",
            "Sesli anı defteri ve QR albüm duyurusu" to "Medya",
            "Dijital davetiye gönderimi" to "Davetiye"
        )
        "mezuniyet" -> listOf(
            "Balo / yemek mekânı rezervasyonu" to "Mekân",
            "Kep, cübbe ve fotoğraf çekimi saati" to "Hazırlık",
            "Mezuniyet müzik ve sahne akışı" to "Eğlence",
            "Sınıf arkadaşlarına QR albüm bağlantısı" to "Davetiye",
            "Masa ve grup yerleşim planı" to "Misafirler"
        )
        "bekârlığa veda" -> listOf(
            "Mekân / kulüp veya villa rezervasyonu" to "Mekân",
            "Dress code ve parti aksesuarları" to "Hazırlık",
            "DJ, ışık ve sürpriz playlist" to "Eğlence",
            "Ekip içi gizli QR albüm bağlantısı" to "Medya",
            "Katılımcı listesi ve ulaşım planı" to "Misafirler"
        )
        "yıl dönümü" -> listOf(
            "Özel akşam yemeği masa rezervasyonu" to "Mekân",
            "Mum ışığı ve çiçek masa düzeni" to "Hazırlık",
            "Hatıra fotoğrafı ve müzik seçimi" to "Medya",
            "Yakın dostlara dijital davetiye gönderimi" to "Davetiye"
        )
        "evlilik teklifi" -> listOf(
            "Gün batımı terası / özel alan kurgusu" to "Mekân",
            "Yüzük, gül yaprakları ve mum dekoru" to "Hazırlık",
            "Gizli fotoğraf & video çekim koordinasyonu" to "Medya",
            "Sürpriz sonrası kutlama daveti" to "Davetiye"
        )
        "kurumsal etkinlik", "açılış" -> listOf(
            "Salon / fuaye teknik ses-görüntü kontrolü" to "Mekân",
            "Karşılama bankosu ve yaka kartı masası" to "Misafirler",
            "Konuşmacı ve kurdele kesim programı" to "Program",
            "Protokol davetiyesi ve QR medya paylaşımı" to "Davetiye",
            "Catering ve ikram akışı onayı" to "İkram",
            "Etkinlik fotoğrafçısı ve basın kiti" to "Medya"
        )
        else -> listOf(
            "Mekân seçimi ve tarih onayı" to "Mekân",
            "Dijital davetiye tasarımı ve paylaşımı" to "Davetiye",
            "Misafir listesi ve LCV takibi" to "Misafirler",
            "İkram, müzik ve akış planlaması" to "Program",
            "QR fotoğraf albümü hazırlığı" to "Medya"
        )
    }

    val defaultPackages = listOf(
        SubscriptionPackage(
            id = "starter",
            code = "starter",
            name = "ÜCRETSİZ DEMO / BAŞLANGIÇ",
            summary = "İlk davetiyenizi ücretsiz oluşturmak, LCV takibini deneyimlemek ve temel QR anı albümünü test etmek için süresiz demo ve başlangıç paketi.",
            priceLabel = "Ücretsiz • Süresiz Demo",
            features = listOf(
                "Etkinlik Limiti: 1 aktif organizasyon ve tüm temel tema taslakları",
                "Misafir & Masa: 75 kişiye kadar LCV (Katılıyor / Katılmıyor) ve masa yerleşimi",
                "QR & Paylaşım: Benzersiz davet QR kodu, WhatsApp ve kısa link paylaşımı",
                "Depolama Kotası: Albüm başına 100 medya (dosya başı maks. 100 MB) • 90 gün saklama",
                "Ek Ücret / İptal: Gizli ücret yoktur; dilediğiniz an tek dokunuşla verilerinizi silebilirsiniz"
            ),
            sortOrder = 1L
        ),
        SubscriptionPackage(
            id = "premium",
            code = "premium",
            name = "PREMIUM",
            summary = "Düğün, nişan ve özel kutlamalarda gelişmiş tema koleksiyonu, kişiye özel davetli QR kartları, toplu ZIP arşivi ve Gemini AI tasarım desteği için planlanan paket.",
            priceLabel = "Yönetim Panelinden Belirlenir",
            features = listOf(
                "Etkinlik & Misafir: 5 aktif organizasyon, sınırsız davetli ve CSV içe/dışa aktarım",
                "Kişiye Özel QR Kartlar: Her davetli için isim ve masa tanımlı indirilebilir QR davetiye kartı",
                "Depolama & Süre: Orijinal çözünürlükte 2.500 medya kotası ve 2 yıl arşiv saklama",
                "Gemini AI Stüdyo: Kota kontrollü özel kapak üretimi, sahne sınıflandırma ve harita keşfi",
                "Şeffaf Koşullar: Etkinlik bazlı tek seferlik kullanım, ek ücret yok; satın alımda 14 gün cayma hakkı planlanır"
            ),
            sortOrder = 2L
        ),
        SubscriptionPackage(
            id = "enterprise",
            code = "enterprise",
            name = "ÖZEL ORGANİZASYON",
            summary = "Söz, Nişan, Kına, Düğün gibi çoklu etkinlikleri veya kurumsal açılışları aynı hesapta yönetenler için tam kapsamlı profesyonel arşiv paketi.",
            priceLabel = "Özel Teklif / Panel",
            features = listOf(
                "Çoklu Organizasyon: Sınırsız bağımsız etkinlik (her biri ayrı QR, galeri ve masa planı)",
                "Genişletilmiş Anı Deposu: Orijinal kalitede yüksek kota, ZIP arşiv ve slayt gösterisi sunum modu",
                "Protokol & Kurumsal Tasarım: Modern Business teması, tam metin/font yerleşimi ve sesli anı defteri",
                "AI & Maliyet Kontrolü: Açık rızalı akıllı anı özeti ve kontrol edilebilir kullanım kotası",
                "Arşiv & Destek: 10 yıla kadar saklama seçeneği, sözleşmeli iade koşulları ve öncelikli destek"
            ),
            sortOrder = 3L
        )
    )
}
