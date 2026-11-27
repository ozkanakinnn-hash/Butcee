package com.example.util

import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class TimelineMilestoneDraft(
    val title: String,
    val category: String,
    val description: String,
    val priority: TaskPriority,
    val daysBeforeEvent: Int,
    val dueDateMillis: Long,
    val dueDateLabel: String,
    val relativeTimingLabel: String,
    val isAlreadyPast: Boolean
)

data class TimelineConflictSummary(
    val overdueTasks: List<PrepTask>,
    val afterEventTasks: List<PrepTask>,
    val congestedDays: List<Pair<String, List<PrepTask>>>
) {
    val hasConflicts: Boolean
        get() = overdueTasks.isNotEmpty() || afterEventTasks.isNotEmpty() || congestedDays.isNotEmpty()
}

data class ShiftedTaskUpdate(
    val task: PrepTask,
    val newDueDateMillis: Long,
    val newDueDateLabel: String
)

data class TimelineDateShiftPlan(
    val deltaDays: Long,
    val updates: List<ShiftedTaskUpdate>,
    val preservedCompletedCount: Int,
    val unscheduledActiveCount: Int
)

data class CuratedConceptSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val suitableCategories: List<String>,
    val paletteHexes: List<String>,
    val primaryAccentHex: String,
    val templateCategory: String,
    val coverUriKey: String,
    val fontStyleKey: String,
    val tableLinenStyle: String,
    val floralArrangement: String,
    val lightingMood: String,
    val invitationPaperTip: String,
    val photoBackdropIdea: String
)

data class SeatingAssignmentProposal(
    val guest: Guest,
    val previousTableNumber: String?,
    val proposedTableNumber: String,
    val proposedTableLabel: String,
    val reason: String
)

data class SmartSeatingPlanResult(
    val assignments: List<SeatingAssignmentProposal>,
    val projectedTableOccupied: Map<String, Int>,
    val unassignedOverflow: List<Guest>,
    val summaryNotes: List<String>
) {
    val totalAssignedHeads: Int
        get() = assignments.sumOf { it.guest.partySize.toInt() }
}

object Stage3PlanningEngines {

    private const val DAY_MS = 86_400_000L
    private val trLocale = Locale("tr", "TR")

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun formatDateTr(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd MMM yyyy", trLocale).format(Date(millis))
    }

    fun formatMonthYearTr(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", trLocale).format(cal.time)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(trLocale) else it.toString() }
    }

    // --- 1. REVERSE TIMELINE ENGINE ---

