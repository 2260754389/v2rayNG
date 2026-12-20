package com.v2ray.ang.ui.mobile.main

import android.os.Debug
import java.io.File

/**
 * Best-effort runtime instrumentation checks.
 *
 * These checks are deliberately limited to strong, well-known indicators. They are
 * not a guarantee against a privileged attacker and may not detect a concealed hook.
 */
internal object NightGlowSecurity {
    private val suspiciousPaths = listOf(
        "/data/local/tmp/frida-server",
        "/data/local/tmp/re.frida.server",
        "/data/adb/lspd",
        "/data/adb/modules/zygisk_lsposed",
        "/system/framework/XposedBridge.jar"
    )

    private val suspiciousMapMarkers = listOf(
        "frida", "gum-js-loop", "gadget", "xposed", "lsposed", "substrate"
    )

    fun isCompromisedRuntime(): Boolean {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) return true
        if (suspiciousPaths.any { File(it).exists() }) return true
        if (hasTracer()) return true
        return hasKnownInstrumentationMapping()
    }

    private fun hasTracer(): Boolean = try {
        File("/proc/self/status").useLines { lines ->
            lines.firstOrNull { it.startsWith("TracerPid:") }
                ?.substringAfter(':')
                ?.trim()
                ?.let { it != "0" } ?: false
        }
    } catch (_: Exception) {
        false
    }

    private fun hasKnownInstrumentationMapping(): Boolean = try {
        File("/proc/self/maps").useLines { lines ->
            lines.any { line ->
                val normalized = line.lowercase()
                suspiciousMapMarkers.any { marker -> normalized.contains(marker) }
            }
        }
    } catch (_: Exception) {
        false
    }
}
