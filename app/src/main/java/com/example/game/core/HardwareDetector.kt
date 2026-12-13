package com.example.game.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build

data class HardwareCapabilities(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val supportedAbis: List<String>,
    val is64Bit: Boolean,
    val glEsVersionHex: String,
    val supportsGlEs3: Boolean,
    val deviceModel: String,
    val recommendedProfile: GraphicsProfile
)

object HardwareDetector {
    fun detect(context: Context): HardwareCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(256L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val abis = Build.SUPPORTED_ABIS?.toList() ?: listOf("armeabi-v7a")
        val is64 = abis.any { it.contains("64") }

        val configInfo = am?.deviceConfigurationInfo
        val glVer = configInfo?.reqGlEsVersion ?: 0x20000
        val supports3 = glVer >= 0x30000
        val glHex = configInfo?.glEsVersion ?: "2.0"

        val recommended = recommendProfile(totalMb, cores, supports3)

        return HardwareCapabilities(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            cpuCores = cores,
            supportedAbis = abis,
            is64Bit = is64,
            glEsVersionHex = glHex,
            supportsGlEs3 = supports3,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            recommendedProfile = recommended
        )
    }

    fun recommendProfile(totalRamMb: Long, cpuCores: Int, supportsGlEs3: Boolean): GraphicsProfile {
        return when {
            totalRamMb <= 2350 || cpuCores <= 4 && !supportsGlEs3 -> GraphicsProfile.ULTRA_LOW
            totalRamMb <= 3500 -> GraphicsProfile.LOW
            totalRamMb <= 6400 -> GraphicsProfile.MEDIUM
            else -> GraphicsProfile.HIGH
        }
    }
}
