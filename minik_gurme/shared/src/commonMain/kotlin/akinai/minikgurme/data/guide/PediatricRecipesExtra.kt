package akinai.minikgurme.data.guide

import akinai.minikgurme.data.model.BabyRecipe
import akinai.minikgurme.data.model.RecipeIngredient

/**
 * 6-8 ay için ek tarifler (2.2.4): bu yaşlarda havuz çok küçüktü (5/4/4 tarif), öneriler ve haftalık plan
 * hep aynı tarifleri döndürüyordu. İngilizceleri en.json'da; tuz, şeker ve bal yok.
 */
object PediatricRecipesExtra {
    val recipes: List<BabyRecipe> = listOf(
        BabyRecipe(
            id = "armutlu_yulaf_lapasi",
            title = "Armutlu Bebek Yulafı Lapası",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "10 dk",
            servings = "1 porsiyon",
            mealType = "Kahvaltı",
            textureStyle = "Yumuşak Lapa",
            tags = listOf("Lif Kaynağı", "Doğal Tatlı", "Hızlı & Kolay"),
            ingredients = listOf(
                RecipeIngredient("Bebek yulafı", "2 yemek kaşığı", "🌾"),
                RecipeIngredient("Olgun armut", "1/2 adet", "🍐"),
                RecipeIngredient("Anne sütü veya bebek maması", "4 yemek kaşığı", "🍼"),
                RecipeIngredient("Su", "1/2 su bardağı", "💧")
            ),
            instructions = listOf(
                "Armudu soyun, çekirdek yatağını çıkarın ve küçük doğrayın.",
                "Yulafı su ile kısık ateşte 5 dakika, yumuşayıp koyulaşana kadar pişirin.",
                "Armudu ekleyip 2-3 dakika daha pişirin, ardından çatalla ya da blenderla pürüzsüzleştirin.",
                "Ilıyınca anne sütü veya mamayla kıvamını açın; şeker ve bal eklemeyin."
            ),
            doctorTip = "İpucu: Bal, 1 yaşından önce bebek botulizmi riski nedeniyle hiçbir tarifte kullanılmamalıdır. Tatlılığı meyveden sağlayın.",
            emoji = "🍐"
        ),
        BabyRecipe(
            id = "avokadolu_yumurta_sarisi",
            title = "Avokadolu Yumurta Sarısı Ezmesi",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "12 dk",
            servings = "1 porsiyon",
            mealType = "Kahvaltı",
            textureStyle = "Pürüzsüz Püre",
            tags = listOf("Demir Kaynağı", "Sağlıklı Yağlar", "Alerjen Tanıtımı"),
            ingredients = listOf(
                RecipeIngredient("Yumurta", "1 adet", "🥚"),
                RecipeIngredient("Olgun avokado", "1/4 adet", "🥑"),
                RecipeIngredient("Anne sütü veya bebek maması", "1-2 yemek kaşığı", "🍼")
            ),
            instructions = listOf(
                "Yumurtayı kaynar suda 10 dakika, sarısı tamamen katılaşana kadar haşlayın.",
                "Soğuk suya alıp soyun ve yalnızca sarısını ayırın.",
                "Sarıyı avokadoyla birlikte çatalla ezin.",
                "Anne sütü veya mamayla bebeğinizin yutabileceği yumuşaklığa getirin."
            ),
            doctorTip = "İpucu: Yumurta yaygın bir alerjendir. İlk kez verirken sabah saatlerini seçin ve 3 gün başka yeni besin eklemeden bebeğinizi izleyin.",
            emoji = "🥚"
        ),
        BabyRecipe(
            id = "brokolili_patates_puresi",
            title = "Brokolili Patates Püresi",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "20 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği",
            textureStyle = "Pürüzsüz Püre",
            tags = listOf("C Vitamini", "Lif Kaynağı", "Glutensiz"),
            ingredients = listOf(
                RecipeIngredient("Patates", "1 küçük adet", "🥔"),
                RecipeIngredient("Brokoli çiçeği", "4-5 adet", "🥦"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Patatesi soyup küp küp doğrayın; brokoliyi küçük çiçeklere ayırın.",
                "Patatesi 10 dakika buharda pişirin, brokoliyi ekleyip 6-7 dakika daha pişirin.",
                "Sebzeleri biraz pişirme suyuyla birlikte pürüzsüz olana kadar ezin.",
                "Ilıyınca zeytinyağını ekleyip karıştırın; tuz eklemeyin."
            ),
            doctorTip = "İpucu: Bebeğin böbrekleri tuzu işleyemez; 1 yaşına kadar yemeklere tuz eklemeyin.",
            emoji = "🥦"
        ),
        BabyRecipe(
            id = "mercimekli_havuc_corbasi",
            title = "Kırmızı Mercimekli Havuç Çorbası",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "25 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği",
            textureStyle = "Püre Çorba",
            tags = listOf("Demir Kaynağı", "Bitkisel Protein", "A Vitamini"),
            ingredients = listOf(
                RecipeIngredient("Kırmızı mercimek", "2 yemek kaşığı", "🫘"),
                RecipeIngredient("Havuç", "1/2 adet", "🥕"),
                RecipeIngredient("Su", "1,5 su bardağı", "💧"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Mercimeği bol suyla, suyu berraklaşana kadar yıkayın.",
                "Havucu küçük doğrayın ve mercimekle birlikte suya ekleyin.",
                "Kısık ateşte 20 dakika, mercimek dağılana kadar pişirin.",
                "Blenderdan geçirip ılıtın, zeytinyağını ekleyerek servis edin."
            ),
            doctorTip = "İpucu: Mercimekteki demirin emilimi C vitamini ile artar; öğünün yanında birkaç kaşık meyve püresi verebilirsiniz.",
            emoji = "🥣"
        ),
        BabyRecipe(
            id = "tavuklu_kabak_puresi",
            title = "Tavuklu Kabak Püresi",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "25 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği",
            textureStyle = "Pürüzsüz Püre",
            tags = listOf("Protein Kaynağı", "Demir Kaynağı", "Glutensiz"),
            ingredients = listOf(
                RecipeIngredient("Tavuk göğsü (derisiz)", "40 gram", "🍗"),
                RecipeIngredient("Yeşil kabak", "1/2 adet", "🥒"),
                RecipeIngredient("Patates", "1 küçük adet", "🥔"),
                RecipeIngredient("Su", "1 su bardağı", "💧")
            ),
            instructions = listOf(
                "Tavuğu küçük parçalara bölüp suyla 15 dakika haşlayın.",
                "Soyulmuş patates ve kabağı ekleyip 10 dakika daha pişirin.",
                "Tavuğun içinin tamamen piştiğinden emin olun.",
                "Hepsini pişirme suyuyla birlikte pürüzsüz olana kadar blenderdan geçirin."
            ),
            doctorTip = "İpucu: Et ve tavuk, 6. aydan sonra azalan demir depolarını desteklemek için ilk haftalardan itibaren önerilir.",
            emoji = "🍗"
        ),
        BabyRecipe(
            id = "bezelyeli_patates_puresi",
            title = "Bezelyeli Patates Püresi",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "20 dk",
            servings = "2 porsiyon",
            mealType = "Akşam yemeği",
            textureStyle = "Pürüzsüz Püre",
            tags = listOf("Bitkisel Protein", "Lif Kaynağı", "Glutensiz"),
            ingredients = listOf(
                RecipeIngredient("Bezelye", "3 yemek kaşığı", "🫛"),
                RecipeIngredient("Patates", "1 küçük adet", "🥔"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Patatesi soyup doğrayın ve bezelyeyle birlikte 15 dakika buharda pişirin.",
                "Bezelye kabuklarının kalmaması için püreyi süzgeçten geçirin.",
                "Pişirme suyuyla kıvamını ayarlayın.",
                "Ilıyınca zeytinyağını ekleyip servis edin."
            ),
            doctorTip = "İpucu: İlk haftalarda bezelye kabuğu bebeği öğürtebilir; süzgeçten geçirmek pürüzsüz bir kıvam sağlar.",
            emoji = "🫛"
        ),
        BabyRecipe(
            id = "karnabaharli_balkabagi",
            title = "Karnabaharlı Bal Kabağı Püresi",
            ageMonths = 6,
            ageLabel = "6+ Ay",
            prepTime = "20 dk",
            servings = "2 porsiyon",
            mealType = "Akşam yemeği",
            textureStyle = "İpeksi Püre",
            tags = listOf("A Vitamini", "C Vitamini", "Doğal Tatlı"),
            ingredients = listOf(
                RecipeIngredient("Bal kabağı", "1 dilim (100 gram)", "🎃"),
                RecipeIngredient("Karnabahar çiçeği", "3-4 adet", "🥦"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Bal kabağını soyup küp küp doğrayın, karnabaharı küçük çiçeklere ayırın.",
                "Sebzeleri 12-15 dakika, çatalla kolayca ezilene kadar buharda pişirin.",
                "Pürüzsüz bir kıvam için blenderdan geçirin.",
                "Ilıyınca zeytinyağını ekleyin."
            ),
            doctorTip = "İpucu: Karnabahar gaz yapabilir; ilk denemede küçük bir porsiyonla başlayın.",
            emoji = "🎃"
        ),
        BabyRecipe(
            id = "somonlu_patates_ezmesi",
            title = "Somonlu Patates Ezmesi",
            ageMonths = 7,
            ageLabel = "7+ Ay",
            prepTime = "20 dk",
            servings = "2 porsiyon",
            mealType = "Akşam yemeği",
            textureStyle = "Pütürlü Ezme",
            tags = listOf("Omega-3", "Protein Kaynağı", "D Vitamini"),
            ingredients = listOf(
                RecipeIngredient("Somon fileto (kılçıksız)", "40 gram", "🐟"),
                RecipeIngredient("Patates", "1 küçük adet", "🥔"),
                RecipeIngredient("Dereotu", "1 dal", "🌿"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Patatesi soyup doğrayın ve 12 dakika buharda pişirin.",
                "Somonu patatesin üstüne koyup 8 dakika, tamamen pişene kadar buharda pişirin.",
                "Somonu parmaklarınızla didikleyip kılçık kalmadığını kontrol edin.",
                "Patates, somon, ince kıyılmış dereotu ve zeytinyağını çatalla pütürlü ezin."
            ),
            doctorTip = "İpucu: Balık yaygın bir alerjendir; ilk denemeden sonra 3 gün bebeğinizi izleyin. Kılıç ve köpek balığı gibi cıvası yüksek balıkları vermeyin.",
            emoji = "🐟"
        ),
        BabyRecipe(
            id = "ispanakli_pirinc_lapasi",
            title = "Ispanaklı Pirinç Lapası",
            ageMonths = 7,
            ageLabel = "7+ Ay",
            prepTime = "25 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği",
            textureStyle = "Yumuşak Lapa",
            tags = listOf("Demir Kaynağı", "Folat", "Glutensiz"),
            ingredients = listOf(
                RecipeIngredient("Pirinç", "2 yemek kaşığı", "🍚"),
                RecipeIngredient("Ispanak yaprağı", "1 avuç", "🥬"),
                RecipeIngredient("Doğal ev yoğurdu", "2 yemek kaşığı", "🥛"),
                RecipeIngredient("Su", "1,5 su bardağı", "💧")
            ),
            instructions = listOf(
                "Pirinci yıkayıp suyla kısık ateşte 15 dakika, iyice yumuşayana kadar pişirin.",
                "Ispanağı iyice yıkayıp ince kıyın ve tencereye ekleyip 5 dakika pişirin.",
                "Lapayı çatalla ezin ya da kısa süre blenderdan geçirin.",
                "Ilıyınca yoğurdu ekleyip karıştırın."
            ),
            doctorTip = "İpucu: Ispanak nitrat içerir; pişmiş ıspanaklı yemeği bekletip tekrar ısıtmayın, taze hazırlayın.",
            emoji = "🥬"
        ),
        BabyRecipe(
            id = "elmali_tarcinli_yulaf",
            title = "Elmalı Tarçınlı Yulaf Lapası",
            ageMonths = 7,
            ageLabel = "7+ Ay",
            prepTime = "10 dk",
            servings = "1 porsiyon",
            mealType = "Kahvaltı",
            textureStyle = "Yumuşak Lapa",
            tags = listOf("Lif Kaynağı", "Doğal Tatlı", "Hızlı & Kolay"),
            ingredients = listOf(
                RecipeIngredient("Bebek yulafı", "3 yemek kaşığı", "🌾"),
                RecipeIngredient("Elma", "1/2 adet", "🍎"),
                RecipeIngredient("Tarçın", "1 tutam", "🪵"),
                RecipeIngredient("Su", "1/2 su bardağı", "💧")
            ),
            instructions = listOf(
                "Elmayı soyup rendeleyin.",
                "Yulaf, elma ve suyu kısık ateşte 6-7 dakika karıştırarak pişirin.",
                "Bir tutam tarçın ekleyip karıştırın.",
                "Ilıtıp bebeğinizin alıştığı kıvamda servis edin."
            ),
            doctorTip = "İpucu: Tarçın çok az miktarda kullanılmalıdır; baharatlar tuz ve şekerin yerine lezzet katmanın güvenli bir yoludur.",
            emoji = "🍎"
        ),
        BabyRecipe(
            id = "dana_kiymali_sebze_ezmesi",
            title = "Dana Kıymalı Sebze Ezmesi",
            ageMonths = 7,
            ageLabel = "7+ Ay",
            prepTime = "30 dk",
            servings = "2 porsiyon",
            mealType = "Akşam yemeği",
            textureStyle = "Pütürlü Ezme",
            tags = listOf("Demir Kaynağı", "Protein Kaynağı", "Çinko"),
            ingredients = listOf(
                RecipeIngredient("Az yağlı dana kıyma", "40 gram", "🥩"),
                RecipeIngredient("Havuç", "1/2 adet", "🥕"),
                RecipeIngredient("Patates", "1 küçük adet", "🥔"),
                RecipeIngredient("Su", "1 su bardağı", "💧")
            ),
            instructions = listOf(
                "Kıymayı tencerede suyla birlikte topaklanmaması için karıştırarak pişirmeye başlayın.",
                "Küçük doğranmış havuç ve patatesi ekleyin.",
                "Kısık ateşte 20 dakika, et tamamen pişip sebzeler yumuşayana kadar pişirin.",
                "Çatalla pütürlü bir kıvamda ezin."
            ),
            doctorTip = "İpucu: 7. aydan itibaren pütürlü kıvamlara geçmek çiğneme becerisini ve ileride yeni dokuları kabul etmeyi destekler.",
            emoji = "🥩"
        ),
        BabyRecipe(
            id = "bebek_humusu",
            title = "Tuzsuz Bebek Humusu",
            ageMonths = 8,
            ageLabel = "8+ Ay",
            prepTime = "15 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği / Ara Öğün",
            textureStyle = "Yumuşak Ezme",
            tags = listOf("Bitkisel Protein", "Demir Kaynağı", "Alerjen Tanıtımı"),
            ingredients = listOf(
                RecipeIngredient("Haşlanmış nohut (kabuksuz)", "4 yemek kaşığı", "🫘"),
                RecipeIngredient("Doğal susam tahini", "1 çay kaşığı", "🥄"),
                RecipeIngredient("Limon suyu", "Birkaç damla", "🍋"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒")
            ),
            instructions = listOf(
                "Nohutları yumuşayana kadar haşlayın ve kabuklarını ayıklayın.",
                "Nohut, tahin, limon suyu ve zeytinyağını blenderdan geçirin.",
                "Kıvamını haşlama suyuyla açın.",
                "Kaşıkla verin ya da yumuşak sebze çubuklarına sürün."
            ),
            doctorTip = "İpucu: Susam yaygın bir alerjendir. Tahini ilk kez tek başına ve az miktarda tanıtmanız önerilir.",
            emoji = "🫘"
        ),
        BabyRecipe(
            id = "sebzeli_omlet_parmaklari",
            title = "Sebzeli Fırın Omlet Parmakları",
            ageMonths = 8,
            ageLabel = "8+ Ay",
            prepTime = "20 dk",
            servings = "6 parça",
            mealType = "Kahvaltı",
            textureStyle = "BLW (Parmak Besin)",
            tags = listOf("Protein Kaynağı", "BLW Dostu", "Pratik"),
            ingredients = listOf(
                RecipeIngredient("Yumurta", "2 adet", "🥚"),
                RecipeIngredient("Rendelenmiş kabak", "2 yemek kaşığı", "🥒"),
                RecipeIngredient("Rendelenmiş havuç", "1 yemek kaşığı", "🥕"),
                RecipeIngredient("Tuzsuz beyaz peynir", "1 yemek kaşığı", "🧀")
            ),
            instructions = listOf(
                "Fırını 180 °C'ye ısıtın, küçük bir kabı yağlı kâğıtla kaplayın.",
                "Kabağın suyunu sıkın; yumurta, sebzeler ve peyniri çırpın.",
                "Karışımı kaba döküp 15 dakika, ortası tamamen pişene kadar pişirin.",
                "Ilıyınca bebeğin avucuna sığacak parmak boyunda dilimleyin."
            ),
            doctorTip = "İpucu: Bebeklere yumurta her zaman iyice pişmiş olarak verilmelidir; akışkan sarı ve az pişmiş omlet uygun değildir.",
            emoji = "🍳"
        ),
        BabyRecipe(
            id = "yumusak_mercimek_koftesi",
            title = "Yumuşak Tuzsuz Mercimek Köftesi",
            ageMonths = 8,
            ageLabel = "8+ Ay",
            prepTime = "35 dk",
            servings = "6 adet",
            mealType = "Akşam yemeği",
            textureStyle = "BLW (Parmak Besin)",
            tags = listOf("Bitkisel Protein", "BLW Dostu", "Demir Kaynağı"),
            ingredients = listOf(
                RecipeIngredient("Kırmızı mercimek", "1/4 su bardağı", "🫘"),
                RecipeIngredient("İnce bulgur", "2 yemek kaşığı", "🌾"),
                RecipeIngredient("Maydanoz", "Birkaç dal", "🌿"),
                RecipeIngredient("Soğuk sıkım sızma zeytinyağı", "1 tatlı kaşığı", "🫒"),
                RecipeIngredient("Su", "1 su bardağı", "💧")
            ),
            instructions = listOf(
                "Mercimeği suyla 15 dakika, suyunu çekip dağılana kadar pişirin.",
                "Ocaktan alıp bulguru ekleyin, kapağı kapalı 15 dakika demlendirin.",
                "İnce kıyılmış maydanoz ve zeytinyağını ekleyip yoğurun.",
                "Bebeğin tutabileceği uzunlukta yumuşak köfteler şekillendirin."
            ),
            doctorTip = "İpucu: Köfteler parmakla bastırınca kolayca ezilecek yumuşaklıkta olmalıdır; bu, boğulma riskini azaltır.",
            emoji = "🧆"
        ),
        BabyRecipe(
            id = "tavuklu_sebzeli_bulgur",
            title = "Tavuklu Sebzeli Yumuşak Bulgur",
            ageMonths = 8,
            ageLabel = "8+ Ay",
            prepTime = "30 dk",
            servings = "2 porsiyon",
            mealType = "Öğle yemeği",
            textureStyle = "Yumuşak Taneli Çorba",
            tags = listOf("Protein Kaynağı", "Lif Kaynağı", "Aile Sofrası"),
            ingredients = listOf(
                RecipeIngredient("Tavuk göğsü (derisiz)", "40 gram", "🍗"),
                RecipeIngredient("İnce bulgur", "2 yemek kaşığı", "🌾"),
                RecipeIngredient("Kapya biber", "1/4 adet", "🫑"),
                RecipeIngredient("Domates", "1/2 adet", "🍅"),
                RecipeIngredient("Su", "1,5 su bardağı", "💧")
            ),
            instructions = listOf(
                "Tavuğu küçük doğrayıp suyla 10 dakika haşlayın.",
                "Kabuğu soyulmuş domates ve ince doğranmış biberi ekleyin.",
                "Bulguru ekleyip kısık ateşte 15 dakika, iyice yumuşayana kadar pişirin.",
                "Tavuğu didikleyip çatalla hafifçe ezerek servis edin."
            ),
            doctorTip = "İpucu: 8. aydan sonra ailenin tuzsuz yemeklerinden bebeğe ayırmak, sofraya katılımı ve yeni tatları kabulü kolaylaştırır.",
            emoji = "🍲"
        )
    )
}
