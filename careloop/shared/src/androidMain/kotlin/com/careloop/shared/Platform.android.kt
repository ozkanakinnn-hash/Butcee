package com.careloop.shared

actual fun platformName(): String = "Android ${android.os.Build.VERSION.RELEASE}"
