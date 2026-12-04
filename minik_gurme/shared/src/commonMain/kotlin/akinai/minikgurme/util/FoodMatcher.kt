package akinai.minikgurme.util

/**
 * Öğün metninden ("havuç, yoğurt", "Kıymalı Tatlı Patates Püresi") 100 Gıda listesindeki besinleri bulur.
 * Türkçe ekler için kelime başı eşleşmesi kullanılır ("muzlu" → muz, "yoğurdu" → yoğurt);
 * en uzun ifade önce denenir ("tatlı patates" ≠ "patates", "bal kabağı" ≠ "kabak").
 * Belirsiz kelimeler (ör. yalnız "mercimek", "fasulye", "et") bilerek eşleştirilmez.
 * Not: Kotlin/Native regex \p{L} desteklemediği için kelimeler elle ayrılır.
 */
object FoodMatcher {
    /** Besin kimliği → kelime kökleri (küçük harf, Türkçe). Her kök bir veya birkaç kelimedir. */
    private val aliases: Map<String, List<String>> = mapOf(
        "avokado" to listOf("avokado", "avocado"),
        "kabak" to listOf("yeşil kabak", "kabak"),
        "havuc" to listOf("havuç"),
        "tatli_patates" to listOf("tatlı patates"),
        "brokoli" to listOf("brokoli"),
        "bal_kabagi" to listOf("bal kabağ", "bal kabak", "balkabağ", "balkabak"),
        "bezelye" to listOf("bezelye"),
        "ispanak" to listOf("ıspanak", "ispanak"),
        "karnabahar" to listOf("karnabahar"),
        "elma" to listOf("elma"),
        "armut" to listOf("armut"),
        "muz" to listOf("muz"),
        "seftali" to listOf("şeftali"),
        "yaban_mersini" to listOf("yaban mersin"),
        "dana_kiyma" to listOf("dana kıyma", "kıyma"),
        "yumurta_sarisi" to listOf("yumurta sarı", "yumurta"),
        "somon" to listOf("somon"),
        "tavuk_eti" to listOf("tavuk eti", "tavuk göğ", "tavuk but", "tavuk"),
        "yulaf" to listOf("yulaf"),
        "kirmizi_mercimek" to listOf("kırmızı mercimek"),
        "nohut" to listOf("nohut"),
        "yogurt" to listOf("yoğurt", "yoğurd"),
        "bebek_loru" to listOf("lor"),
        "labne" to listOf("labne"),
        "fistik_ezmesi" to listOf("yer fıstığ", "yer fıstık", "fıstık ezme", "fıstık"),
        "zeytinyagi" to listOf("zeytinyağ", "zeytin yağ"),
        "ceviz" to listOf("ceviz"),
        "tahin" to listOf("tahin"),
        "patates" to listOf("patates"),
        "patlican" to listOf("patlıcan"),
        "kapya_biber" to listOf("kapya biber", "kapya", "biber"),
        "domates" to listOf("domates"),
        "salatalik" to listOf("salatalık"),
        "pirasa" to listOf("pırasa"),
        "kereviz" to listOf("kereviz"),
        "taze_fasulye" to listOf("taze fasulye"),
        "mantar" to listOf("mantar"),
        "misir" to listOf("mısır"),
        "lahana" to listOf("beyaz lahana", "lahana"),
        "bruksel" to listOf("brüksel lahana"),
        "bamya" to listOf("bamya"),
        "pazi" to listOf("pazı"),
        "kuskonmaz" to listOf("kuşkonmaz"),
        "sogan" to listOf("soğan"),
        "sarimsak" to listOf("sarımsak"),
        "pancar" to listOf("pancar"),
        "cilek" to listOf("çilek"),
        "kayisi" to listOf("kayısı"),
        "erik" to listOf("erik"),
        "kiraz" to listOf("kiraz"),
        "uzum" to listOf("üzüm"),
        "karpuz" to listOf("karpuz"),
        "kavun" to listOf("kavun"),
        "kivi" to listOf("kivi"),
        "mandalina" to listOf("mandalina"),
        "portakal" to listOf("portakal"),
        "mango" to listOf("mango"),
        "ananas" to listOf("ananas"),
        "ahududu" to listOf("ahududu"),
        "bogurtlen" to listOf("böğürtlen"),
        "ayva" to listOf("ayva"),
        "limon" to listOf("limon"),
        "pirinc" to listOf("pirinç"),
        "bulgur" to listOf("bulgur"),
        "irmik" to listOf("irmik"),
        "ekmek" to listOf("tam buğday ekme", "ekmek", "ekmeğ"),
        "makarna" to listOf("makarna"),
        "kinoa" to listOf("kinoa"),
        "karabugday" to listOf("karabuğday"),
        "arpa" to listOf("arpa şehriye", "arpa"),
        "yesil_mercimek" to listOf("yeşil mercimek"),
        "kuru_fasulye" to listOf("kuru fasulye"),
        "barbunya" to listOf("barbunya"),
        "kuskus" to listOf("kuskus"),
        "kuzu" to listOf("kuzu"),
        "hindi" to listOf("hindi"),
        "ciger" to listOf("tavuk ciğer", "ciğer"),
        "levrek" to listOf("levrek"),
        "cipura" to listOf("çipura"),
        "mezgit" to listOf("mezgit"),
        "sardalya" to listOf("sardalya"),
        "dana_eti" to listOf("dana eti", "dana"),
        "tofu" to listOf("tofu"),
        "karides" to listOf("karides"),
        "kefir" to listOf("kefir"),
        "beyaz_peynir" to listOf("beyaz peynir"),
        "mozzarella" to listOf("mozzarella"),
        "keci_yogurdu" to listOf("keçi yoğurd", "keçi yoğurt"),
        "tereyagi" to listOf("tereyağ"),
        "suzme_yogurt" to listOf("süzme yoğurt", "süzme yoğurd"),
        "badem" to listOf("badem"),
        "findik" to listOf("fındık"),
        "kaju" to listOf("kaju"),
        "chia" to listOf("chia"),
        "keten" to listOf("keten tohum", "keten"),
        "kabak_cekirdegi" to listOf("kabak çekirdeğ", "kabak çekirdek"),
        "maydanoz" to listOf("maydanoz"),
        "dereotu" to listOf("dereotu", "dere otu"),
        "nane" to listOf("nane"),
        "tarcin" to listOf("tarçın")
    )

