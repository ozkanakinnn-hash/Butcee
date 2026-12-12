// PORT-MANUAL
package com.careloop.shared.ui.screens

import com.careloop.shared.model.*
import com.careloop.shared.logic.*
import com.careloop.shared.i18n.*
import com.careloop.shared.data.*
import com.careloop.shared.compat.*
import com.careloop.shared.security.*
import com.careloop.shared.family.*
import com.careloop.shared.reports.*
import com.careloop.shared.platform.*
import com.careloop.shared.ui.*
import com.careloop.shared.ui.components.*
import com.careloop.shared.ui.theme.*
import com.careloop.shared.ui.viewmodel.*
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.painterResource
import careloop.shared.generated.resources.Res
import careloop.shared.generated.resources.img_careloop_hero_1796761294841
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun WelcomeAuthScreen(
    currentLanguageCode: String,
    followDeviceLocale: Boolean,
    isSigningIn: Boolean,
    authError: String?,
    onSelectLanguage: (String, Boolean) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onAppleSignInClick: (() -> Unit)? = null,
    onGuestSignInClick: () -> Unit = {}
) {
    val strings = LocalStrings.current
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    val currentLang = LanguageRegistry.byCode(currentLanguageCode)

    Scaffold { padding ->
        CareLoopAtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = { showLanguagePicker = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("welcome_language_button")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = strings.get("select_language"))
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "${currentLang.flagEmoji} ${currentLang.nativeName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    CareLoopInfinityLogo(size = 76.dp)

                    Text(
                        text = strings.get("app_name"),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.get("brand_tagline"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )

                    Image(
                        painter = painterResource(Res.drawable.img_careloop_hero_1796761294841),
                        contentDescription = strings.get("brand_tagline"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )

                    Text(
                        text = strings.get("welcome_subtitle"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    CareLoopCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            FeatureBulletRow(Icons.Filled.Medication, strings.get("feature_smart_meds"))
                            FeatureBulletRow(Icons.Filled.CalendarMonth, strings.get("feature_appointments"))
                            FeatureBulletRow(Icons.Filled.Favorite, strings.get("feature_vitals"))
                            FeatureBulletRow(Icons.Filled.FamilyRestroom, strings.get("feature_family"))
                        }
                    }

                    if (!authError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onGoogleSignInClick,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(strings.get("auth_signing_in"))
                        } else {
                            Text(
                                text = strings.get("sign_in_google"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.size(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    }

                    if (onAppleSignInClick != null) {
                        // Apple yönergesi: siyah zemin, beyaz yazı
                        Button(
                            onClick = onAppleSignInClick,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("apple_sign_in_button")
                        ) {
                            Text(text = "\uF8FF  " + strings.get("sign_in_apple"), style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = onGuestSignInClick,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("guest_sign_in_button")
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = strings.get("guest_sign_in"),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Text(
                        text = strings.get("guest_mode_notice"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = strings.get("auth_privacy_note"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguagePickerSheet(
            currentLanguageCode = currentLanguageCode,
            followDeviceLocale = followDeviceLocale,
            onSelect = { code, follow ->
                onSelectLanguage(code, follow)
                showLanguagePicker = false
            },
            onDismiss = { showLanguagePicker = false }
        )
    }
}

@Composable
private fun FeatureBulletRow(icon: ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun OnboardingFlowScreen(
    initialName: String,
    initialPhotoUrl: String,
    currentLanguageCode: String,
    followDeviceLocale: Boolean,
    themeMode: String,
    isBusy: Boolean,
    onSelectLanguage: (String, Boolean) -> Unit,
    onCompleteOnboarding: (
        displayName: String,
        birthDate: String,
        photoUri: String,
        familyName: String,
        uiMode: String
    ) -> Unit
) {
    val strings = LocalStrings.current
    var step by rememberSaveable { mutableStateOf(0) }
    var selectedMode by rememberSaveable { mutableStateOf(UiMode.STANDARD.value) }
    var purpose by rememberSaveable { mutableStateOf(OnboardingPurpose.SELF) }
    val onboardingContext = LocalContext.current
    var fullName by rememberSaveable { mutableStateOf(initialName) }
    // Ad Apple/Google'dan geç gelirse, kullanıcı henüz yazmadıysa doldur
    LaunchedEffect(initialName) { if (fullName.isBlank() && initialName.isNotBlank()) fullName = initialName }
    var birthDate by rememberSaveable { mutableStateOf("") }
    var familyName by rememberSaveable { mutableStateOf(strings.get("default_family_name")) }
    var photoUri by rememberSaveable { mutableStateOf(initialPhotoUrl) }
    var showLangSheet by rememberSaveable { mutableStateOf(false) }

    val pickPhoto: () -> Unit = { Host.bridge?.pickImage { path -> if (path != null) photoUri = path } }

    if (step == 1) {
        BackHandler { step = 0 }
    }

    Scaffold { padding ->
        CareLoopAtmosphericBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CareLoopInfinityLogo(size = 40.dp)
                        TextButton(
                            onClick = { showLangSheet = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_lang_button")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = strings.get("select_language"))
                            Spacer(Modifier.size(6.dp))
                            Text(
                                LanguageRegistry.byCode(currentLanguageCode).nativeName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (step == 0) {
                        Text(
                            text = strings.get("onboarding_purpose_title"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        listOf(
                            OnboardingPurpose.SELF to "onboarding_purpose_self",
                            OnboardingPurpose.CAREGIVER to "onboarding_purpose_caregiver",
                            OnboardingPurpose.BOTH to "onboarding_purpose_both"
                        ).forEach { (value, key) ->
                            FilterChip(
                                selected = purpose == value,
                                onClick = { purpose = value },
                                label = { Text(strings.get(key), modifier = Modifier.padding(vertical = 8.dp)) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("onboarding_purpose_$value")
                            )
                        }
                        if (purpose != OnboardingPurpose.SELF) {
                            Text(
                                text = strings.get("onboarding_purpose_caregiver_hint"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = strings.get("choose_ui_mode_title"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = strings.get("choose_ui_mode_subtitle"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        UiModeSelectionCard(
                            title = strings.get("mode_simple"),
                            description = strings.get("mode_simple_desc"),
                            icon = Icons.Filled.Elderly,
                            selected = selectedMode == UiMode.SIMPLE.value,
                            testTag = "ui_mode_simple_card",
                            onClick = { selectedMode = UiMode.SIMPLE.value }
                        )
                        UiModeSelectionCard(
                            title = strings.get("mode_standard"),
                            description = strings.get("mode_standard_desc"),
                            icon = Icons.Filled.Person,
                            selected = selectedMode == UiMode.STANDARD.value,
                            testTag = "ui_mode_standard_card",
                            onClick = { selectedMode = UiMode.STANDARD.value }
                        )
                        UiModeSelectionCard(
                            title = strings.get("mode_child"),
                            description = strings.get("mode_child_desc"),
                            icon = Icons.Filled.ChildCare,
                            selected = selectedMode == UiMode.CHILD.value,
                            testTag = "ui_mode_child_card",
                            onClick = { selectedMode = UiMode.CHILD.value }
                        )

                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { step = 1 },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("onboarding_next_button")
                        ) {
                            Text(strings.get("next"), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.size(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Text(
                            text = strings.get("create_profile_title"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CareLoopAvatar(photoUri = photoUri, name = fullName, size = 72.dp)
                            OutlinedButton(
                                onClick = {
                                    pickPhoto()
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_photo_button")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text(strings.get("choose_photo"))
                            }
                        }

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(strings.get("full_name")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                        )

                        OutlinedTextField(
                            value = birthDate,
                            onValueChange = { birthDate = it },
                            label = { Text(strings.get("birth_date")) },
                            placeholder = { Text("1965-04-12") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_birthdate_input")
                        )

                        OutlinedTextField(
                            value = familyName,
                            onValueChange = { familyName = it },
                            label = { Text(strings.get("family_space_name")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_family_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { step = 0 },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("onboarding_back_button")
                            ) {
                                Text(strings.get("back"))
                            }
                            Button(
                                onClick = {
                                    OnboardingPurpose.save(onboardingContext, purpose)
                                    onCompleteOnboarding(
                                        fullName.ifBlank { initialName.ifBlank { "Member" } },
                                        birthDate,
                                        photoUri,
                                        familyName,
                                        selectedMode
                                    )
                                },
                                enabled = !isBusy && fullName.isNotBlank(),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.weight(1.4f).heightIn(min = 54.dp).testTag("onboarding_complete_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Text(strings.get("complete_setup"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLangSheet) {
        LanguagePickerSheet(
            currentLanguageCode = currentLanguageCode,
            followDeviceLocale = followDeviceLocale,
            onSelect = { code, follow ->
                onSelectLanguage(code, follow)
                showLangSheet = false
            },
            onDismiss = { showLangSheet = false }
        )
    }
}

@Composable
fun UiModeSelectionCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    currentLanguageCode: String,
    followDeviceLocale: Boolean,
    onSelect: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var followDevice by rememberSaveable { mutableStateOf(followDeviceLocale) }
    var chosenCode by rememberSaveable { mutableStateOf(currentLanguageCode) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.get("select_language"), style = MaterialTheme.typography.headlineMedium)
            Text(strings.get("choose_app_language"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.get("follow_device_language"), style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = followDevice,
                    onCheckedChange = {
                        followDevice = it
                        if (it) {
                            chosenCode = LanguageRegistry.detectDeviceLanguage().code
                        }
                    },
                    modifier = Modifier.testTag("follow_device_language_switch")
                )
            }

            LanguageRegistry.supportedLanguages.forEach { lang ->
                val isSelected = !followDevice && chosenCode == lang.code
                Surface(
                    onClick = {
                        followDevice = false
                        chosenCode = lang.code
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("lang_option_${lang.code}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${lang.flagEmoji}  ${lang.nativeName}", style = MaterialTheme.typography.titleSmall)
                        if (isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Button(
                onClick = { onSelect(chosenCode, followDevice) },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 8.dp).testTag("save_language_button")
            ) {
                Text(strings.get("save"))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