    fun generateReverseMilestones(
        event: DavetimEvent,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TimelineMilestoneDraft> {
        val todayStart = startOfDayMillis(nowMillis)
        val anchorEventDay = if (event.eventDateMillis > 0L) {
            startOfDayMillis(event.eventDateMillis)
        } else {
            todayStart + 30L * DAY_MS
        }

        data class RawMilestone(
            val daysBefore: Int,
            val title: String,
            val category: String,
            val priority: TaskPriority,
            val description: String
        )

        val templates: List<RawMilestone> = when (event.eventType.lowercase(trLocale)) {
            "düğün", "nikâh" -> listOf(
                RawMilestone(120, "Mekân ve tarih sözleşmesini kesinleştir", "Mekân", TaskPriority.HIGH, "Salon kapasitesi, yağmur B planı ve kapora şartlarını yazılı netleştir."),
                RawMilestone(90, "Fotoğraf, video ve müzik ekibini ayırt", "Medya", TaskPriority.HIGH, "Çekim saatleri ve canlı müzik/DJ ses kurulumunu rezerve et."),
                RawMilestone(60, "Gelinlik, damatlık ve kuaför provasını planla", "Hazırlık", TaskPriority.HIGH, "İlk prova tarihini takvime işle."),
                RawMilestone(45, "Menü tadımı ve pasta konseptini onayla", "İkram", TaskPriority.MEDIUM, "Özel beslenme tercihlerini ve ikram saatlerini belirle."),
                RawMilestone(30, "Dijital davetiye, QR kart ve LCV linkini paylaş", "Davetiye", TaskPriority.HIGH, "Misafir listesine LCV son tarihini hatırlatarak gönder."),
                RawMilestone(14, "Kesin kişi sayısını ve oturma planını kilitle", "Misafirler", TaskPriority.HIGH, "Katılımı kesinleşen misafirleri masalara yerleştir ve mekâna bildir."),
                RawMilestone(7, "Tedarikçi saatlerini ve gün içi akışı teyit et", "Program", TaskPriority.MEDIUM, "Mekân, fotoğrafçı ve ses ekibiyle giriş saatlerini doğrula."),
                RawMilestone(1, "Son hazırlık çantası ve ödemeleri kontrol et", "Hazırlık", TaskPriority.HIGH, "Yüzük, davetiye kartı ve gün içi iletişim listesini hazırla."),
                RawMilestone(0, "Büyük Gün • Akış koordinasyonu ve QR albüm açılışı", "Program", TaskPriority.HIGH, "Karşılama alanında QR kartlarının görünür olduğundan emin ol.")
            )
            "nişan", "söz" -> listOf(
                RawMilestone(60, "Mekân veya ev süsleme düzenini belirle", "Mekân", TaskPriority.HIGH, "Oturma düzeni ve fotoğraf köşesi alanını seç."),
                RawMilestone(30, "Yüzük, tepsi, makas ve çiçek aranjmanını sipariş et", "Dekor", TaskPriority.HIGH, "Konsept renklerine uygun çiçek ve kurdele detaylarını tamamla."),
                RawMilestone(21, "Dijital davetiyeyi gönder ve LCV takibini başlat", "Davetiye", TaskPriority.HIGH, "Aile ve yakın dostlara tarih/saat bilgisini ilet."),
                RawMilestone(14, "Nişan pastası ve ikramlık sayısını kesinleştir", "İkram", TaskPriority.MEDIUM, "Katılımcı sayısına göre ikram porsiyonlarını ayarla."),
                RawMilestone(5, "Fotoğrafçı çekim akışını ve aile pozlarını planla", "Medya", TaskPriority.MEDIUM, "Yüzük takma ve kurdele kesim anı konumunu belirle."),
                RawMilestone(1, "Kıyafet, yüzük kutusu ve hediyelikleri hazırla", "Hazırlık", TaskPriority.HIGH, "Tören masası malzemelerini bir gün önceden bir araya getir."),
                RawMilestone(0, "Tören Günü • Karşılama ve yüzük merasimi", "Program", TaskPriority.HIGH, "Aile karşılama ve ikram saatlerini keyifle yönet.")
            )
            "kına gecesi" -> listOf(
                RawMilestone(60, "Kına mekânı ve geleneksel sahne düzenini ayırt", "Mekân", TaskPriority.HIGH, "Taht alanı, ışık ve ses sistemi anlaşmasını yap."),
                RawMilestone(30, "Bindallı/kaftan, kına tepsisi ve mumları hazırla", "Hazırlık", TaskPriority.HIGH, "Aksesuar ve nedime detaylarını eksiksiz topla."),
                RawMilestone(21, "Kına davetiyesini ve QR anı kartını paylaş", "Davetiye", TaskPriority.HIGH, "Katılım yanıtlarını erken toplayarak hediyelik adedini belirle."),
                RawMilestone(14, "Davul şov, DJ ve oyun ekibiyle müzik listesini seç", "Eğlence", TaskPriority.MEDIUM, "Giriş, kına yakma ve eğlence şarkılarını sırala."),
                RawMilestone(7, "Çerez keseleri ve kına hediyeliklerini paketle", "İkram", TaskPriority.MEDIUM, "Kesin davetli sayısına göre +%10 yedek hazırla."),
                RawMilestone(0, "Kına Gecesi • Giriş ve kına yakma akışı", "Program", TaskPriority.HIGH, "Nedimeler ve müzik ekibiyle son işareti paylaş.")
            )
            "doğum günü", "çocuk doğum günü" -> listOf(
                RawMilestone(30, "Parti mekânını ve tema konseptini netleştir", "Mekân", TaskPriority.HIGH, "Mekân rezervasyonunu ve masa süsleme temasını belirle."),
                RawMilestone(21, "Davetiyeleri gönder ve LCV yanıtlarını topla", "Davetiye", TaskPriority.HIGH, "Çocuk veya yetişkin katılımcı sayısını netleştir."),
                RawMilestone(10, "Özel tasarım pasta, mumlar ve ikramları sipariş et", "İkram", TaskPriority.HIGH, "Alerjen notlarını göz önünde bulundur."),
                RawMilestone(5, "Müzik listesi, balon ve fotoğraf köşesini hazırla", "Eğlence", TaskPriority.MEDIUM, "Masa QR anı kartlarını yazdır veya paylaş."),
                RawMilestone(1, "Parti malzemeleri ve hediye keselerini toparla", "Hazırlık", TaskPriority.MEDIUM, "Pasta bıçağı, kibrit/çakmak ve süsleri çantaya koy."),
                RawMilestone(0, "Kutlama Günü • Karşılama ve pasta kesimi", "Program", TaskPriority.HIGH, "Misafirlerden QR albümle bolca anı toplamasını iste.")
            )
            "baby shower", "cinsiyet partisi" -> listOf(
                RawMilestone(30, "Mekân, pastel dekor ve balon kemerini planla", "Dekor", TaskPriority.HIGH, "Cinsiyet sürprizi veya tema renklerini belirle."),
                RawMilestone(21, "Dijital davetiyeyi ve sesli anı defteri linkini paylaş", "Davetiye", TaskPriority.HIGH, "Misafirlerden erken LCV dönüşü iste."),
                RawMilestone(10, "Konsept pasta, kurabiyeler ve ikramlıkları onayla", "İkram", TaskPriority.HIGH, "Sürpriz iç dolgu/renk bilgisini pastacıya gizli ilet."),
                RawMilestone(3, "Oyun kartları ve hatıra köşesini hazırla", "Eğlence", TaskPriority.MEDIUM, "Bebek dilek kartlarını ve kalemleri düzenle."),
                RawMilestone(0, "Kutlama Günü • Sürpriz anı ve tebrikler", "Program", TaskPriority.HIGH, "Sesli anı defterine misafir mesajları kaydet.")
            )
            "mezuniyet" -> listOf(
                RawMilestone(45, "Balo/yemek mekânını ve masa düzenini ayarla", "Mekân", TaskPriority.HIGH, "Grup masalarını okul/bölüm arkadaşlarına göre planla."),
                RawMilestone(21, "Dijital davetiyeyi ve katılımcı formunu paylaş", "Davetiye", TaskPriority.HIGH, "Aile ve arkadaş katılım sayılarını topla."),
                RawMilestone(10, "Kep, cübbe ve fotoğraf çekimi saatlerini sabitle", "Hazırlık", TaskPriority.MEDIUM, "Gün batımı dış çekim saatini takvime ekle."),
                RawMilestone(3, "Müzik akışı ve masa yerleşimini kesinleştir", "Misafirler", TaskPriority.MEDIUM, "Son LCV listesini mekâna ilet."),
                RawMilestone(0, "Mezuniyet Günü • Tören ve kutlama balosu", "Program", TaskPriority.HIGH, "QR kod ile sınıf arkadaşlarının tüm karelerini tek albümde topla.")
            )
            "kurumsal etkinlik", "açılış" -> listOf(
                RawMilestone(45, "Salon, fuaye ve teknik ses-görüntü sözleşmesini yap", "Mekân", TaskPriority.HIGH, "Projeksiyon, mikrofon ve sahne ışıklarını kontrol listesine ekle."),
                RawMilestone(21, "Protokol ve davetli listesine resmi davetiye gönder", "Davetiye", TaskPriority.HIGH, "VIP konukların katılım onayını erken al."),
                RawMilestone(14, "Konuşmacı programı ve catering akışını onayla", "Program", TaskPriority.HIGH, "Kahve molası ve yemek servis saatlerini sabitle."),
                RawMilestone(3, "Yaka kartları, karşılama bankosu ve masa planını hazırla", "Misafirler", TaskPriority.MEDIUM, "Karşılama ekibine son listeyi paylaş."),
                RawMilestone(1, "Teknik ses/sunum provasını tamamla", "Hazırlık", TaskPriority.HIGH, "Yedek sunum dosyasını ve kablo bağlantılarını test et."),
                RawMilestone(0, "Etkinlik Günü • Kapı açılışı ve akış yönetimi", "Program", TaskPriority.HIGH, "Basın kiti ve QR medya köşesini yayına al.")
            )
            else -> listOf(
                RawMilestone(45, "Mekân ve tarih kesinleştirmesi", "Mekân", TaskPriority.HIGH, "Tarih, saat ve mekân kapasitesini yazılı teyit et."),
                RawMilestone(21, "Dijital davetiye tasarımı ve gönderimi", "Davetiye", TaskPriority.HIGH, "Tüm davetlilere QR kodlu davetiyeyi ilet."),
                RawMilestone(14, "İkram, dekorasyon ve müzik planlaması", "İkram", TaskPriority.MEDIUM, "Tedarikçilerle menü ve sahne düzenini netleştir."),
                RawMilestone(7, "LCV takibi ve masa/oturma planı onayı", "Misafirler", TaskPriority.HIGH, "Yanıt vermeyen misafirlere nazik hatırlatma gönder."),
                RawMilestone(1, "Son gün kontrolü ve iletişim akışı", "Hazırlık", TaskPriority.MEDIUM, "Etkinlik günü sorumlularıyla saat planını paylaş."),
                RawMilestone(0, "Etkinlik Günü • Anı albümü ve kutlama", "Program", TaskPriority.HIGH, "Misafirlerden QR albüme fotoğraf eklemelerini rica et.")
            )
        }

        return templates.map { raw ->
            val targetMillis = anchorEventDay - (raw.daysBefore.toLong() * DAY_MS)
            val isPast = targetMillis < todayStart
            val relativeLabel = when (raw.daysBefore) {
                0 -> "Etkinlik Günü"
                1 -> "1 Gün Önce"
                in 2..13 -> "${raw.daysBefore} Gün Önce"
                14 -> "2 Hafta Önce"
                21 -> "3 Hafta Önce"
                30 -> "1 Ay Önce"
                45 -> "1,5 Ay Önce"
                60 -> "2 Ay Önce"
                90 -> "3 Ay Önce"
                120 -> "4 Ay Önce"
                else -> "${raw.daysBefore} Gün Önce"
            }
            TimelineMilestoneDraft(
                title = raw.title,
                category = raw.category,
                description = raw.description,
                priority = raw.priority,
                daysBeforeEvent = raw.daysBefore,
                dueDateMillis = targetMillis,
                dueDateLabel = formatDateTr(targetMillis),
                relativeTimingLabel = relativeLabel,
                isAlreadyPast = isPast
            )
        }
    }

    fun detectTimelineConflicts(
        event: DavetimEvent,
        tasks: List<PrepTask>,
        nowMillis: Long = System.currentTimeMillis()
    ): TimelineConflictSummary {
        val activeTasks = tasks.filter { !it.isDone() }
        val overdue = activeTasks
            .filter { it.isOverdue(nowMillis) }
            .sortedBy { it.dueDateMillis }

        val eventCutoff = if (event.eventDateMillis > 0L) endOfDayMillis(event.eventDateMillis) else 0L
        val afterEvent = if (eventCutoff > 0L) {
            activeTasks
                .filter { it.dueDateMillis > eventCutoff }
                .sortedBy { it.dueDateMillis }
        } else {
            emptyList()
        }

        val congested = activeTasks
            .filter { it.dueDateMillis > 0L }
            .groupBy { formatDateTr(startOfDayMillis(it.dueDateMillis)) }
            .filter { (_, dayTasks) -> dayTasks.size >= 3 }
            .entries
            .sortedBy { it.value.minOf { t -> t.dueDateMillis } }
            .map { it.key to it.value }

        return TimelineConflictSummary(
            overdueTasks = overdue,
            afterEventTasks = afterEvent,
            congestedDays = congested
        )
    }

    fun computeShiftedTaskUpdates(
        tasks: List<PrepTask>,
        oldEventMillis: Long,
        newEventMillis: Long
    ): TimelineDateShiftPlan {
        if (oldEventMillis <= 0L || newEventMillis <= 0L) {
            return TimelineDateShiftPlan(
                deltaDays = 0L,
                updates = emptyList(),
                preservedCompletedCount = tasks.count { it.isDone() },
                unscheduledActiveCount = tasks.count { !it.isDone() && it.dueDateMillis <= 0L }
            )
        }
        val oldDay = startOfDayMillis(oldEventMillis)
        val newDay = startOfDayMillis(newEventMillis)
        val deltaMs = newDay - oldDay
        val deltaDays = deltaMs / DAY_MS

        var preservedCompleted = 0
        var unscheduledActive = 0
        val updates = mutableListOf<ShiftedTaskUpdate>()

        for (task in tasks) {
            if (task.isDone()) {
                preservedCompleted++
                continue
            }
            if (task.dueDateMillis <= 0L) {
                unscheduledActive++
                continue
            }
            val shiftedMillis = (startOfDayMillis(task.dueDateMillis) + deltaMs).coerceAtLeast(DAY_MS)
            updates += ShiftedTaskUpdate(
                task = task,
                newDueDateMillis = shiftedMillis,
                newDueDateLabel = formatDateTr(shiftedMillis)
            )
        }

        return TimelineDateShiftPlan(
            deltaDays = deltaDays,
            updates = updates,
            preservedCompletedCount = preservedCompleted,
            unscheduledActiveCount = unscheduledActive
        )
    }

    // --- 2. CURATED CONCEPT & DECORATION CATALOG ---

    val curatedConcepts: List<CuratedConceptSpec> = listOf(
        CuratedConceptSpec(
            id = "romantic_garden_ivory",
            title = "Romantik Bahçe & Fildişi",
            subtitle = "Açık hava, beyaz güller ve sıcak şampanya dokunuşları",
            suitableCategories = listOf("Düğün", "Nikâh", "Evlilik teklifi"),
            paletteHexes = listOf("#F8F3EF", "#E8CFC2", "#C4964C", "#4E6E58"),
            primaryAccentHex = "#C4964C",
            templateCategory = "Eternal Romance",
            coverUriKey = "preset://garden",
            fontStyleKey = "romantic",
            tableLinenStyle = "Krem ham keten masa örtüsü, ince şampanya runner ve porselen servis",
            floralArrangement = "Beyaz bahçe gülleri, okaliptüs dalları ve cam vazoda alçak aranjman",
            lightingMood = "Ağaç dalları arasında sıcak gün ışığı peri ışıkları ve cam fanus mumlar",
            invitationPaperTip = "Fildişi dokulu kâğıt, altın varak monogram ve ince kurdele mührü",
            photoBackdropIdea = "Doğal ahşap tak üzerinde asimetrik beyaz çiçek kemeri"
        ),
        CuratedConceptSpec(
            id = "blush_editorial_rose",
            title = "Pudra Gül & Editoryal",
            subtitle = "Dergi estetiği, mercan-pudra geçişleri ve modern romantizm",
            suitableCategories = listOf("Nişan", "Söz", "Düğün", "Nikâh"),
            paletteHexes = listOf("#FCF7F4", "#F2E8E1", "#F16B53", "#B5716B"),
            primaryAccentHex = "#B5716B",
            templateCategory = "İnci & Gül Bahçesi",
            coverUriKey = "preset://floral",
            fontStyleKey = "editorial",
            tableLinenStyle = "Pudra şifon runner, mat seramik tabaklar ve pembe altın çatal-bıçak",
            floralArrangement = "Şakayık, pudra güller ve kurutulmuş başaklarla yumuşak hacimli buketler",
            lightingMood = "Sıcak abajur tonda masa lambaları ve uzun ince konik mumlar",
            invitationPaperTip = "Kemer kesim kalın pamuk kâğıt, serif başlık ve zarif el yazısı isimlik",
            photoBackdropIdea = "Minimalist krem pano önünde iki katlı pastel çiçek sütunları"
        ),
        CuratedConceptSpec(
            id = "champagne_promise_classic",
            title = "Altın Şampanya & Klasik",
            subtitle = "Zamansız şıklık, kristal parıltı ve seçkin salon atmosferi",
            suitableCategories = listOf("Nişan", "Düğün", "Yıl dönümü"),
            paletteHexes = listOf("#FAF4EC", "#E8C67D", "#C4964C", "#38261D"),
            primaryAccentHex = "#C4964C",
            templateCategory = "The Promise",
            coverUriKey = "preset://gold",
            fontStyleKey = "romantic",
            tableLinenStyle = "Fildişi saten örtü, altın supla ve kristal ayaklı kadehler",
            floralArrangement = "Krem orkide, beyaz ortanca ve altın detaylı şamdan çiçekleri",
            lightingMood = "Kristal avizeler eşliğinde yumuşak amber spot ve masa mumları",
            invitationPaperTip = "Çift katlı mühürlü zarf, altın varak çerçeve ve hatıra menü kartı",
            photoBackdropIdea = "Altın çerçeveli aynalı karşılama panosu ve çiçek sütunu"
        ),
        CuratedConceptSpec(
            id = "ottoman_velvet_kina",
            title = "Osmanlı Kadife & Altın",
            subtitle = "Zengin bordo kadife, geleneksel fenerler ve ihtişamlı gece",
            suitableCategories = listOf("Kına gecesi", "Söz"),
            paletteHexes = listOf("#3A0B17", "#8C1D35", "#E8C67D", "#F8F3EF"),
            primaryAccentHex = "#E8C67D",
            templateCategory = "Ottoman Night",
            coverUriKey = "preset://kina",
            fontStyleKey = "royal",
            tableLinenStyle = "Bordo kadife runner, pirinç tepsiler ve altın işlemeli peçeteler",
            floralArrangement = "Koyu kırmızı güller, nar detayları ve altın yaprak vurguları",
            lightingMood = "Fener sarkıtları, sıcak altın led şeritler ve kırmızı mum ışığı",
            invitationPaperTip = "Bordo kadife dokulu kart üzerine altın yaldızlı klasik hatlar",
            photoBackdropIdea = "Kadife perde fonlu geleneksel taht köşesi ve fener dizisi"
        ),
        CuratedConceptSpec(
            id = "minimal_pearl_modern",
            title = "Minimal İnci & Modern",
            subtitle = "Ferah beyaz yüzeyler, yalın mimari ve sessiz lüks",
            suitableCategories = listOf("Nikâh", "Düğün", "Açılış"),
            paletteHexes = listOf("#FFFFFF", "#EEE6E1", "#9C712E", "#282522"),
            primaryAccentHex = "#9C712E",
            templateCategory = "Minimal İnci Nikâh",
            coverUriKey = "preset://floral",
            fontStyleKey = "modern",
            tableLinenStyle = "Düz beyaz keten, mat siyah veya taş rengi peçeteler ve yalın cam",
            floralArrangement = "Tek tip beyaz gala veya lale ile heykelsi ikibana tarzı yerleşim",
            lightingMood = "Doğal gün ışığı, gizli tavan LED ve geometrik şeffaf mumluklar",
            invitationPaperTip = "Ekstra kalın mat beyaz kart, bol negatif alan ve modern sans-serif metin",
            photoBackdropIdea = "Dokulu kırık beyaz yarım kemer pano ve tek taraflı beyaz çiçek"
        ),
        CuratedConceptSpec(
            id = "pastel_cloud_wonder",
            title = "Pastel Bulut & Şeker",
            subtitle = "Yumuşak pudra, gökyüzü mavisi ve neşeli aile sıcaklığı",
            suitableCategories = listOf("Baby shower", "Cinsiyet partisi", "Çocuk doğum günü"),
            paletteHexes = listOf("#FAF8FB", "#F2B6C1", "#6D9BC3", "#E8CFC2"),
            primaryAccentHex = "#6D9BC3",
            templateCategory = "Little Wonder",
            coverUriKey = "preset://baby_shower",
            fontStyleKey = "playful",
            tableLinenStyle = "Krem masa örtüsü üzerine çift renk pastel şeritler ve ahşap servisler",
            floralArrangement = "Papatya, beyaz cipso ve pastel renkli kuru çiçek demetleri",
            lightingMood = "Yumuşak gün ışığı ve neon 'Hoş Geldin' ışıklı pano",
            invitationPaperTip = "Yuvarlak köşeli pastel kart, suluboya dokulu bulut illüstrasyonu",
            photoBackdropIdea = "Mat pastel balon kemeri, peluş ayıcık ve bulut maketi köşesi"
        ),
        CuratedConceptSpec(
            id = "color_pop_celebration",
            title = "Renkli Konfeti & Işıltı",
            subtitle = "Enerjik mercan, canlı parti tonları ve eğlence odaklı kurgu",
            suitableCategories = listOf("Doğum günü", "Bekârlığa veda", "Çocuk doğum günü"),
            paletteHexes = listOf("#FFF8F5", "#F16B53", "#F4B400", "#8E24AA"),
            primaryAccentHex = "#F16B53",
            templateCategory = "Color Pop",
            coverUriKey = "preset://birthday",
            fontStyleKey = "playful",
            tableLinenStyle = "Beyaz temel üstüne renkli peçete katlamaları ve eğlenceli menü kartları",
            floralArrangement = "Renkli gerberalar, tropikal yapraklar ve metalik balon ağırlıkları",
            lightingMood = "Disko topu yansımaları, sıcak ambiyans ışıkları ve neon tabelalar",
            invitationPaperTip = "Cesur tipografi, eğlenceli ikonlar ve QR fotoğraf davetiyesi",
            photoBackdropIdea = "Payetli arka fon, disko topları ve neon kutlama yazısı"
        ),
        CuratedConceptSpec(
            id = "midnight_navy_gala",
            title = "Gece Mavisi & Gümüş",
            subtitle = "Prestijli gala düzeni, gece mavisi ve fırçalanmış altın/gümüş",
            suitableCategories = listOf("Mezuniyet", "Kurumsal etkinlik", "Açılış"),
            paletteHexes = listOf("#101928", "#3E6B9C", "#D0D7E2", "#E5B95C"),
            primaryAccentHex = "#3E6B9C",
            templateCategory = "Modern Business",
            coverUriKey = "preset://corporate",
            fontStyleKey = "modern",
            tableLinenStyle = "Koyu lacivert masa örtüsü, gümüş supla ve net geometrik isim kartları",
            floralArrangement = "Beyaz orkide ve koyu yeşil yapraklarla mimari masa orta düzeni",
            lightingMood = "Lacivert duvar yıkama ışıkları (uplight) ve masa merkez spotları",
            invitationPaperTip = "Gece mavisi kalın kart üzerine metalik gümüş veya altın baskı",
            photoBackdropIdea = "Logolu/monogramlı adım-ve-tekrar (step & repeat) ışıklı arka fon"
        )
    )

    fun conceptsForEventType(eventType: String?): List<CuratedConceptSpec> {
        val clean = eventType?.trim().orEmpty()
        if (clean.isEmpty()) return curatedConcepts
        val matching = curatedConcepts.filter { spec ->
            spec.suitableCategories.any { it.equals(clean, ignoreCase = true) }
        }
        val others = curatedConcepts.filterNot { it in matching }
        return matching + others
    }

    // --- 3. SMART TABLE & SEATING PLAN ENGINE ---

    fun proposeSmartSeating(
        guests: List<Guest>,
        tables: List<DavetimPreferences.EventTableConfig>,
        reassignAlreadySeated: Boolean = false
    ): SmartSeatingPlanResult {
        if (tables.isEmpty()) {
            return SmartSeatingPlanResult(
                assignments = emptyList(),
                projectedTableOccupied = emptyMap(),
                unassignedOverflow = guests.filter { it.rsvpStatus != RsvpStatus.DECLINED.name },
                summaryNotes = listOf("Önce en az bir masa tanımlayın.")
            )
        }

        val activeGuests = guests.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
        val tableOccupied = LinkedHashMap<String, Int>()
        val tableGroups = LinkedHashMap<String, MutableSet<String>>()
        tables.forEach { tbl ->
            tableOccupied[tbl.tableNumber] = 0
            tableGroups[tbl.tableNumber] = mutableSetOf()
        }

        val toPlace: List<Guest>
        if (!reassignAlreadySeated) {
            // Respect already seated active guests first
            val alreadySeated = activeGuests.filter { !it.tableNumber.isNullOrBlank() }
            alreadySeated.forEach { g ->
                val tNum = g.tableNumber!!.trim()
                if (tNum in tableOccupied) {
                    tableOccupied[tNum] = (tableOccupied[tNum] ?: 0) + g.partySize.toInt()
                    val grp = g.groupTag?.trim()?.lowercase(trLocale).orEmpty()
                    if (grp.isNotEmpty()) tableGroups[tNum]?.add(grp)
                }
            }
            toPlace = activeGuests.filter { it.tableNumber.isNullOrBlank() }
        } else {
            toPlace = activeGuests
        }

        if (toPlace.isEmpty()) {
            return SmartSeatingPlanResult(
                assignments = emptyList(),
                projectedTableOccupied = tableOccupied,
                unassignedOverflow = emptyList(),
                summaryNotes = listOf("Yerleştirilecek yeni misafir bulunmuyor.")
            )
        }

        // Order groups so largest cohesive group is seated together first, then larger partySize first
        val grouped = toPlace.groupBy { g ->
            g.groupTag?.trim()?.takeIf { it.isNotEmpty() } ?: "Genel Misafir"
        }
        val orderedGroupEntries = grouped.entries.sortedWith(
            compareByDescending<Map.Entry<String, List<Guest>>> { entry ->
                if (entry.key == "Genel Misafir") -1 else entry.value.sumOf { it.partySize.toInt() }
            }.thenBy { it.key }
        )

        val proposals = mutableListOf<SeatingAssignmentProposal>()
        val overflow = mutableListOf<Guest>()
        var keptGroupsTogetherCount = 0

        for ((groupLabel, groupGuests) in orderedGroupEntries) {
            val normGroup = groupLabel.lowercase(trLocale)
            val sortedMembers = groupGuests.sortedWith(
                compareByDescending<Guest> { it.rsvpStatus == RsvpStatus.ATTENDING.name }
                    .thenByDescending { it.partySize }
                    .thenBy { it.fullName }
            )

            for (guest in sortedMembers) {
                val party = guest.partySize.toInt().coerceAtLeast(1)
                val candidates = tables.filter { tbl ->
                    val currentLoad = tableOccupied[tbl.tableNumber] ?: 0
                    currentLoad + party <= tbl.capacity
                }

                if (candidates.isEmpty()) {
                    overflow += guest
                    continue
                }

                // Prefer a table that already hosts members of the same groupTag or matches table label
                val chosenTable = candidates.maxByOrNull { tbl ->
                    val currentLoad = tableOccupied[tbl.tableNumber] ?: 0
                    val remainingAfter = tbl.capacity - (currentLoad + party)
                    val hasSameGroup = normGroup != "genel misafir" &&
                        (tableGroups[tbl.tableNumber]?.contains(normGroup) == true)
                    val labelMatchesGroup = normGroup != "genel misafir" &&
                        tbl.label.lowercase(trLocale).contains(normGroup)
                    val emptyBonus = if (currentLoad == 0 && normGroup != "genel misafir") 200 else 0
                    val groupMatchScore = when {
                        hasSameGroup -> 1000
                        labelMatchesGroup -> 800
                        else -> emptyBonus
                    }
                    // Best-fit within matching group to avoid fragmenting small tables unnecessarily
                    groupMatchScore * 10 - remainingAfter
                } ?: candidates.first()

                val hadSameGroup = tableGroups[chosenTable.tableNumber]?.contains(normGroup) == true
                tableOccupied[chosenTable.tableNumber] = (tableOccupied[chosenTable.tableNumber] ?: 0) + party
                if (normGroup != "genel misafir") {
                    tableGroups[chosenTable.tableNumber]?.add(normGroup)
                }
                if (hadSameGroup) keptGroupsTogetherCount++

                val reason = when {
                    hadSameGroup -> "$groupLabel grubu bir arada tutuldu"
                    normGroup != "genel misafir" && chosenTable.label.lowercase(trLocale).contains(normGroup) ->
                        "Masa etiketi ile $groupLabel eşleşti"
                    normGroup != "genel misafir" -> "$groupLabel grubu için uygun kapasite (${chosenTable.capacity} kişi)"
                    else -> "Kapasite dengesine göre en uygun boş yer"
                }

                // Only emit assignment if it actually changes the guest's current table
                if (guest.tableNumber?.trim() != chosenTable.tableNumber) {
                    proposals += SeatingAssignmentProposal(
                        guest = guest,
                        previousTableNumber = guest.tableNumber?.trim()?.takeIf { it.isNotEmpty() },
                        proposedTableNumber = chosenTable.tableNumber,
                        proposedTableLabel = chosenTable.label,
                        reason = reason
                    )
                }
            }
        }

        val notes = buildList {
            if (proposals.isNotEmpty()) {
                add("${proposals.size} misafir kaydı (${proposals.sumOf { it.guest.partySize }} kişi) için yerleşim önerildi.")
            }
            if (keptGroupsTogetherCount > 0) {
                add("Aynı grup etiketine sahip davetliler mümkün olan aynı masalarda birleştirildi.")
            }
            if (overflow.isNotEmpty()) {
                val overflowHeads = overflow.sumOf { it.partySize }
                add("${overflow.size} davetli ($overflowHeads kişi) mevcut masa kapasitesi yetmediği için dışarıda kaldı; yeni masa ekleyebilirsiniz.")
            }
            if (proposals.isEmpty() && overflow.isEmpty()) {
                add("Mevcut yerleşim zaten dengeli durumda.")
            }
        }

        return SmartSeatingPlanResult(
            assignments = proposals,
            projectedTableOccupied = tableOccupied,
            unassignedOverflow = overflow,
            summaryNotes = notes
        )
    }

    fun buildPrintableSeatingSummary(
        event: DavetimEvent,
        tables: List<DavetimPreferences.EventTableConfig>,
        guests: List<Guest>
    ): String {
        val activeGuests = guests.filter { it.rsvpStatus != RsvpStatus.DECLINED.name }
        val totalCapacity = tables.sumOf { it.capacity }
        val totalSeated = activeGuests.filter { !it.tableNumber.isNullOrBlank() }.sumOf { it.partySize }
        val unseated = activeGuests.filter { it.tableNumber.isNullOrBlank() }

        return buildString {
            appendLine("DAVETİM • MASA VE OTURMA PLANI")
            appendLine("${event.hostNames} (${event.eventType})")
            appendLine("Tarih: ${event.eventDate} ${event.startTime} • Mekân: ${event.venueName}")
            appendLine("Toplam: ${tables.size} Masa • Oturan: $totalSeated / $totalCapacity Kişi")
            appendLine("----------------------------------------")
            tables.forEach { tbl ->
                val tableGuests = activeGuests.filter { it.tableNumber?.trim() == tbl.tableNumber }
                val heads = tableGuests.sumOf { it.partySize }
                appendLine()
                appendLine("${tbl.label} ($heads / ${tbl.capacity} kişi)")
                if (tableGuests.isEmpty()) {
                    appendLine("  • (Henüz misafir atanmadı)")
                } else {
                    tableGuests.forEach { g ->
                        val grp = g.groupTag?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                        val status = RsvpStatus.fromRaw(g.rsvpStatus).labelTr
                        appendLine("  • ${g.fullName} — ${g.partySize} kişi$grp ($status)")
                    }
                }
            }
            if (unseated.isNotEmpty()) {
                appendLine()
                appendLine("Masa Atanmamış Davetliler (${unseated.sumOf { it.partySize }} kişi):")
                unseated.forEach { g ->
                    appendLine("  • ${g.fullName} — ${g.partySize} kişi")
                }
            }
        }.trim()
    }
}
