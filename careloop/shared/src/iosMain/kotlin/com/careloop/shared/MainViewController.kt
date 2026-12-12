package com.careloop.shared

import androidx.compose.ui.window.ComposeUIViewController
import com.careloop.shared.platform.Connectivity
import com.careloop.shared.ui.CareLoopAppRoot
import platform.UIKit.UIViewController

/** iOS giriş noktası: Swift tarafı (iOSApp.swift) bu denetleyiciyi tam ekran gösterir. */
fun MainViewController(): UIViewController {
    Connectivity.start()
    return ComposeUIViewController { CareLoopAppRoot() }
}
