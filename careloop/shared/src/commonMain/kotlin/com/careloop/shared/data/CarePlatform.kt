package com.careloop.shared.data

/**
 * Veri katmanının platforma bağlı ihtiyaçları. iOS uygulaması açılışta bunları doldurur
 * (bağlantı durumu, yerel bildirim iptali, önbellek temizliği).
 */
object CarePlatform {
    /** Cihaz çevrimiçi mi? (iOS: NWPathMonitor). Bilinmiyorsa true. */
    var isOnline: () -> Boolean = { true }
    var cancelMedicationReminders: (medicationId: String) -> Unit = {}
    var cancelAppointmentReminders: (appointmentId: String) -> Unit = {}
    /** Hesap silinince yerel bildirim belirteci, gizlilik ve hatırlatma kayıtlarını temizler. */
    var clearLocalCaches: () -> Unit = {}
}

/** Kriptografik güvenli rastgele tam sayı, [0, bound). */
expect fun secureRandomInt(bound: Int): Int

object Log {
    fun e(tag: String, msg: String) = println("E/$tag: $msg")
    fun w(tag: String, msg: String) = println("W/$tag: $msg")
    fun d(tag: String, msg: String) = println("D/$tag: $msg")
    fun e(tag: String, msg: String, t: Throwable?) = println("E/$tag: $msg (${t?.let { it::class.simpleName }})")
    fun w(tag: String, msg: String, t: Throwable?) = println("W/$tag: $msg (${t?.let { it::class.simpleName }})")
}

/** java Throwable.localizedMessage karşılığı. */
val Throwable.localizedMessage: String? get() = message
class SecurityException(message: String? = null) : RuntimeException(message)
