package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.WhatsAppChannelHelper
import com.example.data.WhatsAppChannelsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WhatsAppChannelsTest {

    @Test
    fun normalizeChannelUrlAcceptsValidLinksAndRejectsOthers() {
        assertEquals(
            "https://whatsapp.com/channel/0029VaAbCdEf",
            WhatsAppChannelHelper.normalizeChannelUrl("https://whatsapp.com/channel/0029VaAbCdEf"),
        )
        assertEquals(
            "https://whatsapp.com/channel/0029VaAbCdEf",
            WhatsAppChannelHelper.normalizeChannelUrl("Join here: http://www.whatsapp.com/channel/0029VaAbCdEf now"),
        )
        assertNull(WhatsAppChannelHelper.normalizeChannelUrl("https://example.com/not-whatsapp"))
        assertNull(WhatsAppChannelHelper.normalizeChannelUrl("   "))
    }

    @Test
    fun parseWhatsAppJobPostExtractsRoleCompanyAndCleansFormatting() {
        val raw = """
            🔥 *URGENTLY HIRING!*
            *Role:* Senior Android Engineer
            *Company:* Acme Fintech
            Location: Remote
            Build _Kotlin_ and *Jetpack Compose* banking apps.
            Send CV to jobs@acmefintech.com
        """.trimIndent()

        val parsed = WhatsAppChannelHelper.parseWhatsAppJobPost(raw)
        assertEquals("Senior Android Engineer", parsed.jobTitle)
        assertEquals("Acme Fintech", parsed.companyName)
        assertEquals("jobs@acmefintech.com", parsed.applicationContact)
        assertFalse(parsed.isPureChannelLink)
        assertTrue(parsed.cleanedDescription.contains("Kotlin"))
        assertFalse(parsed.cleanedDescription.contains("*Role:*"))
    }

    @Test
    fun parsePureChannelLinkIsDetected() {
        val parsed = WhatsAppChannelHelper.parseWhatsAppJobPost(
            "Follow https://whatsapp.com/channel/0029VaJobsHub",
        )
        assertTrue(parsed.isPureChannelLink)
        assertEquals("https://whatsapp.com/channel/0029VaJobsHub", parsed.detectedChannelUrl)
    }

    @Test
    fun channelsStoreSavesAndRemovesOffline() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WhatsAppChannelsStore(context)

        val addRes = store.addChannel(
            name = "Daily Tech Jobs",
            rawUrl = "https://whatsapp.com/channel/0029VaTechDaily",
            category = "Tech",
            notes = "Android & backend roles",
        )
        assertTrue(addRes.isSuccess)
        val saved = store.channelsFlow.first()
        assertTrue(saved.any { it.name == "Daily Tech Jobs" })

        val id = addRes.getOrThrow().id
        store.removeChannel(id)
        val after = store.channelsFlow.first()
        assertFalse(after.any { it.id == id })
    }
}
