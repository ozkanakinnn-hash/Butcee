package com.careloop.shared.logic

/**
 * Sık kullanılan ilaç ve iğnelerin yerel listesi (yalnız ad tamamlama için).
 * Doz ÖNERMEZ: seçilen ürünün piyasadaki güç seçenekleri (ör. "500 mg") gösterilir,
 * kullanıcı reçetesindekini seçer. İnternete bağlanmaz, veri göndermez.
 */
data class DrugEntry(
    val name: String,
    val ingredient: String,
    /** Piyasadaki güç seçenekleri, "değer birim" biçiminde (ör. "500 mg"). */
    val strengths: List<String>,
    /** MedicationAppearanceCatalog.medTypes değerlerinden biri. */
    val medType: String,
    /** Strengths boşsa kullanılacak doz birimi (ör. insülin için "IU"). */
    val defaultUnit: String = "mg"
)

object DrugCatalog {
    private fun t(name: String, ing: String, vararg s: String) = DrugEntry(name, ing, s.toList(), "tablet")
    private fun c(name: String, ing: String, vararg s: String) = DrugEntry(name, ing, s.toList(), "capsule")
    private fun ins(name: String, ing: String) = DrugEntry(name, ing, emptyList(), "injection", "IU")
    private fun pen(name: String, ing: String, vararg s: String) = DrugEntry(name, ing, s.toList(), "injection")

