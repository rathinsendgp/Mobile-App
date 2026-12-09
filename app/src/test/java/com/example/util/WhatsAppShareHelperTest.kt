package com.example.util

import com.example.data.PartyEntity
import com.example.data.PartyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsAppShareHelperTest {

    @Test
    fun normalizesIndianAndInternationalPhoneFormatsForWhatsAppJid() {
        assertEquals("919876543210@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("9876543210"))
        assertEquals("919876543210@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("09876543210"))
        assertEquals("919876543210@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("+91 98765-43210"))
        assertEquals("919876543210@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("0091 98765 43210"))
        assertEquals("919876543210@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("9876543210 / 9123456789"))
        assertEquals("8801711000000@s.whatsapp.net", WhatsAppShareHelper.buildWhatsAppJid("+880 1711-000000"))

        assertNull(WhatsAppShareHelper.buildWhatsAppJid(""))
        assertNull(WhatsAppShareHelper.buildWhatsAppJid("12345"))
        assertNull(WhatsAppShareHelper.buildWhatsAppJid("not-a-phone"))
    }

    @Test
    fun resolvesPartyWhatsappPhoneWithFallbackToPrimaryPhone() {
        val partyWithBoth = PartyEntity(
            id = 1L,
            name = "Apex Traders",
            area = "Kolkata",
            partyGroup = "General",
            phone = "9830011111",
            whatsappPhone = "9830022222",
            balance = 0.0,
            type = PartyType.RECEIVABLE,
            lastBillLabel = "Today"
        )
        assertEquals("9830022222", WhatsAppShareHelper.resolvePartyPhone(partyWithBoth))

        val partyOnlyPhone = partyWithBoth.copy(whatsappPhone = "   ")
        assertEquals("9830011111", WhatsAppShareHelper.resolvePartyPhone(partyOnlyPhone))

        val partyNoPhone = partyWithBoth.copy(whatsappPhone = "", phone = "")
        assertEquals("9830099999", WhatsAppShareHelper.resolvePartyPhone(partyNoPhone, fallbackPhone = "9830099999"))
    }
}
