package com.v2ray.ang.license

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.LogUtil
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.HttpURLConnection.HTTP_OK
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/**
 * Owns NightGlow's server-issued one-hour license state.
 *
 * One MMKV value is shared with :daemon through MMKV's multi-process storage. Remaining
 * time uses the server timestamp and elapsedRealtime, never the device wall clock. A reboot
 * invalidates the cached baseline until the server confirms the token again.
 */
enum class ActivationError { INVALID_CARD, ALREADY_USED, NETWORK, GENERAL }

object NightGlowLicenseManager {
    private const val API_BASE = "https://vpn.5v5.ca"
    private const val STORAGE_KEY = "nightglow_license_state"

    data class Snapshot(
        val activated: Boolean,
        val valid: Boolean,
        val expiresAt: Long,
        val remainingSeconds: Long,
        val permanent: Boolean = false
    )

    data class ActivationResult(val snapshot: Snapshot, val error: ActivationError?)

    data class PopupSettings(
        val title: String,
        val description: String,
        val hint: String,
        val activateButton: String,
        val titleColor: String,
        val descriptionColor: String,
        val inputColor: String,
        val buttonTextColor: String,
        val successMessage: String
    )

    private fun defaultPopupSettings(context: Context) = PopupSettings(
        title = context.getString(com.v2ray.ang.R.string.nightglow_license_title),
        description = context.getString(com.v2ray.ang.R.string.nightglow_license_desc),
        hint = context.getString(com.v2ray.ang.R.string.nightglow_license_hint),
        activateButton = context.getString(com.v2ray.ang.R.string.nightglow_license_activate),
        titleColor = "#FFFFFF",
        descriptionColor = "#EAF3FF",
        inputColor = "#FFFFFF",
        buttonTextColor = "#FFFFFF",
        successMessage = "授权成功，欢迎使用夜光宝盒 VPN！"
    )

    /** Fetches public popup copy/style settings; cached values remain available offline. */
    fun fetchPopupSettings(context: Context): PopupSettings {
        val prefs = context.getSharedPreferences("nightglow_remote_settings", Context.MODE_PRIVATE)
        val fallback = defaultPopupSettings(context)
        fun fromJson(json: JSONObject) = PopupSettings(
            title = json.optString("title", fallback.title).ifBlank { fallback.title },
            description = json.optString("description", fallback.description).ifBlank { fallback.description },
            hint = json.optString("hint", fallback.hint).ifBlank { fallback.hint },
            activateButton = json.optString("activate_button", fallback.activateButton).ifBlank { fallback.activateButton },
            titleColor = safeHex(json.optString("title_color"), fallback.titleColor),
            descriptionColor = safeHex(json.optString("description_color"), fallback.descriptionColor),
            inputColor = safeHex(json.optString("input_color"), fallback.inputColor),
            buttonTextColor = safeHex(json.optString("button_text_color"), fallback.buttonTextColor),
            successMessage = json.optString("success_message", fallback.successMessage)
                .ifBlank { fallback.successMessage }
        )
        val cached = runCatching {
            prefs.getString("popup_json", null)?.let(::JSONObject)?.let(::fromJson)
        }.getOrNull()
        return try {
            val connection = (URL("$API_BASE/api/app-settings").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("Accept", "application/json")
            }
            val remote = try {
                if (connection.responseCode != HTTP_OK) null
                else connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            } finally {
                connection.disconnect()
            }
            val settings = remote?.takeIf { it.optBoolean("ok") }?.optJSONObject("settings")?.let(::fromJson)
            if (settings != null) {
                val json = JSONObject()
                    .put("title", settings.title)
                    .put("description", settings.description)
                    .put("hint", settings.hint)
                    .put("activate_button", settings.activateButton)
                    .put("title_color", settings.titleColor)
                    .put("description_color", settings.descriptionColor)
                    .put("input_color", settings.inputColor)
                    .put("button_text_color", settings.buttonTextColor)
                    .put("success_message", settings.successMessage)
                prefs.edit().putString("popup_json", json.toString()).apply()
                settings
            } else cached ?: fallback
        } catch (_: Exception) {
            cached ?: fallback
        }
    }

    data class MarqueeSettings(
        val enabled: Boolean,
        val text: String,
        val color: String,
        val fontSize: Int,
        val speed: String
    )

