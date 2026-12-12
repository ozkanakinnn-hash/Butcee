// PORT-MANUAL
package com.careloop.shared.family

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.screens.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*

/** İlk kurulumda seçilen kullanım amacı; yalnız cihazda tutulur (kişisel veri değildir). */
object OnboardingPurpose {
    const val SELF = "self"
    const val CAREGIVER = "caregiver"
    const val BOTH = "both"
    private const val PREFS = "careloop_onboarding"
    private const val KEY = "purpose"
    private const val KEY_ROUTED = "purpose_routed"

    fun save(context: Context, purpose: String) {
        val prefs = KeyValueStore(PREFS)
        prefs.putString(KEY, purpose); prefs.putBoolean(KEY_ROUTED, false)
    }

    /** Bakıcı amaçlı yeni kullanıcı ilk açılışta bir kez Aile ekranına yönlendirilir. */
    fun consumeCaregiverRouting(context: Context): Boolean {
        val prefs = KeyValueStore(PREFS)
        if (prefs.getBoolean(KEY_ROUTED, true)) return false
        prefs.putBoolean(KEY_ROUTED, true)
        return (prefs.getString(KEY) ?: SELF) == CAREGIVER
    }
}
