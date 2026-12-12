package com.careloop.shared.data

import platform.posix.arc4random_uniform

actual fun secureRandomInt(bound: Int): Int = arc4random_uniform(bound.toUInt()).toInt()