    /** Türkçe küçük harf (İ → i, I → ı). */
    fun lower(s: String): String = buildString(s.length) {
        for (c in s) append(
            when (c) {
                'İ' -> 'i'; 'I' -> 'ı'
                else -> c.lowercaseChar()
            }
        )
    }

    private fun words(s: String): List<String> {
        val out = mutableListOf<String>(); val cur = StringBuilder()
        for (c in lower(s)) {
            if (c.isLetter()) cur.append(c) else if (cur.isNotEmpty()) { out += cur.toString(); cur.clear() }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    /** (besin kimliği, kök kelimeleri) — en çok kelimeli ve en uzun kök önce. */
    private val patterns: List<Pair<String, List<String>>> by lazy {
        aliases.flatMap { (id, list) -> list.map { id to words(it) } }
            .sortedWith(compareByDescending<Pair<String, List<String>>> { it.second.size }.thenByDescending { it.second.sumOf { w -> w.length } })
    }

    /** Metinde geçen besinlerin kimlikleri (tekrarsız, metindeki sırayla). */
    fun match(text: String): List<String> {
        val ws = words(text); val found = LinkedHashSet<String>()
        var i = 0
        while (i < ws.size) {
            val hit = patterns.firstOrNull { (_, p) ->
                i + p.size <= ws.size && p.indices.all { k -> ws[i + k].startsWith(p[k]) }
            }
            if (hit != null) { found += hit.first; i += hit.second.size } else i++
        }
        return found.toList()
    }

    /** Kimliklerin 100 Gıda listesinde gerçekten bulunduğunu doğrulamak için (testler). */
    fun aliasIds(): Set<String> = aliases.keys
}
