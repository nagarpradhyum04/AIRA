package com.aira.delhi.core.util

import android.os.Build

object ServerConfig {
    val isEmulator: Boolean
        get() = Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.contains("emulator") ||
            Build.HARDWARE.contains("ranchu") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.PRODUCT.contains("sdk")

    val serverRootUrl: String
        get() = if (isEmulator) "http://10.0.2.2:8000" else "http://127.0.0.1:8000"

    val apiBaseUrl: String
        get() = "$serverRootUrl/api/v1/"
}
