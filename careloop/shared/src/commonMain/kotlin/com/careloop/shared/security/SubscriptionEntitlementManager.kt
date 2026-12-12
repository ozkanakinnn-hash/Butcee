package com.careloop.shared.security

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*

enum class EffectivePlanState {
    FREE,
    SERVER_TRIAL_ACTIVE,
    TRIAL_EXPIRED,
    PREMIUM_ACTIVE,
    SUBSCRIPTION_EXPIRED
}

data class SubscriptionEntitlementSnapshot(
    val planState: EffectivePlanState,
    val hasServerVerifiedPlusAccess: Boolean,
    val platform: String,
    val expiresAtEpochMs: Long?,
    val trialAlreadyConsumed: Boolean
)

/**
 * Evaluates subscription and trial entitlements exclusively from server-managed fields.
 * Client UI/prefs never grant Premium or restart trials locally.
 */
object SubscriptionEntitlementManager {

    fun evaluate(account: UserAccount?, nowEpochMs: Long = System.currentTimeMillis()): SubscriptionEntitlementSnapshot {
        if (account == null) {
            return SubscriptionEntitlementSnapshot(
                planState = EffectivePlanState.FREE,
                hasServerVerifiedPlusAccess = false,
                platform = "none",
                expiresAtEpochMs = null,
                trialAlreadyConsumed = false
            )
        }

        val status = account.subscriptionStatus.lowercase()
        val tier = account.subscriptionTier.lowercase()
        val trialEndMs = account.trialEndsAt?.epochMillis
        val subEndMs = account.subscriptionExpiresAt?.epochMillis
        val trialConsumed = account.trialConsumed || account.trialStartedAt != null

        if ((tier == "premium" || account.isPremium) && status in setOf("active", "grace_period")) {
            val notExpired = subEndMs == null || subEndMs > nowEpochMs
            if (notExpired) {
                return SubscriptionEntitlementSnapshot(
                    planState = EffectivePlanState.PREMIUM_ACTIVE,
                    hasServerVerifiedPlusAccess = true,
                    platform = account.subscriptionPlatform,
                    expiresAtEpochMs = subEndMs,
                    trialAlreadyConsumed = trialConsumed
                )
            }
            return SubscriptionEntitlementSnapshot(
                planState = EffectivePlanState.SUBSCRIPTION_EXPIRED,
                hasServerVerifiedPlusAccess = false,
                platform = account.subscriptionPlatform,
                expiresAtEpochMs = subEndMs,
                trialAlreadyConsumed = trialConsumed
            )
        }

        if (tier == "trial" && status == "trialing" && trialEndMs != null) {
            return if (trialEndMs > nowEpochMs) {
                SubscriptionEntitlementSnapshot(
                    planState = EffectivePlanState.SERVER_TRIAL_ACTIVE,
                    hasServerVerifiedPlusAccess = true,
                    platform = account.subscriptionPlatform.ifBlank { "server_trial" },
                    expiresAtEpochMs = trialEndMs,
                    trialAlreadyConsumed = true
                )
            } else {
                SubscriptionEntitlementSnapshot(
                    planState = EffectivePlanState.TRIAL_EXPIRED,
                    hasServerVerifiedPlusAccess = false,
                    platform = account.subscriptionPlatform.ifBlank { "server_trial" },
                    expiresAtEpochMs = trialEndMs,
                    trialAlreadyConsumed = true
                )
            }
        }

        return SubscriptionEntitlementSnapshot(
            planState = if (status == "expired") EffectivePlanState.SUBSCRIPTION_EXPIRED else EffectivePlanState.FREE,
            hasServerVerifiedPlusAccess = false,
            platform = account.subscriptionPlatform,
            expiresAtEpochMs = subEndMs ?: trialEndMs,
            trialAlreadyConsumed = trialConsumed
        )
    }
}