    /** Fetches the top-banner settings and keeps the last valid values for offline use. */
    fun fetchMarqueeSettings(context: Context): MarqueeSettings {
        val prefs = context.getSharedPreferences("nightglow_remote_settings", Context.MODE_PRIVATE)
        fun parse(json: JSONObject): MarqueeSettings = MarqueeSettings(
            enabled = json.optString("marquee_enabled", "0") == "1",
            text = json.optString("marquee_text", "欢迎使用夜光宝盒 VPN！")
                .take(300).ifBlank { "欢迎使用夜光宝盒 VPN！" },
            color = safeHex(json.optString("marquee_color"), "#FFFFFF"),
            fontSize = json.optInt("marquee_font_size", 14).coerceIn(12, 24),
            speed = json.optString("marquee_speed", "normal")
                .takeIf { it in setOf("slow", "normal", "fast") } ?: "normal"
        )
        val cached = runCatching {
            prefs.getString("marquee_json", null)?.let(::JSONObject)?.let(::parse)
        }.getOrNull()
        return try {
            val connection = (URL("$API_BASE/api/app-settings").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("Accept", "application/json")
            }
            val remote = try {
                if (connection.responseCode != HTTP_OK) null
                else connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            } finally {
                connection.disconnect()
            }
            val settingsJson = remote?.takeIf { it.optBoolean("ok") }?.optJSONObject("settings")
            if (settingsJson != null) {
                val settings = parse(settingsJson)
                prefs.edit().putString(
                    "marquee_json",
                    JSONObject()
                        .put("marquee_enabled", if (settings.enabled) "1" else "0")
                        .put("marquee_text", settings.text)
                        .put("marquee_color", settings.color)
                        .put("marquee_font_size", settings.fontSize)
                        .put("marquee_speed", settings.speed)
                        .toString()
                ).apply()
                settings
            } else cached ?: MarqueeSettings(false, "欢迎使用夜光宝盒 VPN！", "#FFFFFF", 14, "normal")
        } catch (_: Exception) {
            cached ?: MarqueeSettings(false, "欢迎使用夜光宝盒 VPN！", "#FFFFFF", 14, "normal")
        }
    }

