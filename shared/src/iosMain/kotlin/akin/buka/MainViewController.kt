@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package akin.buka

import akin.buka.platform.Platform
import akin.buka.platform.Sfx
import akin.buka.platform.Shop
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.setActive
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSLog
import platform.Foundation.NSLocale
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.preferredLanguages
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

class IosPlatform(override val shop: Shop) : Platform {
  private val dir = NSHomeDirectory() + "/Library/Application Support"
  init {
    NSFileManager.defaultManager.createDirectoryAtPath(dir, true, null, null)
    // Ambient: telefon sessizdeyse oyun da susar, arkada çalan müziği kesmez
    AVAudioSession.sharedInstance().run { setCategory(AVAudioSessionCategoryAmbient, null); setActive(true, null) }
  }
  override val language get() = (NSLocale.preferredLanguages.firstOrNull() as? String ?: "en").substringBefore('-')
  override val reduceMotion get() = UIAccessibilityIsReduceMotionEnabled()
  override fun read(name: String): String? = NSString.stringWithContentsOfFile("$dir/$name", NSUTF8StringEncoding, null)
  override fun write(name: String, text: String) { NSString.create(string = text).writeToFile("$dir/$name", true, NSUTF8StringEncoding, null) }

  private val players = HashMap<Sfx, AVAudioPlayer>()
  override fun loadSound(sfx: Sfx, wav: ByteArray) {
    val data = wav.usePinned { NSData.create(bytes = it.addressOf(0), length = wav.size.toULong()) }
    AVAudioPlayer(data = data, error = null).let { it.prepareToPlay(); players[sfx] = it; if (it.duration <= 0.0) NSLog("BUKA_SES yüklenemedi") }
  }
  override fun play(sfx: Sfx) { players[sfx]?.run { currentTime = 0.0; numberOfLoops = 0; if (!play()) NSLog("BUKA_SES çalmadı") } }
  override fun loop(sfx: Sfx, on: Boolean) { players[sfx]?.run { if (on) { numberOfLoops = -1; play() } else pause() } }
  override fun stopAll() { loop(Sfx.PEN, false); loop(Sfx.MARKER, false) }
  override fun openUrl(url: String) { NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null) } }
}

/** [shop] Swift tarafındaki StoreKit köprüsüdür (iosApp/iosApp/Store.swift). */
fun MainViewController(shop: Shop): UIViewController { val platform = IosPlatform(shop); return ComposeUIViewController { BukaApp(platform) } }
