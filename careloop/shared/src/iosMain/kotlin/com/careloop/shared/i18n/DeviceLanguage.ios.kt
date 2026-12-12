package com.careloop.shared.i18n

import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

actual fun deviceLanguageTag(): String = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