    private fun safeHex(value: String?, fallback: String): String =
        value?.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) }?.uppercase(Locale.ROOT) ?: fallback
    private val stateLock = Any()
    private data class ServerReply(val httpCode: Int, val body: JSONObject)

    internal fun calculateRemainingSeconds(
        expiresAt: Long,
        serverTime: Long,
        elapsedAt: Long,
        currentElapsed: Long
    ): Long {
        val elapsedSeconds = (currentElapsed - elapsedAt).coerceAtLeast(0L) / 1_000L
        return (expiresAt - serverTime - elapsedSeconds).coerceAtLeast(0L)
    }

    internal fun isSameBoot(savedBootCount: Int, currentBootCount: Int): Boolean =
        savedBootCount >= 0 && savedBootCount == currentBootCount

    private fun currentBootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun stableDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty()
        require(androidId.isNotBlank()) { "设备标识不可用" }
        return MessageDigest.getInstance("SHA-256")
            .digest(androidId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun readState(context: Context? = null, createDeviceId: Boolean = false): JSONObject {
        val stored = MmkvManager.decodeSettingsString(STORAGE_KEY)
        val state = runCatching {
            if (stored.isNullOrBlank()) JSONObject() else JSONObject(stored)
        }.getOrElse { JSONObject() }
        if (createDeviceId && state.optString("device_id").isBlank()) {
            requireNotNull(context) { "创建设备标识需要 Context" }
            state.put("device_id", stableDeviceId(context))
            writeState(state)
        }
        return state
    }

    private fun writeState(state: JSONObject) {
        if (!MmkvManager.encodeSettings(STORAGE_KEY, state.toString())) {
            throw IllegalStateException("Unable to persist NightGlow license state")
        }
    }

    /** Reads cached MMKV state and verifies the boot identity. */
    fun cached(context: Context): Snapshot {
        val state = readState()
        val token = state.optString("token")
        if (token.isBlank()) return Snapshot(false, false, 0L, 0L)
        val expiresAt = state.optLong("expires_at", 0L)
        val permanent = state.optBoolean("permanent", expiresAt == 0L)
        if (!isSameBoot(state.optInt("boot_count", -1), currentBootCount(context))) {
            return Snapshot(true, false, expiresAt, 0L, permanent)
        }
        val remaining = if (permanent) -1L else remainingFromState(state)
        return Snapshot(true, permanent || remaining > 0L, expiresAt, remaining, permanent)
    }

    /**
     * Used only by the already-running VPN service's one-second expiry monitor.
     * The service cannot survive a reboot, so this avoids a settings-provider lookup per tick.
     */
    fun cachedRemainingSeconds(): Long {
        val state = readState()
        if (state.optString("token").isBlank()) return 0L
        if (state.optBoolean("permanent", state.optLong("expires_at", 0L) == 0L)) return -1L
        return remainingFromState(state)
    }

    private fun remainingFromState(state: JSONObject): Long = calculateRemainingSeconds(
        expiresAt = state.optLong("expires_at", 0L),
        serverTime = state.optLong("server_time", 0L),
        elapsedAt = state.optLong("elapsed_at", 0L),
        currentElapsed = SystemClock.elapsedRealtime()
    )

    /** Network failure may use a same-boot monotonic cache, never one carried across reboot. */
    fun refresh(context: Context): Snapshot = synchronized(stateLock) {
        try {
            val state = readState(context = context, createDeviceId = true)
            val token = state.optString("token")
            if (token.isBlank()) return@synchronized Snapshot(false, false, 0L, 0L)

            val requestElapsed = SystemClock.elapsedRealtime()
            val reply = post(
                "/api/status",
                JSONObject()
                    .put("token", token)
                    .put("device_id", state.getString("device_id"))
            ) ?: return@synchronized cached(context)

            if (reply.httpCode == HttpURLConnection.HTTP_FORBIDDEN ||
                reply.httpCode == HttpURLConnection.HTTP_BAD_REQUEST
            ) {
                state.put("token", "")
                writeState(state)
                return@synchronized Snapshot(false, false, state.optLong("expires_at", 0L), 0L)
            }
            if (reply.httpCode !in 200..299 || !reply.body.optBoolean("ok")) {
                return@synchronized cached(context)
            }

            state.put("server_time", reply.body.getLong("server_time"))
            state.put("expires_at", reply.body.getLong("expires_at"))
            state.put("permanent", reply.body.optBoolean("permanent", reply.body.optLong("expires_at", 0L) == 0L))
            state.put("elapsed_at", requestElapsed)
            state.put("boot_count", currentBootCount(context))
            writeState(state)
            cached(context)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "NightGlow license status refresh failed", e)
            cached(context)
        }
    }

    /**
     * Verifies authorization immediately before starting the VPN.
     * Only transient transport/server failures may use a same-boot cache, for at most 5 minutes.
     * Explicit 400/403 responses revoke local authorization immediately.
     */
    fun verifyForConnection(context: Context): Snapshot = synchronized(stateLock) {
        try {
            val state = readState(context = context, createDeviceId = true)
            val token = state.optString("token")
            if (token.isBlank()) return@synchronized Snapshot(false, false, 0L, 0L)

            val requestElapsed = SystemClock.elapsedRealtime()
            val reply = post(
                "/api/status",
                JSONObject()
                    .put("token", token)
                    .put("device_id", state.getString("device_id"))
            )

            if (reply != null && (
                    reply.httpCode == HttpURLConnection.HTTP_FORBIDDEN ||
                    reply.httpCode == HttpURLConnection.HTTP_BAD_REQUEST
                )
            ) {
                state.put("token", "")
                writeState(state)
                return@synchronized Snapshot(false, false, state.optLong("expires_at", 0L), 0L)
            }

            if (reply != null && reply.httpCode in 200..299 && reply.body.optBoolean("ok")) {
                state.put("server_time", reply.body.getLong("server_time"))
                state.put("expires_at", reply.body.getLong("expires_at"))
                state.put("permanent", reply.body.optBoolean("permanent", reply.body.optLong("expires_at", 0L) == 0L))
                state.put("elapsed_at", requestElapsed)
                state.put("boot_count", currentBootCount(context))
                writeState(state)
                return@synchronized cached(context)
            }

            // Offline grace is measured from the last successful server verification.
            // Never update elapsed_at on this fallback path.
            val sameBoot = isSameBoot(
                state.optInt("boot_count", -1),
                currentBootCount(context)
            )
            val lastVerifiedElapsed = state.optLong("elapsed_at", -1L)
            val age = requestElapsed - lastVerifiedElapsed
            val withinGrace = sameBoot && lastVerifiedElapsed >= 0L &&
                age in 0L..300_000L
            val snapshot = cached(context)
            if (withinGrace && snapshot.valid) snapshot
            else Snapshot(snapshot.activated, false, snapshot.expiresAt, 0L, snapshot.permanent)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "NightGlow connection authorization failed", e)
            val state = readState()
            val requestElapsed = SystemClock.elapsedRealtime()
            val lastVerifiedElapsed = state.optLong("elapsed_at", -1L)
            val age = requestElapsed - lastVerifiedElapsed
            val sameBoot = isSameBoot(
                state.optInt("boot_count", -1),
                currentBootCount(context)
            )
            val snapshot = cached(context)
            if (sameBoot && lastVerifiedElapsed >= 0L && age in 0L..300_000L && snapshot.valid) {
                snapshot
            } else {
                Snapshot(snapshot.activated, false, snapshot.expiresAt, 0L, snapshot.permanent)
            }
        }
    }

    /**
     * Fetches centrally managed VPS lines for the currently activated device.
     * The API validates the activation token and device binding before returning any URI.
     * Returns null when the endpoint is unavailable or authorization fails.
     */
    fun fetchVpsLineUris(context: Context): List<String>? {
        val snapshot = refresh(context)
        if (!snapshot.valid) return null
        val state = readState()
        val token = state.optString("token")
        val deviceId = state.optString("device_id")
        if (token.isBlank() || deviceId.isBlank()) return null

        return try {
            val reply = post(
                "/api/vps-lines",
                JSONObject()
                    .put("token", token)
                    .put("device_id", deviceId)
            ) ?: return null
            if (reply.httpCode !in 200..299 || !reply.body.optBoolean("ok")) return null
            val lines = reply.body.optJSONArray("lines") ?: return emptyList()
            buildList {
                for (index in 0 until lines.length()) {
                    val uri = lines.optJSONObject(index)?.optString("uri").orEmpty().trim()
                    if (uri.startsWith("vmess://", true) ||
                        uri.startsWith("vless://", true) ||
                        uri.startsWith("trojan://", true) ||
                        uri.startsWith("ss://", true)
                    ) add(uri)
                }
            }.distinct()
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "NightGlow VPS line sync failed", e)
            null
        }
    }

    fun activate(context: Context, card: String): ActivationResult = synchronized(stateLock) {
        val normalized = card.trim().uppercase(Locale.ROOT)
        if (normalized.isBlank()) {
            return@synchronized ActivationResult(cached(context), ActivationError.INVALID_CARD)
        }

        try {
            val state = readState(createDeviceId = true)
            val requestElapsed = SystemClock.elapsedRealtime()
            val reply = post(
                "/api/activate",
                JSONObject()
                    .put("card", normalized)
                    .put("device_id", state.getString("device_id"))
                    .put("device_model", Build.MANUFACTURER.orEmpty().trim() + " " + Build.MODEL.orEmpty().trim())
                    .put("android_version", "Android " + Build.VERSION.RELEASE.orEmpty().trim())
            ) ?: return@synchronized ActivationResult(cached(context), ActivationError.NETWORK)

            if (reply.httpCode !in 200..299 || !reply.body.optBoolean("ok")) {
                val error = when (reply.body.optString("error")) {
                    "卡密无效" -> ActivationError.INVALID_CARD
                    "卡密已使用" -> ActivationError.ALREADY_USED
                    else -> ActivationError.GENERAL
                }
                return@synchronized ActivationResult(cached(context), error)
            }

            state.put("token", reply.body.getString("token"))
            state.put("server_time", reply.body.getLong("server_time"))
            state.put("expires_at", reply.body.getLong("expires_at"))
            state.put("permanent", reply.body.optBoolean("permanent", reply.body.optLong("expires_at", 0L) == 0L))
            state.put("elapsed_at", requestElapsed)
            state.put("boot_count", currentBootCount(context))
            writeState(state)
            ActivationResult(cached(context), null)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "NightGlow license activation failed", e)
            ActivationResult(cached(context), ActivationError.GENERAL)
        }
    }

    // NIGHTGLOW_TRAFFIC_REPORT_V1
    private val trafficSyncLock = Any()

    /**
     * Persists real Xray counter deltas and uploads them idempotently.
     * Pending bytes survive app process death and are cleared only after server acknowledgement.
     */
    fun reportTraffic(context: Context, uploadBytes: Long, downloadBytes: Long) =
        synchronized(trafficSyncLock) {
            val prefs = context.getSharedPreferences("nightglow_traffic_sync", Context.MODE_PRIVATE)
            val state = readState()
            val token = state.optString("token")
            val deviceId = state.optString("device_id")
            if (token.isBlank() || deviceId.isBlank()) {
                val nowWall = System.currentTimeMillis()
                val lastLogWall = prefs.getLong("last_missing_state_log_wall", 0L)
                if (nowWall < lastLogWall || nowWall - lastLogWall >= 60_000L) {
                    prefs.edit().putLong("last_missing_state_log_wall", nowWall).apply()
                    LogUtil.w(AppConfig.TAG, "NightGlow traffic upload skipped: tokenPresent=${token.isNotBlank()}, deviceIdPresent=${deviceId.isNotBlank()}")
                }
                return@synchronized
            }

            var eventId = prefs.getString("pending_event_id", null)
            var pendingUp = prefs.getLong("pending_upload_bytes", 0L)
            var pendingDown = prefs.getLong("pending_download_bytes", 0L)
            if (eventId.isNullOrBlank()) {
                eventId = UUID.randomUUID().toString()
                pendingUp = 0L
                pendingDown = 0L
            }
            pendingUp = (pendingUp + uploadBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
            pendingDown = (pendingDown + downloadBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
            val now = SystemClock.elapsedRealtime()
            val bootCount = currentBootCount(context)
            val lastAttempt = prefs.getLong("last_attempt_elapsed", 0L)
            val lastAttemptBoot = prefs.getInt("last_attempt_boot_count", -1)
            val editor = prefs.edit()
                .putString("pending_event_id", eventId)
                .putLong("pending_upload_bytes", pendingUp)
                .putLong("pending_download_bytes", pendingDown)
            if (uploadBytes > 0L || downloadBytes > 0L) editor.commit()
            // elapsedRealtime resets after reboot; only apply the 30-second throttle
            // when the saved attempt belongs to this same boot.
            val attemptedThisBoot = bootCount >= 0 && lastAttemptBoot == bootCount
            if ((attemptedThisBoot && now >= lastAttempt && now - lastAttempt < 30_000L) ||
                (pendingUp == 0L && pendingDown == 0L)
            ) return@synchronized
            editor.putLong("last_attempt_elapsed", now)
                .putInt("last_attempt_boot_count", bootCount)
                .commit()

            try {
                val reply = post(
                    "/api/traffic",
                    JSONObject()
                        .put("token", token)
                        .put("device_id", deviceId)
                        .put("event_id", eventId)
                        .put("upload_bytes", pendingUp)
                        .put("download_bytes", pendingDown)
                ) ?: return@synchronized
                LogUtil.i(
                    AppConfig.TAG,
                    "NightGlow traffic upload response: http=${reply.httpCode}, ok=${reply.body.optBoolean("ok")}, uploadBytes=$pendingUp, downloadBytes=$pendingDown"
                )
                if (reply.httpCode in 200..299 && reply.body.optBoolean("ok")) {
                    // accepted=false means this event ID was already stored; it is still safe to clear.
                    if (prefs.getString("pending_event_id", null) == eventId) {
                        prefs.edit()
                            .remove("pending_event_id")
                            .remove("pending_upload_bytes")
                            .remove("pending_download_bytes")
                            .commit()
                    }
                }
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "NightGlow traffic upload failed; pending bytes retained: ${e.javaClass.simpleName}", e)
            }
        }

    private fun post(path: String, payload: JSONObject): ServerReply? {
        val connection = (URL(API_BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5_000
            readTimeout = 5_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: return null
            ServerReply(code, JSONObject(text))
        } finally {
            connection.disconnect()
        }
    }
}
