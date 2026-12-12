@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.careloop.shared

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.careloop.shared.data.AuthPreferencesRepository
import com.careloop.shared.i18n.LocalStrings
import com.careloop.shared.i18n.LocalizationManager
import com.careloop.shared.model.UiMode
import com.careloop.shared.platform.Context
import com.careloop.shared.ui.MainCareLoopScaffold
import com.careloop.shared.ui.components.CareLoopTab
import com.careloop.shared.ui.theme.CareLoopTheme
import com.careloop.shared.ui.viewmodel.GuestCareLoopViewModel
import com.careloop.shared.ui.viewmodel.UiState
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlin.test.Test

/** Onboarding sonrası ana ekranlar her sekme ve arayüz modunda çökmeden açılmalı (iOS'ta ViewModel fabrikası vb.). */
@OptIn(ExperimentalTestApi::class)
class MainScreensSmokeTest {
    @Test
    fun allTabsAndModesCompose() {
        if (System.getenv("SHOTS_FBJAR") == null) return // JVM: yalnız düzeltilmiş firebase-java-sdk ile
        kotlinx.coroutines.Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher())
        val strings = runBlocking { LocalizationManager.loadStrings("tr") }
        for (mode in UiMode.entries) for (tab in CareLoopTab.entries) runComposeUiTest {
            val vm = GuestCareLoopViewModel(AuthPreferencesRepository(Context()), { "" })
            vm.completeOnboarding("Ayşe", "12.04.1956", "", "Aile", mode.name, "tr", false, "light")
            val owner = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
            setContent {
                CompositionLocalProvider(LocalStrings provides strings, LocalViewModelStoreOwner provides owner) {
                    val ui by vm.uiState.collectAsState()
                    CareLoopTheme(themeMode = "light", uiMode = mode) {
                        MainCareLoopScaffold(
                            state = (ui as UiState.Success).data, currentUid = GuestCareLoopViewModel.GUEST_UID,
                            userDisplayName = "Ayşe", userEmail = "", hasChildPin = false, uiMode = mode,
                            themeMode = "light", use24Hour = true, tempUnit = "C", glucoseUnit = "mg/dL", weightUnit = "kg",
                            followDeviceLocale = false, aiConsentAccepted = false, onAcceptAiConsent = {},
                            snackbarHostState = remember { SnackbarHostState() }, initialDeepLink = null, vm = vm,
                            onSignOut = {}, initialTab = tab
                        )
                    }
                }
            }
            waitForIdle()
        }
    }
}
