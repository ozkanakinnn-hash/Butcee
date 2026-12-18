package com.careloop.shared.platform

import com.careloop.shared.model.UserAccount
import com.careloop.shared.security.EffectivePlanState
import com.careloop.shared.security.SubscriptionEntitlementManager
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** App Store'daki bir abonelik ürünü (fiyat metni StoreKit'ten, yerel para biriminde gelir). */
data class StoreProduct(
    val id: String,
    val displayName: String,
    val displayPrice: String,
    /** "month" | "year" */
    val period: String,
    /** Kullanıcı ücretsiz deneme hakkına sahipse deneme süresi (gün), yoksa 0. */
    val trialDays: Int
)

sealed interface PurchaseOutcome {
    data object Success : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data object Pending : PurchaseOutcome
    data class Failed(val message: String) : PurchaseOutcome
}

/**
 * CareLoop Plus: satın alma ve hak kontrolü. Hak YALNIZCA sunucudaki kullanıcı kaydından okunur
 * (SubscriptionEntitlementManager); satın alma sonucu sunucuda Apple imzası doğrulanarak yazılır.
 */
object PlusStore {
    const val MONTHLY_ID = "com.ozkanakin.careloop.plus.monthly"
    const val YEARLY_ID = "com.ozkanakin.careloop.plus.yearly"
    val productIds = listOf(MONTHLY_ID, YEARLY_ID)

    private val _isPlus = MutableStateFlow(false)
    val isPlus: StateFlow<Boolean> = _isPlus
    private val _showPaywall = MutableStateFlow(false)
    val showPaywall: StateFlow<Boolean> = _showPaywall
    private val _products = MutableStateFlow<List<StoreProduct>>(emptyList())
    val products: StateFlow<List<StoreProduct>> = _products
    private val _expiresAtMs = MutableStateFlow<Long?>(null)
    val expiresAtMs: StateFlow<Long?> = _expiresAtMs

    /** Satın alma bu platformda açık mı (iOS köprüsü varsa). */
    val available: Boolean get() = StoreFlags.PURCHASES_ENABLED && Host.bridge != null

    fun updateFrom(account: UserAccount?) {
        val e = SubscriptionEntitlementManager.evaluate(account)
        _isPlus.value = e.planState == EffectivePlanState.PREMIUM_ACTIVE || e.planState == EffectivePlanState.SERVER_TRIAL_ACTIVE
        _expiresAtMs.value = if (_isPlus.value) e.expiresAtEpochMs else null
    }

    /** Plus gerekiyorsa satın alma ekranını açar ve false döner. Satın alma kapalıysa her şey serbesttir. */
    fun requirePlus(): Boolean {
        if (!StoreFlags.PURCHASES_ENABLED || _isPlus.value) return true
        _showPaywall.value = true
        return false
    }

    fun openPaywall() { _showPaywall.value = true }
    fun dismissPaywall() { _showPaywall.value = false }

    suspend fun loadProducts() {
        val bridge = Host.bridge ?: return
        val rows = suspendCancellableCoroutine<List<String>> { c -> bridge.storeProducts(productIds) { c.resume(it) } }
        _products.value = rows.mapNotNull { row ->
            val p = row.split('\u001F')
            if (p.size < 5) null else StoreProduct(p[0], p[1], p[2], p[3], p[4].toIntOrNull() ?: 0)
        }.sortedBy { productIds.indexOf(it.id) }
    }

    private suspend fun verifyOnServer(productId: String, jws: String): Boolean = runCatching {
        Firebase.functions.httpsCallable("verifySubscriptionPurchase")
            .invoke(mapOf("platform" to "apple_app_store", "productId" to productId, "purchaseToken" to jws))
        true
    }.getOrDefault(false)

    suspend fun purchase(productId: String): PurchaseOutcome {
        val bridge = Host.bridge ?: return PurchaseOutcome.Failed("unavailable")
        val (jws, err) = suspendCancellableCoroutine<Pair<String?, String?>> { c ->
            bridge.storePurchase(productId) { j, e -> c.resume(j to e) }
        }
        return when {
            jws != null -> if (verifyOnServer(productId, jws)) PurchaseOutcome.Success else PurchaseOutcome.Failed("verify")
            err == "cancelled" -> PurchaseOutcome.Cancelled
            err == "pending" -> PurchaseOutcome.Pending
            else -> PurchaseOutcome.Failed(err ?: "error")
        }
    }

    /** Geçerli Apple aboneliklerini sunucuya yeniden doğrulatır (yenilemeler ve "geri yükle" için). */
    suspend fun refreshEntitlements(sync: Boolean = false): Boolean {
        val bridge = Host.bridge ?: return false
        if (!StoreFlags.PURCHASES_ENABLED) return false
        if (sync) suspendCancellableCoroutine<Boolean> { c -> bridge.storeSync { c.resume(it) } }
        val rows = suspendCancellableCoroutine<List<String>> { c -> bridge.storeEntitlements { c.resume(it) } }
        var any = false
        for (row in rows) {
            val i = row.indexOf('\u001F')
            if (i <= 0) continue
            if (verifyOnServer(row.substring(0, i), row.substring(i + 1))) any = true
        }
        return any
    }
}
