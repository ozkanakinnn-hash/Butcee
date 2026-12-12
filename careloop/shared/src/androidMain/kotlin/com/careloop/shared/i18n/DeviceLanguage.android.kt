package com.careloop.shared.i18n

actual fun deviceLanguageTag(): String = java.util.Locale.getDefault().toLanguageTag()
