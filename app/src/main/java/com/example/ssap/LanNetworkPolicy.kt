package com.example.ssap

import android.annotation.SuppressLint
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Enforces strict offline local-LAN-only networking and self-signed TLS acceptance
 * strictly scoped to RFC-1918 private IPv4 ranges for LG webOS 22 (wss://<TV_IP>:3001).
 */
object LanNetworkPolicy {

    /**
     * Validates that [host] is strictly an RFC-1918 private LAN IPv4 address:
     * - 10.0.0.0/8
     * - 172.16.0.0/12
     * - 192.168.0.0/16
     */
    fun isPrivateLanIpv4(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return false
        val parts = trimmed.split('.')
        if (parts.size != 4) return false

        val octets = IntArray(4)
        for (i in 0 until 4) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3) return false
            if (!part.all { it in '0'..'9' }) return false
            if (part.length > 1 && part.startsWith('0')) return false
            val value = part.toIntOrNull() ?: return false
            if (value !in 0..255) return false
            octets[i] = value
        }

        val a = octets[0]
        val b = octets[1]
        return when {
            a == 10 -> true
            a == 172 && b in 16..31 -> true
            a == 192 && b == 168 -> true
            else -> false
        }
    }

    /**
     * Builds an OkHttpClient configured exclusively for private LAN LG webOS WebSockets:
     * - Blocks any attempt to connect to non-RFC-1918 hosts via an Interceptor & HostnameVerifier.
     * - Accepts LG webOS self-signed TLS certificates ONLY after HostnameVerifier confirms
     *   a private LAN IPv4 target.
     * - Sends periodic WebSocket ping frames to keep the TV connection alive.
     */
    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    fun buildLocalLanOkHttpClient(): OkHttpClient {
        val lanOnlyTrustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(lanOnlyTrustManager), SecureRandom())
        }

        val lanHostnameVerifier = HostnameVerifier { hostname, _ ->
            hostname != null && isPrivateLanIpv4(hostname)
        }

        val lanGuardInterceptor = Interceptor { chain ->
            val request = chain.request()
            val host = request.url.host
            if (!isPrivateLanIpv4(host)) {
                throw IOException("Blocked non-LAN host '$host'. LG Remote Pro operates on local LAN/Hotspot only.")
            }
            chain.proceed(request)
        }

        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, lanOnlyTrustManager)
            .hostnameVerifier(lanHostnameVerifier)
            .addInterceptor(lanGuardInterceptor)
            .connectTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }
}
