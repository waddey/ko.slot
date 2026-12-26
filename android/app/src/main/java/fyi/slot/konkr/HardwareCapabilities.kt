package fyi.slot.konkr

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import fyi.slot.konkr.ui.ConsoleStore
import java.io.File
import java.util.Locale

/**
 * Runtime CPU, GPU, OpenGL ES, RAM, and peripheral capability detector.
 * Pure `evaluate(spec)` keeps decision logic JVM-unit-testable with zero Android deps.
 */
internal object HardwareCapabilities {

    enum class PspTier(val label: String) {
        FULL_3X("Full (up to 3×)"),
        BALANCED_2X("Balanced (1×–2×)"),
        LIMITED_1X("Limited (1× Safe)"),
        UNSUPPORTED("Unsupported"),
    }

    data class DeviceSpec(
        val socName: String,
        val cpuCores: Int,
        val supportedAbis: List<String>,
        val totalRamMb: Long,
        val glesVersionHex: Int,
        val gpuRenderer: String,
        val gpuVendor: String,
        val hasVibrator: Boolean,
        val hasBluetooth: Boolean,
        val hasWifi: Boolean,
        val hasPspCore: Boolean,
    )

    data class HardwareReport(
        val spec: DeviceSpec,
        val gpuFamily: String,
        val glesLabel: String,
        val supportsArm64: Boolean,
        val supportsGles3: Boolean,
        val pspTier: PspTier,
        val recommendedPspRes: Int,
        val pspBlockReason: String?,
        val pspLimitWarning: String?,
        val isSoftwareGpu: Boolean,
    ) {
        fun warningForPspRes(scale: Int): String? {
            if (pspTier == PspTier.UNSUPPORTED) {
                return pspBlockReason ?: "PSP is not supported on this hardware."
            }
            if (scale > recommendedPspRes) {
                val gpu = spec.gpuRenderer.ifBlank { gpuFamily }
                return "Selected ${scale}× exceeds recommended ${recommendedPspRes}× for $gpu (${spec.totalRamMb} MiB RAM). Expect frame drops or high heat."
            }
            return null
        }

        fun formatSummary(): String {
            val ram = if (spec.totalRamMb > 0) "${(spec.totalRamMb + 511) / 1024} GB RAM" else "RAM ?"
            return "$gpuFamily · $glesLabel · $ram"
        }

        fun formatFullReport(): String {
            val sb = StringBuilder()
            val gpuLine = listOf(spec.gpuVendor, spec.gpuRenderer)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { gpuFamily }
            sb.appendLine("PROCESSOR & GRAPHICS")
            sb.appendLine("• SoC / Board: ${spec.socName.ifBlank { "Unknown" }}")
            sb.appendLine("• CPU Cores: ${spec.cpuCores} | ABIs: ${spec.supportedAbis.joinToString(", ")}")
            sb.appendLine("• Memory: ${if (spec.totalRamMb > 0) "${spec.totalRamMb} MiB" else "Unknown"}")
            sb.appendLine("• GPU: $gpuLine")
            sb.appendLine("• OpenGL ES: $glesLabel${if (isSoftwareGpu) " (Software!)" else ""}")
            sb.appendLine()
            sb.appendLine("FEATURE COMPATIBILITY")
            sb.appendLine("• 2D & 16-bit Cores: ${if (supportsArm64) "Supported" else "Missing arm64-v8a"}")
            sb.appendLine("• PSP (Beta / PPSSPP): ${pspTier.label}")
            if (pspTier != PspTier.UNSUPPORTED) {
                sb.appendLine("  Recommended internal res: ${recommendedPspRes}×")
            }
            pspBlockReason?.let { sb.appendLine("  Alert: $it") }
            pspLimitWarning?.let { sb.appendLine("  Note: $it") }
            sb.appendLine("• Haptics / Rumble: ${if (spec.hasVibrator) "Available" else "Not available (no vibrator)"}")
            sb.appendLine("• Wi-Fi: ${if (spec.hasWifi) "Available" else "Not detected"}")
            sb.appendLine("• Bluetooth: ${if (spec.hasBluetooth) "Available" else "Not detected"}")
            sb.appendLine()
            sb.append("SUPPORTED GPU FAMILIES: Adreno, Mali, Immortalis, Xclipse, PowerVR, Tegra (GLES 3.x primary, GLES 2.0 automatic fallback).")
            return sb.toString()
        }
    }

