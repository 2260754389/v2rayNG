package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.IPAPIInfo
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException

object SpeedtestManager {

    data class RemoteEndpointInfo(
        val country: String?,
        val ipAddress: String?,
    )

    /**
     * Measures the time taken to establish a TCP connection to a given URL and port.
     *
     * @param url The URL to connect to.
     * @param port The port to connect to.
     * @return The connection time in milliseconds, or -1 if the connection failed.
     */
    fun socketConnectTime(url: String, port: Int, timeoutMs: Int = 1500): Long {
        var socket: Socket? = null
        val start = System.currentTimeMillis()

        try {
            socket = Socket()
            socket.connect(InetSocketAddress(url, port), timeoutMs)

            return System.currentTimeMillis() - start
        } catch (e: UnknownHostException) {
            LogUtil.e(AppConfig.TAG, "Unknown host: $url", e)
        } catch (e: IOException) {
            LogUtil.e(AppConfig.TAG, "socketConnectTime IOException: ${e.message}")
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to establish socket connection to $url:$port", e)
        } finally {
            socket?.let { s ->
                try {
                    if (!s.isClosed) {
                        s.close()
                    }
                } catch (closeEx: IOException) {
                }
            }
        }
        return -1
    }

    fun getRemoteIPInfo(): RemoteEndpointInfo? {
        val url = MmkvManager.decodeSettingsString(AppConfig.PREF_IP_API_URL)
            .takeIf { !it.isNullOrBlank() } ?: AppConfig.IP_API_URL

        val proxyUsername = SettingsManager.getSocksUsername()
        val proxyPassword = SettingsManager.getSocksPassword()
        val httpPort = SettingsManager.getHttpPort()
        if (httpPort == 0) return null
        val content = HttpUtil.getUrlContent(
            UrlContentRequest(
                url = url,
                timeout = 5000,
                httpPort = httpPort,
                proxyUsername = proxyUsername,
                proxyPassword = proxyPassword
            )
        ) ?: return null
        val ipInfo = JsonUtil.fromJsonSafe(content, IPAPIInfo::class.java) ?: return null

        val ip = listOf(
            ipInfo.ip,
            ipInfo.clientIp,
            ipInfo.ip_addr,
            ipInfo.query
        ).firstOrNull { !it.isNullOrBlank() }

        val country = listOf(
            ipInfo.country_code,
            ipInfo.country,
            ipInfo.countryCode,
            ipInfo.location?.country_code
        ).firstOrNull { !it.isNullOrBlank() }

        return RemoteEndpointInfo(
            country = country,
            ipAddress = ip,
        )
    }
}

 


    data class NetworkSpeedTestResult(
        val latencyMs: Long,
        val downloadMbps: Double,
        val uploadMbps: Double,
    )

    /**
     * Measures latency, download and upload throughput against Cloudflare's public
     * speed-test endpoint. Call this blocking method from a background thread.
     */
    fun runNetworkSpeedTest(): NetworkSpeedTestResult {
        val latencySamples = (1..3).map {
            val start = System.nanoTime()
            val connection = (java.net.URL("https://speed.cloudflare.com/__down?bytes=1").openConnection()
                as java.net.HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                requestMethod = "GET"
            }
            try {
                connection.inputStream.use { it.read() }
                ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            } finally {
                connection.disconnect()
            }
        }
        val latency = latencySamples.sorted()[1]
        val downloadBytes = 10_000_000
        val downloadStart = System.nanoTime()
        val download = (java.net.URL("https://speed.cloudflare.com/__down?bytes=$downloadBytes").openConnection()
            as java.net.HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            requestMethod = "GET"
        }
        var received = 0L
        try {
            download.inputStream.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    received += count
                }
            }
        } finally {
            download.disconnect()
        }
        if (received <= 0L) throw IOException("下载测试没有收到数据")
        val downloadSeconds = (System.nanoTime() - downloadStart) / 1_000_000_000.0
        val downloadMbps = received * 8.0 / downloadSeconds / 1_000_000.0

        val uploadBytes = ByteArray(2_000_000)
        java.security.SecureRandom().nextBytes(uploadBytes)
        val uploadStart = System.nanoTime()
        val upload = (java.net.URL("https://speed.cloudflare.com/__up").openConnection()
            as java.net.HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/octet-stream")
            setFixedLengthStreamingMode(uploadBytes.size)
        }
        try {
            upload.outputStream.use { it.write(uploadBytes) }
            val responseCode = upload.responseCode
            if (responseCode !in 200..299) throw IOException("上传测试返回 HTTP $responseCode")
            upload.inputStream.use { input -> while (input.read() != -1) Unit }
        } finally {
            upload.disconnect()
        }
        val uploadSeconds = (System.nanoTime() - uploadStart) / 1_000_000_000.0
        val uploadMbps = uploadBytes.size * 8.0 / uploadSeconds / 1_000_000.0
        return NetworkSpeedTestResult(latency, downloadMbps, uploadMbps)
    }

}