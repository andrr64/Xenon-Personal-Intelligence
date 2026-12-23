package com.andreas.xenon.security

import com.andreas.xenon.core.ui.attachments.safeOpenMimeType
import com.andreas.xenon.data.ai.UrlRules
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.UnknownHostException

class SecurityHardeningTest {
    @Test
    fun public_only_dns_blocks_non_public_and_local_addresses() {
        val publicIp = InetAddress.getByName("93.184.216.34")
        val disallowed = listOf(
            "127.0.0.1",
            "10.0.0.5",
            "172.16.0.1",
            "192.168.1.1",
            "169.254.169.254",
            "100.64.0.1",
            "0.0.0.0",
            "240.0.0.1",
            "fc00::1",
        )
        assertFalse(UrlRules.isDisallowedAddress(publicIp))
        for (ip in disallowed) {
            val addr = InetAddress.getByName(ip)
            assertTrue("$ip harus ditolak", UrlRules.isDisallowedAddress(addr))
            val dns = UrlRules.PublicOnlyDns(Dns { listOf(addr) })
            assertThrows(UnknownHostException::class.java) { dns.lookup("evil.example") }
        }

        val mixedDns = UrlRules.PublicOnlyDns(Dns { listOf(publicIp, InetAddress.getByName("127.0.0.1")) })
        assertThrows(UnknownHostException::class.java) { mixedDns.lookup("rebind.example") }

        val localDns = UrlRules.PublicOnlyDns(Dns { listOf(publicIp) })
        assertThrows(UnknownHostException::class.java) { localDns.lookup("localhost.") }

        val okDns = UrlRules.PublicOnlyDns(Dns { listOf(publicIp) })
        assertEquals(listOf(publicIp), okDns.lookup("api.openai.com"))
    }

    @Test
    fun safe_open_mime_type_downgrades_active_or_installable_types() {
        assertEquals("image/png", safeOpenMimeType("image/png"))
        assertEquals("application/pdf", safeOpenMimeType("APPLICATION/PDF; charset=utf-8"))
        assertEquals("text/plain", safeOpenMimeType("text/plain"))
        assertEquals("application/octet-stream", safeOpenMimeType("application/vnd.android.package-archive"))
        assertEquals("application/octet-stream", safeOpenMimeType("text/html"))
        assertEquals("application/octet-stream", safeOpenMimeType("image/svg+xml"))
        assertEquals("application/octet-stream", safeOpenMimeType("application/x-sh"))
    }
}
