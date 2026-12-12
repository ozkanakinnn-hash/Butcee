package com.careloop.shared.data

private val rnd = java.security.SecureRandom()

actual fun secureRandomInt(bound: Int): Int = rnd.nextInt(bound)