    fun evaluate(spec: DeviceSpec): HardwareReport {
        val major = (spec.glesVersionHex ushr 16) and 0xFFFF
        val minor = spec.glesVersionHex and 0xFFFF
        val glesLabel = if (major > 0) "OpenGL ES $major.$minor" else "Unknown"
        val supportsArm64 = spec.supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val supportsGles3 = spec.glesVersionHex >= 0x30000

        val r = (spec.gpuRenderer + " " + spec.gpuVendor).lowercase(Locale.ROOT)
        val isSoftware = r.contains("swiftshader") || r.contains("llvmpipe") || r.contains("softpipe") || r.contains("subzero")
        val gpuFamily = when {
            isSoftware -> "Software Renderer"
            r.contains("adreno") -> "Qualcomm Adreno"
            r.contains("immortalis") -> "ARM Immortalis"
            r.contains("mali") -> "ARM Mali"
            r.contains("xclipse") -> "Samsung Xclipse"
            r.contains("powervr") || r.contains("rogue") || r.contains("img") -> "PowerVR"
            r.contains("tegra") || r.contains("nvidia") -> "NVIDIA Tegra"
            r.contains("intel") -> "Intel GPU"
            spec.gpuRenderer.isNotBlank() -> spec.gpuRenderer.take(28)
            else -> "Generic GPU"
        }

        val isMidRangeGpu = gpuFamily == "PowerVR" ||
            r.contains("mali-g52") || r.contains("mali-g31") || r.contains("mali-g51") ||
            r.contains("mali-t") || r.contains("mali-4") || r.contains("adreno (tm) 5") ||
            r.contains("adreno 5") || r.contains("adreno (tm) 4") || r.contains("adreno 4") ||
            r.contains("adreno (tm) 3") || r.contains("adreno 3") || r.contains("ge8")

        val isLowRam = spec.totalRamMb in 1L..2300L
        val isMidRam = spec.totalRamMb in 2301L..3700L

        val (tier, recRes, blockReason, limitWarn) = when {
            !spec.hasPspCore -> Quad(
                PspTier.UNSUPPORTED, 1,
                "PSP core library (libppsspp_libretro.so) is not bundled in this install.",
                null,
            )
            !supportsArm64 -> Quad(
                PspTier.UNSUPPORTED, 1,
                "This device does not support 64-bit ARM (arm64-v8a), required by PSP & bundled cores.",
                null,
            )
            spec.glesVersionHex in 1 until 0x20000 -> Quad(
                PspTier.UNSUPPORTED, 1,
                "PSP requires OpenGL ES 2.0 or newer ($glesLabel detected).",
                null,
            )
            !supportsGles3 -> Quad(
                PspTier.LIMITED_1X, 1,
                null,
                "OpenGL ES 2.0 detected — PSP runs in compatibility fallback (1× + Auto Frameskip recommended).",
            )
            isSoftware -> Quad(
                PspTier.LIMITED_1X, 1,
                null,
                "Software GPU renderer detected — PSP will run slowly. Hardware GPU recommended.",
            )
            isLowRam || spec.cpuCores <= 4 -> Quad(
                PspTier.LIMITED_1X, 1,
                null,
                "Limited RAM (${spec.totalRamMb} MiB) or CPU cores (${spec.cpuCores}) — use 1× with Auto Frameskip for best stability.",
            )
            isMidRam || isMidRangeGpu -> Quad(
                PspTier.BALANCED_2X, 2,
                null,
                "Use 1×–2× resolution on $gpuFamily for smooth speed.",
            )
            else -> Quad(PspTier.FULL_3X, 3, null, null)
        }

        return HardwareReport(
            spec = spec,
            gpuFamily = gpuFamily,
            glesLabel = glesLabel,
            supportsArm64 = supportsArm64,
            supportsGles3 = supportsGles3,
            pspTier = tier,
            recommendedPspRes = recRes,
            pspBlockReason = blockReason,
            pspLimitWarning = limitWarn,
            isSoftwareGpu = isSoftware,
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun detect(context: Context): HardwareReport {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glesHex = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
        val (ramMb, _) = ConsoleStore.ramSummary()
        val soc = runCatching {
            if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { !it.isNullOrBlank() && it != "unknown" }
            else null
        }.getOrNull() ?: Build.HARDWARE.ifBlank { Build.BOARD }

        val hasVibrator = runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                    ?.defaultVibrator?.hasVibrator() == true
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.hasVibrator() == true
            }
        }.getOrDefault(false)

        val hasBt = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter != null
        }.getOrDefault(false)

        val hasWifi = runCatching {
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager != null
        }.getOrDefault(false)

        val hasPspCore = runCatching {
            File(context.applicationInfo.nativeLibraryDir, "libppsspp_libretro.so").isFile
        }.getOrDefault(false)

        val spec = DeviceSpec(
            socName = soc,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            totalRamMb = ramMb,
            glesVersionHex = glesHex,
            gpuRenderer = ConsoleStore.cachedGpuRenderer(context),
            gpuVendor = ConsoleStore.cachedGpuVendor(context),
            hasVibrator = hasVibrator,
            hasBluetooth = hasBt,
            hasWifi = hasWifi,
            hasPspCore = hasPspCore,
        )
        return evaluate(spec)
    }
}
