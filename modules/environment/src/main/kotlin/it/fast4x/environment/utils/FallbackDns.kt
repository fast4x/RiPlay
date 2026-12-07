package it.fast4x.environment.utils

import okhttp3.Dns
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean

class FallbackDns(
    private val primary: Dns,
    private val fallback: Dns = Dns.SYSTEM,
    private val onFallback: (hostname: String, cause: Throwable) -> Unit = { _, _ -> },
) : Dns {

    private val fallenBack = AtomicBoolean(false)

    val isFallenBack: Boolean
        get() = fallenBack.get()

    @Throws(UnknownHostException::class)
    override fun lookup(hostname: String): List<InetAddress> {
        if (fallenBack.get()) {
            return fallback.lookup(hostname)
        }

        val primaryCause: Throwable = try {
            val addresses = primary.lookup(hostname)
            if (addresses.isNotEmpty()) {
                return addresses
            }
            UnknownHostException("Primary DNS returned no addresses for $hostname")
        } catch (e: IOException) {
            e
        }

        val fallbackAddresses = try {
            fallback.lookup(hostname)
        } catch (fallbackError: IOException) {
            val error = (primaryCause as? UnknownHostException)
                ?: UnknownHostException("Failed to resolve $hostname via primary and fallback DNS").apply {
                    initCause(primaryCause)
                }
            if (error !== fallbackError) {
                error.addSuppressed(fallbackError)
            }
            throw error
        }

        if (fallbackAddresses.isEmpty()) {
            val error = (primaryCause as? UnknownHostException)
                ?: UnknownHostException("Fallback DNS returned no addresses for $hostname").apply {
                    initCause(primaryCause)
                }
            throw error
        }

        if (fallenBack.compareAndSet(false, true)) {
            runCatching { onFallback(hostname, primaryCause) }
        }
        return fallbackAddresses
    }
}
