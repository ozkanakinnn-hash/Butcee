package com.careloop.shared.model

import com.google.firebase.Timestamp

/** Android'deki `timestamp.toDate().time` karşılığı (iOS'ta java.util.Date yok). */
val Timestamp.epochMillis: Long get() = seconds * 1000L + nanoseconds / 1_000_000

/** Android'deki `Timestamp(Date(ms))` karşılığı. */
fun timestampOfMillis(ms: Long): Timestamp = Timestamp(ms.floorDiv(1000L), (ms.mod(1000L) * 1_000_000).toInt())
