package akin.tesrif

import akin.tesrif.platform.IosPlatform
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController { TesrifApp(IosPlatform) }