    val entries: List<DrugEntry> = listOf(
        // Ağrı / ateş
        t("Parol", "Parasetamol", "500 mg"),
        t("Minoset", "Parasetamol", "500 mg"),
        t("Arveles", "Deksketoprofen", "25 mg"),
        t("Majezik", "Flurbiprofen", "100 mg"),
        t("Apranax Forte", "Naproksen sodyum", "550 mg"),
        t("Nurofen", "İbuprofen", "200 mg", "400 mg"),
        t("Dolorex", "Diklofenak", "50 mg"),
        t("Voltaren", "Diklofenak", "50 mg", "75 mg"),
        t("Aspirin", "Asetilsalisilik asit", "100 mg", "500 mg"),
        t("Coraspin", "Asetilsalisilik asit", "100 mg", "300 mg"),
        // Migren
        t("Imigran", "Sumatriptan", "50 mg", "100 mg"),
        t("Relpax", "Eletriptan", "20 mg", "40 mg"),
        t("Zomig", "Zolmitriptan", "2.5 mg", "5 mg"),
        t("Naramig", "Naratriptan", "2.5 mg"),
        t("Maxalt", "Rizatriptan", "10 mg"),
        // Diyabet (ağızdan)
        t("Glifor", "Metformin", "500 mg", "850 mg", "1000 mg"),
        t("Glucophage", "Metformin", "500 mg", "850 mg", "1000 mg"),
        t("Matofin", "Metformin", "500 mg", "850 mg", "1000 mg"),
        t("Diamicron MR", "Gliklazid", "30 mg", "60 mg"),
        t("Amaryl", "Glimepirid", "1 mg", "2 mg", "3 mg", "4 mg"),
        t("Januvia", "Sitagliptin", "25 mg", "50 mg", "100 mg"),
        t("Janumet", "Sitagliptin + Metformin", "50/500 mg", "50/850 mg", "50/1000 mg"),
        t("Galvus", "Vildagliptin", "50 mg"),
        t("Galvus Met", "Vildagliptin + Metformin", "50/500 mg", "50/850 mg", "50/1000 mg"),
        t("Jardiance", "Empagliflozin", "10 mg", "25 mg"),
        t("Forxiga", "Dapagliflozin", "10 mg"),
        t("Trajenta", "Linagliptin", "5 mg"),
        t("Rybelsus", "Semaglutid", "3 mg", "7 mg", "14 mg"),
        // İnsülinler (doz ünite olarak girilir)
        ins("Lantus SoloStar", "İnsülin glarjin"),
        ins("Toujeo SoloStar", "İnsülin glarjin"),
        ins("Levemir FlexPen", "İnsülin detemir"),
        ins("Tresiba FlexTouch", "İnsülin degludek"),
        ins("NovoRapid FlexPen", "İnsülin aspart"),
        ins("Fiasp FlexTouch", "İnsülin aspart"),
        ins("Humalog KwikPen", "İnsülin lispro"),
        ins("Humalog Mix25 KwikPen", "İnsülin lispro karışımı"),
        ins("Apidra SoloStar", "İnsülin glulizin"),
        ins("NovoMix 30 FlexPen", "İnsülin aspart karışımı"),
        ins("Humulin N", "NPH insülin"),
        ins("Humulin R", "İnsan insülini (regüler)"),
        ins("Abasaglar KwikPen", "İnsülin glarjin"),
        ins("Ryzodeg FlexTouch", "İnsülin degludek + aspart"),
        // GLP-1 kalemler
        pen("Ozempic", "Semaglutid", "0.25 mg", "0.5 mg", "1 mg", "2 mg"),
        pen("Trulicity", "Dulaglutid", "0.75 mg", "1.5 mg", "3 mg", "4.5 mg"),
        pen("Victoza", "Liraglutid", "0.6 mg", "1.2 mg", "1.8 mg"),
        pen("Saxenda", "Liraglutid", "0.6 mg", "1.2 mg", "1.8 mg", "2.4 mg", "3 mg"),
        pen("Mounjaro", "Tirzepatid", "2.5 mg", "5 mg", "7.5 mg", "10 mg", "12.5 mg", "15 mg"),
        // Kan inceltici / pıhtı
        t("Coumadin", "Varfarin", "5 mg"),
        t("Plavix", "Klopidogrel", "75 mg"),
        t("Pingel", "Klopidogrel", "75 mg"),
        t("Eliquis", "Apiksaban", "2.5 mg", "5 mg"),
        t("Xarelto", "Rivaroksaban", "10 mg", "15 mg", "20 mg"),
        c("Pradaxa", "Dabigatran", "110 mg", "150 mg"),
        t("Brilinta", "Tikagrelor", "90 mg"),
        pen("Clexane", "Enoksaparin", "2000 IU", "4000 IU", "6000 IU", "8000 IU"),
        pen("Fraxiparine", "Nadroparin", "2850 IU", "3800 IU", "5700 IU"),
        // Tansiyon / kalp
        t("Beloc Zok", "Metoprolol", "25 mg", "50 mg", "100 mg"),
        t("Concor", "Bisoprolol", "2.5 mg", "5 mg", "10 mg"),
        t("Dilatrend", "Karvedilol", "6.25 mg", "12.5 mg", "25 mg"),
        t("Norvasc", "Amlodipin", "5 mg", "10 mg"),
        t("Delix", "Ramipril", "2.5 mg", "5 mg", "10 mg"),
        t("Coversyl", "Perindopril", "5 mg", "10 mg"),
        t("Coversyl Plus", "Perindopril + İndapamid", "5/1.25 mg", "10/2.5 mg"),
        t("Diovan", "Valsartan", "80 mg", "160 mg"),
        t("Co-Diovan", "Valsartan + Hidroklorotiyazid", "80/12.5 mg", "160/12.5 mg", "160/25 mg"),
        t("Cozaar", "Losartan", "50 mg", "100 mg"),
        t("Micardis", "Telmisartan", "40 mg", "80 mg"),
        t("Atacand", "Kandesartan", "8 mg", "16 mg", "32 mg"),
        t("Exforge", "Amlodipin + Valsartan", "5/80 mg", "5/160 mg", "10/160 mg"),
        t("Lasix", "Furosemid", "40 mg"),
        t("Aldactone", "Spironolakton", "25 mg", "50 mg", "100 mg"),
        t("Lanoxin", "Digoksin", "0.25 mg"),
        t("Entresto", "Sakubitril + Valsartan", "24/26 mg", "49/51 mg", "97/103 mg"),
        t("Isordil", "İzosorbid dinitrat", "5 mg", "10 mg"),
        // Kolesterol
        t("Lipitor", "Atorvastatin", "10 mg", "20 mg", "40 mg", "80 mg"),
        t("Ator", "Atorvastatin", "10 mg", "20 mg", "40 mg", "80 mg"),
        t("Crestor", "Rosuvastatin", "5 mg", "10 mg", "20 mg", "40 mg"),
        t("Zocor", "Simvastatin", "20 mg", "40 mg"),
        t("Ezetrol", "Ezetimib", "10 mg"),
        // Mide
        c("Nexium", "Esomeprazol", "20 mg", "40 mg"),
        c("Lansor", "Lansoprazol", "15 mg", "30 mg"),
        t("Pantpas", "Pantoprazol", "20 mg", "40 mg"),
        c("Losec", "Omeprazol", "20 mg"),
        t("Talcid", "Hidrotalsit", "500 mg"),
        t("Metpamid", "Metoklopramid", "10 mg"),
        // Tiroid
        t("Euthyrox", "Levotiroksin", "25 mcg", "50 mcg", "75 mcg", "100 mcg", "125 mcg", "150 mcg"),
        t("Levotiron", "Levotiroksin", "25 mcg", "50 mcg", "75 mcg", "100 mcg", "125 mcg", "150 mcg"),
        t("Tefor", "Levotiroksin", "25 mcg", "50 mcg", "100 mcg"),
        t("Propycil", "Propiltiyourasil", "50 mg"),
        // Antibiyotik
        t("Augmentin", "Amoksisilin + Klavulanik asit", "625 mg", "1000 mg"),
        t("Klamoks", "Amoksisilin + Klavulanik asit", "625 mg", "1000 mg"),
        t("Cipro", "Siprofloksasin", "500 mg", "750 mg"),
        t("Klacid", "Klaritromisin", "500 mg"),
        t("Zitromax", "Azitromisin", "500 mg"),
        t("Desefin", "Sefuroksim", "250 mg", "500 mg"),
        c("Doksin", "Doksisiklin", "100 mg"),
        // Sinir / ruh sağlığı
        t("Cipralex", "Essitalopram", "10 mg", "20 mg"),
        t("Lustral", "Sertralin", "50 mg", "100 mg"),
        t("Prozac", "Fluoksetin", "20 mg"),
        t("Xanax", "Alprazolam", "0.25 mg", "0.5 mg", "1 mg"),
        t("Lyrica", "Pregabalin", "75 mg", "150 mg"),
        c("Neurontin", "Gabapentin", "300 mg", "400 mg"),
        t("Depakin", "Valproat", "200 mg", "500 mg"),
        t("Lamictal", "Lamotrijin", "25 mg", "50 mg", "100 mg"),
        t("Keppra", "Levetirasetam", "250 mg", "500 mg", "1000 mg"),
        t("Tegretol", "Karbamazepin", "200 mg", "400 mg"),
        t("Aricept", "Donepezil", "5 mg", "10 mg"),
        t("Ebixa", "Memantin", "10 mg", "20 mg"),
        t("Madopar", "Levodopa + Benserazid", "125 mg", "250 mg"),
        t("Sinemet", "Levodopa + Karbidopa", "250/25 mg"),
        t("Zyprexa", "Olanzapin", "5 mg", "10 mg"),
        t("Seroquel", "Ketiapin", "25 mg", "100 mg", "200 mg"),
        t("Risperdal", "Risperidon", "1 mg", "2 mg"),
        // Solunum / alerji
        t("Singulair", "Montelukast", "4 mg", "5 mg", "10 mg"),
        t("Aerius", "Desloratadin", "5 mg"),
        t("Zyrtec", "Setirizin", "10 mg"),
        t("Xyzal", "Levosetirizin", "5 mg"),
        DrugEntry("Ventolin", "Salbutamol", listOf("100 mcg"), "spray", "puff"),
        DrugEntry("Seretide Diskus", "Salmeterol + Flutikazon", listOf("50/250 mcg", "50/500 mcg"), "spray", "puff"),
        DrugEntry("Symbicort Turbuhaler", "Budesonid + Formoterol", listOf("160/4.5 mcg", "320/9 mcg"), "spray", "puff"),
        DrugEntry("Spiriva", "Tiotropyum", listOf("18 mcg"), "spray", "puff"),
        // Prostat / idrar
        c("Flomax", "Tamsulosin", "0.4 mg"),
        t("Avodart", "Dutasterid", "0.5 mg"),
        t("Vesicare", "Solifenasin", "5 mg", "10 mg"),
        // Kemik / vitamin
        t("Fosamax", "Alendronat", "70 mg"),
        DrugEntry("Devit-3", "D3 vitamini", listOf("50000 IU"), "drop", "drop"),
        t("Ca-D", "Kalsiyum + D3 vitamini", "1000 mg"),
        t("Folbiol", "Folik asit", "5 mg"),
        DrugEntry("Benexol B12", "B1 + B6 + B12 vitamini", emptyList(), "tablet", "tablet"),
        t("Ferro Sanol", "Demir", "100 mg"),
        // Kortizon / romatizma
        t("Prednol", "Metilprednizolon", "4 mg", "16 mg"),
        t("Deltacortril", "Prednizolon", "5 mg"),
        t("Plaquenil", "Hidroksiklorokin", "200 mg"),
        t("Colchicum Dispert", "Kolşisin", "0.5 mg"),
        t("Zyloric", "Allopurinol", "100 mg", "300 mg"),
        t("Methotrexat", "Metotreksat", "2.5 mg"),
        pen("Humira", "Adalimumab", "40 mg"),
        pen("Enbrel", "Etanersept", "25 mg", "50 mg"),
    ).sortedBy { it.name.lowercase() }

