package it.fast4x.environment.utils

import it.fast4x.environment.Environment
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.InterruptedIOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FallbackDnsTest {

    private val primaryAddress: InetAddress = InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1))
    private val fallbackAddress: InetAddress = InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8))

    @Test
    fun primarySuccessReturnsPrimaryAndNeverInvokesFallback() {
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val callbackCalls = AtomicInteger(0)

        val dns = FallbackDns(
            primary = Dns {
                primaryCalls.incrementAndGet()
                listOf(primaryAddress)
            },
            fallback = Dns {
                fallbackCalls.incrementAndGet()
                listOf(fallbackAddress)
            },
            onFallback = { _, _ -> callbackCalls.incrementAndGet() },
        )

        val result = dns.lookup("music.youtube.com")

        assertEquals(listOf(primaryAddress), result)
        assertEquals(1, primaryCalls.get())
        assertEquals(0, fallbackCalls.get())
        assertEquals(0, callbackCalls.get())
        assertFalse(dns.isFallenBack)
    }

    @Test
    fun nxdomainFallsBackOnceAndSkipsPrimaryOnSubsequentLookups() {
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        val callbackCalls = AtomicInteger(0)
        val capturedHost = AtomicReference<String?>()
        val capturedCause = AtomicReference<Throwable?>()
        val nxdomain = UnknownHostException("music.youtube.com: NXDOMAIN")

        val dns = FallbackDns(
            primary = Dns {
                primaryCalls.incrementAndGet()
                throw nxdomain
            },
            fallback = Dns {
                fallbackCalls.incrementAndGet()
                listOf(fallbackAddress)
            },
            onFallback = { hostname, cause ->
                callbackCalls.incrementAndGet()
                capturedHost.set(hostname)
                capturedCause.set(cause)
            },
        )

        val first = dns.lookup("music.youtube.com")
        val second = dns.lookup("www.youtube.com")

        assertEquals(listOf(fallbackAddress), first)
        assertEquals(listOf(fallbackAddress), second)
        assertTrue(dns.isFallenBack)
        assertEquals(1, primaryCalls.get())
        assertEquals(2, fallbackCalls.get())
        assertEquals(1, callbackCalls.get())
        assertEquals("music.youtube.com", capturedHost.get())
        assertSame(nxdomain, capturedCause.get())
    }

    @Test
    fun timeoutAndEmptyResultFallBackToSystemDns() {
        val timeoutCallbackCalls = AtomicInteger(0)
        val socketTimeout = SocketTimeoutException("connect timed out")
        val socketTimeoutDns = FallbackDns(
            primary = Dns { throw socketTimeout },
            fallback = Dns { listOf(fallbackAddress) },
            onFallback = { _, _ -> timeoutCallbackCalls.incrementAndGet() },
        )
        assertEquals(listOf(fallbackAddress), socketTimeoutDns.lookup("music.youtube.com"))
        assertTrue(socketTimeoutDns.isFallenBack)
        assertEquals(1, timeoutCallbackCalls.get())

        val interruptedCallbackCalls = AtomicInteger(0)
        val interruptedDns = FallbackDns(
            primary = Dns { throw InterruptedIOException("timeout") },
            fallback = Dns { listOf(fallbackAddress) },
            onFallback = { _, _ -> interruptedCallbackCalls.incrementAndGet() },
        )
        assertEquals(listOf(fallbackAddress), interruptedDns.lookup("music.youtube.com"))
        assertTrue(interruptedDns.isFallenBack)
        assertEquals(1, interruptedCallbackCalls.get())

        val emptyCallbackCalls = AtomicInteger(0)
        val emptyResultDns = FallbackDns(
            primary = Dns { emptyList() },
            fallback = Dns { listOf(fallbackAddress) },
            onFallback = { _, _ -> emptyCallbackCalls.incrementAndGet() },
        )
        assertEquals(listOf(fallbackAddress), emptyResultDns.lookup("music.youtube.com"))
        assertTrue(emptyResultDns.isFallenBack)
        assertEquals(1, emptyCallbackCalls.get())
    }

    @Test
    fun onFallbackListenerExceptionDoesNotBreakResolution() {
        val dns = FallbackDns(
            primary = Dns { throw UnknownHostException("NXDOMAIN") },
            fallback = Dns { listOf(fallbackAddress) },
            onFallback = { _, _ -> error("listener failure") },
        )

        val result = dns.lookup("music.youtube.com")

        assertEquals(listOf(fallbackAddress), result)
        assertTrue(dns.isFallenBack)
    }

    @Test
    fun offlineBothFailDoesNotTriggerFallbackOrFlipState() {
        val callbackCalls = AtomicInteger(0)
        val primaryError = UnknownHostException("primary failed")
        val fallbackError = UnknownHostException("system failed")

        val dns = FallbackDns(
            primary = Dns { throw primaryError },
            fallback = Dns { throw fallbackError },
            onFallback = { _, _ -> callbackCalls.incrementAndGet() },
        )

        val thrown = assertFailsWith<UnknownHostException> {
            dns.lookup("music.youtube.com")
        }

        assertEquals(0, callbackCalls.get())
        assertFalse(dns.isFallenBack)
        assertTrue(thrown.suppressed.contains(fallbackError))
    }

    @Test
    fun concurrentPrimaryFailuresInvokeOnFallbackStrictlyOnce() {
        val threadCount = 8
        val startGate = CountDownLatch(1)
        val primaryReached = CountDownLatch(threadCount)
        val callbackCalls = AtomicInteger(0)

        val dns = FallbackDns(
            primary = Dns {
                primaryReached.countDown()
                primaryReached.await(5, TimeUnit.SECONDS)
                throw UnknownHostException("SERVFAIL")
            },
            fallback = Dns { listOf(fallbackAddress) },
            onFallback = { _, _ -> callbackCalls.incrementAndGet() },
        )

        val executor = Executors.newFixedThreadPool(threadCount)
        try {
            val futures = (1..threadCount).map {
                executor.submit<List<InetAddress>> {
                    startGate.await(5, TimeUnit.SECONDS)
                    dns.lookup("music.youtube.com")
                }
            }
            startGate.countDown()

            val results = futures.map { it.get(10, TimeUnit.SECONDS) }
            results.forEach { assertEquals(listOf(fallbackAddress), it) }
            assertEquals(1, callbackCalls.get())
            assertTrue(dns.isFallenBack)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun realDnsOverHttpsTimeoutFallsBackPromptly() {
        val acceptedSockets = Collections.synchronizedList(mutableListOf<Socket>())
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val acceptThread = Thread {
            while (!server.isClosed) {
                try {
                    val socket = server.accept()
                    acceptedSockets.add(socket)
                } catch (_: Exception) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        val bootstrapClient = OkHttpClient.Builder().build()
        val dohClient = Environment.buildDohHttpClient(bootstrapClient, timeoutMs = 200L)
        val callbackCalls = AtomicInteger(0)
        val capturedHost = AtomicReference<String?>()

        try {
            val dohDns = DnsOverHttps.Builder()
                .client(dohClient)
                .url("https://127.0.0.1:${server.localPort}/dns-query".toHttpUrl())
                .bootstrapDnsHosts(InetAddress.getByName("127.0.0.1"))
                .includeIPv6(false)
                .build()

            val fallbackDns = FallbackDns(
                primary = dohDns,
                fallback = Dns { listOf(fallbackAddress) },
                onFallback = { hostname, _ ->
                    callbackCalls.incrementAndGet()
                    capturedHost.set(hostname)
                },
            )

            val startNs = System.nanoTime()
            val resolved = fallbackDns.lookup("music.youtube.com")
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)

            assertEquals(listOf(fallbackAddress), resolved)
            assertTrue(fallbackDns.isFallenBack)
            assertEquals(1, callbackCalls.get())
            assertEquals("music.youtube.com", capturedHost.get())
            assertTrue(elapsedMs < 3_000L, "Expected prompt DoH timeout fallback, took ${elapsedMs}ms")
        } finally {
            runCatching { server.close() }
            synchronized(acceptedSockets) {
                acceptedSockets.forEach { runCatching { it.close() } }
            }
            acceptThread.join(1_000L)
            dohClient.dispatcher.executorService.shutdownNow()
            dohClient.connectionPool.evictAll()
            bootstrapClient.dispatcher.executorService.shutdownNow()
            bootstrapClient.connectionPool.evictAll()
        }
    }

    @Test
    fun environmentFallbackResetsDnsToUseWithoutClosingClientAndAllowsReenabling() {
        val originalOnFallback = Environment.onDnsFallback
        val originalDnsToUse = Environment.dnsToUse
        val originalCustomDns = Environment.customDnsToUse
        val originalTimeout = Environment.dnsTimeoutMs

        val callbackCalls = AtomicInteger(0)
        val capturedProvider = AtomicReference<String?>()
        val capturedHost = AtomicReference<String?>()
        val capturedCause = AtomicReference<Throwable?>()

        try {
            Environment.onDnsFallback = { previousDns, hostname, cause ->
                callbackCalls.incrementAndGet()
                capturedProvider.set(previousDns)
                capturedHost.set(hostname)
                capturedCause.set(cause)
            }

            Environment.dnsToUse = "cloudflare"
            val clientBeforeFallback = Environment.client
            val cause = UnknownHostException("music.youtube.com: NXDOMAIN")

            Environment.handleDnsFallback("cloudflare", "music.youtube.com", cause)

            assertNull(Environment.dnsToUse)
            assertSame(clientBeforeFallback, Environment.client)
            assertEquals(1, callbackCalls.get())
            assertEquals("cloudflare", capturedProvider.get())
            assertEquals("music.youtube.com", capturedHost.get())
            assertSame(cause, capturedCause.get())

            // Setting dnsToUse to null after fallback is a no-op (does not rebuild client)
            Environment.dnsToUse = null
            assertSame(clientBeforeFallback, Environment.client)

            // Re-enabling a DoH provider rebuilds the client with a fresh FallbackDns
            Environment.dnsToUse = "google"
            assertEquals("google", Environment.dnsToUse)
            assertNotSame(clientBeforeFallback, Environment.client)
        } finally {
            Environment.onDnsFallback = originalOnFallback
            Environment.dnsTimeoutMs = originalTimeout
            Environment.customDnsToUse = originalCustomDns
            Environment.dnsToUse = originalDnsToUse
        }
    }
}
