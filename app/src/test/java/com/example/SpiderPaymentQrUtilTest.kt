package com.example

import com.example.data.SpiderPaymentQrUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiderPaymentQrUtilTest {

    @Test
    fun `generateOrderRef matches firestore document ID rule`() {
        val ref = SpiderPaymentQrUtil.generateOrderRef(nowMillis = 1732800000000L)
        assertTrue(ref.startsWith("SPDR_1732800000000_"))
        assertTrue(ref.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")))
    }

    @Test
    fun `formatInrAmount and formatCountdown format deterministically`() {
        assertEquals("50.00", SpiderPaymentQrUtil.formatInrAmount(50.0))
        assertEquals("10.00", SpiderPaymentQrUtil.formatInrAmount(10.0))
        assertEquals("05:00", SpiderPaymentQrUtil.formatCountdown(300))
        assertEquals("04:59", SpiderPaymentQrUtil.formatCountdown(299))
        assertEquals("00:00", SpiderPaymentQrUtil.formatCountdown(0))
        assertEquals("00:00", SpiderPaymentQrUtil.formatCountdown(-5))
    }

    @Test
    fun `buildUpiPaymentUri locks exact amount and order reference`() {
        val uri = SpiderPaymentQrUtil.buildUpiPaymentUri(
            upiId = "merchant@okicici",
            amount = 50.0,
            orderRef = "SPDR_1732800000_9A2B1",
            merchantName = "Spider Esports"
        )
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("upi://pay?"))
        assertTrue(uri.contains("pa=merchant%40okicici"))
        assertTrue(uri.contains("pn=Spider%20Esports"))
        assertTrue(uri.contains("tr=SPDR_1732800000_9A2B1"))
        assertTrue(uri.contains("am=50.00"))
        assertTrue(uri.contains("cu=INR"))
    }

    @Test
    fun `buildUpiPaymentUri rejects blank upi or invalid amount`() {
        assertNull(SpiderPaymentQrUtil.buildUpiPaymentUri("", 50.0, "SPDR_1"))
        assertNull(SpiderPaymentQrUtil.buildUpiPaymentUri("invalidupi", 50.0, "SPDR_1"))
        assertNull(SpiderPaymentQrUtil.buildUpiPaymentUri("ok@upi", 0.0, "SPDR_1"))
        assertNull(SpiderPaymentQrUtil.buildUpiPaymentUri("ok@upi", 100001.0, "SPDR_1"))
    }

    @Test
    fun `formatCombinedReference keeps within 80 char firestore limit`() {
        val longUtr = "1234567890123456789012345678901234567890"
        val orderRef = "SPDR_1732800000000_9A2B1_EXTRA_CHARS_HERE"
        val combined = SpiderPaymentQrUtil.formatCombinedReference(longUtr, orderRef)
        assertTrue(combined.length <= 80)
        assertTrue(combined.startsWith("UTR:"))
    }

    @Test
    fun `encodeQrPixels produces scannable dark and light modules`() {
        val uri = SpiderPaymentQrUtil.buildUpiPaymentUri(
            upiId = "spider@ybl",
            amount = 100.0,
            orderRef = "SPDR_1732800000_ABCDE"
        )!!
        val pixels = SpiderPaymentQrUtil.encodeQrPixels(uri, sizePx = 256)
        assertNotNull(pixels)
        assertEquals(256 * 256, pixels!!.size)
        val hasDark = pixels.any { it != 0xFFFFFFFF.toInt() }
        val hasLight = pixels.any { it == 0xFFFFFFFF.toInt() }
        assertTrue(hasDark && hasLight)
    }

    @Test
    fun `parseUpiActivityResponse extracts status and reference cleanly`() {
        val success = SpiderPaymentQrUtil.parseUpiActivityResponse(
            "txnId=TXN998877&responseCode=00&Status=SUCCESS&txnRef=SPDR_123&ApprovalRefNo=412345678901"
        )
        assertEquals("SUCCESS", success.status)
        assertEquals("412345678901", success.bestReference)

        val successFallback = SpiderPaymentQrUtil.parseUpiActivityResponse(
            "txnId=UPI123456789&Status=success&txnRef=SPDR_123"
        )
        assertEquals("SUCCESS", successFallback.status)
        assertEquals("UPI123456789", successFallback.bestReference)

        val submitted = SpiderPaymentQrUtil.parseUpiActivityResponse("Status=SUBMITTED&txnId=T123456")
        assertEquals("SUBMITTED", submitted.status)
        assertEquals("T123456", submitted.bestReference)

        val failure = SpiderPaymentQrUtil.parseUpiActivityResponse("Status=FAILURE&responseCode=ZM")
        assertEquals("FAILURE", failure.status)

        assertEquals("CANCELLED", SpiderPaymentQrUtil.parseUpiActivityResponse(null).status)
        assertEquals("CANCELLED", SpiderPaymentQrUtil.parseUpiActivityResponse("   ").status)
        assertEquals("CANCELLED", SpiderPaymentQrUtil.parseUpiActivityResponse("Status=CANCELLED").status)
    }
}
