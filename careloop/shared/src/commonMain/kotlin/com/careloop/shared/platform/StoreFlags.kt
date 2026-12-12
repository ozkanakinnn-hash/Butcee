package com.careloop.shared.platform

/**
 * iOS ilk sürümü satın almasız yayınlanır (App Review 2.1/3.1.1: satın alınamayan ücretli plan gösterilmez).
 * Apple ürünleri ve satın alma akışı hazır olunca true yapılır; abonelik/deneme mantığı değişmez, yalnız kart gizlenir.
 */
object StoreFlags {
    const val PURCHASES_ENABLED = false
}
