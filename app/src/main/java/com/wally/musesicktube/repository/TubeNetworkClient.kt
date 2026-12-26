package com.wally.musesicktube.repository

import android.util.Log
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttp client used by YouTube InnerTube extraction, GitHub updates, and
 * Media3 streaming.
 *
 * Uses [Dns.SYSTEM] by default, with isolated-pool IPv4/IPv6 HTTP/1.1 fallback clients.
 * YouTube selectively blocks IPv4 on some mobile carriers (e.g. Jio 5G+ 464XLAT) and
 * IPv6 on some dual-stack Wi-Fi networks, so [executeWithFallback] remembers the first
 * winning transport per host/path bucket and resets that cache whenever the network changes.
 */
object TubeNetworkClient {
    private val sharedDispatcher = Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 16
    }

    private val sharedConnectionPool = ConnectionPool(12, 5, TimeUnit.MINUTES)

    private val preferredClientByBucket = ConcurrentHashMap<String, String>()

    private val ipv4OnlyDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = InetAddress.getAllByName(hostname).toList()
            val v4 = all.filterIsInstance<Inet4Address>()
            return v4.ifEmpty { all }
        }
    }

    private val ipv6OnlyDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = InetAddress.getAllByName(hostname).toList()
            val v6 = all.filterIsInstance<Inet6Address>()
            return v6.ifEmpty { all }
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedConnectionPool)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    val http1Client: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val ipv4Http1Client: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .dns(ipv4OnlyDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val ipv6Http1Client: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .dns(ipv6OnlyDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun resetNetworkHints() {
        preferredClientByBucket.clear()
    }

    private fun bucketKey(request: Request): String {
        val path = request.url.encodedPath
        val bucket = when {
            path.startsWith("/youtubei/v1/search") -> "yt-search"
            path.startsWith("/results") -> "yt-results"
            path.startsWith("/feeds/") -> "yt-rss"
            path.startsWith("/youtubei/v1/") -> "yt-inner"
            else -> "default"
        }
        return "${request.url.host}|$bucket"
    }

    fun executeWithFallback(request: Request): Response {
        var lastException: IOException? = null
        val key = bucketKey(request)
        val baseClients = listOf(
            "sys-h2" to okHttpClient,
            "v4-h1" to ipv4Http1Client,
            "v6-h1" to ipv6Http1Client,
            "sys-h1" to http1Client
        )
        val preferred = preferredClientByBucket[key]
        val clients = if (preferred != null) {
            val match = baseClients.firstOrNull { it.first == preferred }
            if (match != null) listOf(match) + baseClients.filterNot { it.first == preferred } else baseClients
        } else {
            baseClients
        }

        for ((idx, entry) in clients.withIndex()) {
            val (label, client) = entry
            try {
                val resp = client.newCall(request).execute()
                if (resp.code == 403 && idx < clients.lastIndex) {
                    Log.w("TubeNet", "HTTP 403 via $label (${resp.protocol}) for ${request.url.encodedPath}")
                    if (preferredClientByBucket[key] == label) {
                        preferredClientByBucket.remove(key)
                    }
                    resp.close()
                    continue
                }
                if (resp.isSuccessful) {
                    preferredClientByBucket[key] = label
                }
                return resp
            } catch (e: IOException) {
                Log.w("TubeNet", "IOException via $label for ${request.url.encodedPath}: ${e.message}")
                if (preferredClientByBucket[key] == label) {
                    preferredClientByBucket.remove(key)
                }
                lastException = e
                if (idx == clients.lastIndex) throw e
            }
        }
        throw lastException ?: IOException("All network attempts failed")
    }
}
