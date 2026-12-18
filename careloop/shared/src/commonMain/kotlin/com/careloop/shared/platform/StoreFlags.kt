package com.careloop.shared.platform

/**
 * iOS: CareLoop Plus abonelikleri (StoreKit 2) açık; hak yalnız sunucuda doğrulanan kayıttan okunur.
 * Kapatmak için false: plan kartı gizlenir, tüm özellikler serbest kalır.
 */
object StoreFlags {
    const val PURCHASES_ENABLED = true
}
