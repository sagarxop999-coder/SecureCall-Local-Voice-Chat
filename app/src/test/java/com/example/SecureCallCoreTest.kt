package com.example

import com.example.crypto.SessionCrypto
import com.example.localization.StringsProvider
import com.example.model.AppLanguage
import com.example.model.QrSessionPayload
import com.example.network.QrCodeUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecureCallCoreTest {

    @Test
    fun `ecdh key exchange derives matching aes-gcm key and encrypts audio frames`() {
        val hostKp = SessionCrypto.generateEcdhKeyPair()
        val clientKp = SessionCrypto.generateEcdhKeyPair()

        val hostDerived = SessionCrypto.deriveSharedAesKey(
            hostKp,
            SessionCrypto.encodePublicKey(clientKp),
            "sid-1234"
        )
        val clientDerived = SessionCrypto.deriveSharedAesKey(
            clientKp,
            SessionCrypto.encodePublicKey(hostKp),
            "sid-1234"
        )

        val encryptedMsg = SessionCrypto.encryptString("Hello offline SecureCall!", hostDerived)
        val decryptedMsg = SessionCrypto.decryptString(encryptedMsg, clientDerived)
        assertEquals("Hello offline SecureCall!", decryptedMsg)

        val pcmSample = ByteArray(640) { (it % 127).toByte() }
        val encryptedAudio = SessionCrypto.encryptBytes(pcmSample, clientDerived)
        val decryptedAudio = SessionCrypto.decryptBytes(encryptedAudio, hostDerived)
        assertNotNull(decryptedAudio)
        assertArrayEquals(pcmSample, decryptedAudio)
    }

    @Test
    fun `qr payload encodes and parses cleanly`() {
        val original = QrSessionPayload(
            ip = "192.168.43.1",
            port = 8989,
            sessionKeyBase64 = "dGVzdGtleTEyMzQ1Njc4OQ==",
            hostName = "HostPhone",
            sessionId = "ab12cd34",
            wifiSsidHint = "AndroidAP"
        )
        val encoded = QrCodeUtils.encodePayload(original)
        val decoded = QrCodeUtils.parsePayload(encoded)
        assertNotNull(decoded)
        assertEquals("192.168.43.1", decoded!!.ip)
        assertEquals(8989, decoded.port)
        assertEquals("HostPhone", decoded.hostName)
        assertEquals("ab12cd34", decoded.sessionId)
        assertEquals("AndroidAP", decoded.wifiSsidHint)

        val manual = QrCodeUtils.parsePayload("192.168.49.1:8990")
        assertNotNull(manual)
        assertEquals("192.168.49.1", manual!!.ip)
        assertEquals(8990, manual.port)

        assertNull(QrCodeUtils.parsePayload("not-an-ip-or-uri"))
    }

    @Test
    fun `nepali and english localization strings are populated`() {
        val en = StringsProvider.get(AppLanguage.EN)
        val ne = StringsProvider.get(AppLanguage.NE)
        assertEquals("SecureCall", en.appTitle)
        assertEquals("SecureCall", ne.appTitle)
        assert(ne.hostModeTitle.isNotBlank())
        assert(ne.acceptCall != en.acceptCall)
    }
}