    private fun norm(s: String): String = buildString {
        for (ch in s.lowercase()) {
            append(
                when (ch) {
                    'ı' -> 'i'; 'ş' -> 's'; 'ğ' -> 'g'; 'ü' -> 'u'; 'ö' -> 'o'; 'ç' -> 'c'; 'â' -> 'a'; 'î' -> 'i'
                    else -> ch
                }
            )
        }
    }.filter { it.isLetterOrDigit() }

    /** Ad veya etken madde ile en fazla [limit] öneri; en az 2 harf gerekir. */
    fun search(query: String, limit: Int = 6): List<DrugEntry> {
        val q = norm(query)
        if (q.length < 2) return emptyList()
        val byName = entries.filter { norm(it.name).startsWith(q) }
        val byWord = entries.filter { it !in byName && it.name.split(' ').any { w -> norm(w).startsWith(q) } }
        val byIngredient = entries.filter { it !in byName && it !in byWord && norm(it.ingredient).contains(q) }
        return (byName + byWord + byIngredient).take(limit)
    }

    /** "500 mg" → ("500", "mg"); "50/500 mg" → ("50/500", "mg"). */
    fun splitStrength(strength: String): Pair<String, String> {
        val parts = strength.trim().split(' ')
        return if (parts.size >= 2) parts.dropLast(1).joinToString(" ") to parts.last() else strength to ""
    }
}
