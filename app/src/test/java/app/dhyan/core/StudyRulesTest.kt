package app.dhyan.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyRulesTest {

    @Test
    fun `bare domains normalise`() {
        assertEquals("instagram.com", StudyRules.normalizeDomain("Instagram.com"))
    }

    @Test
    fun `full urls normalise to the host`() {
        assertEquals(
            "youtube.com",
            StudyRules.normalizeDomain("https://www.youtube.com/watch?v=abc#t=10"),
        )
    }

    @Test
    fun `search text is not a domain`() {
        assertNull(StudyRules.normalizeDomain("how to study for neet"))
        assertNull(StudyRules.normalizeDomain(""))
        assertNull(StudyRules.normalizeDomain("localhost"))
    }

    @Test
    fun `subdomains match their rule`() {
        assertTrue(StudyRules.matches("instagram.com", "www.instagram.com"))
        assertTrue(StudyRules.matches("instagram.com", "edits.instagram.com"))
        assertFalse(StudyRules.matches("instagram.com", "notinstagram.com"))
    }

    @Test
    fun `blocked rule wins over productive allowlist`() {
        val rules = listOf(
            WebsiteRule("instagram.com", allowed = true),
            WebsiteRule("instagram.com", allowed = false, strict = true),
        )
        assertEquals(WebsiteDecision.BLOCK_STRICT, StudyRules.decide("instagram.com", rules, false))
    }

    @Test
    fun `productive mode allows only the allowlist`() {
        val rules = listOf(WebsiteRule("ncert.nic.in", allowed = true))
        assertEquals(WebsiteDecision.ALLOW, StudyRules.decide("ncert.nic.in", rules, true))
        assertEquals(WebsiteDecision.BLOCK, StudyRules.decide("instagram.com", rules, true))
    }

    @Test
    fun `productive mode is off outside focus-style checks`() {
        assertEquals(
            WebsiteDecision.ALLOW,
            StudyRules.decide("instagram.com", emptyList(), false),
        )
    }

    @Test
    fun `channels require a whole-token match`() {
        val rules = listOf(ChannelRule(handle = "@hi"))
        assertFalse(StudyRules.channelAllowed("this video is history", rules))
        assertTrue(StudyRules.channelAllowed("@hi", rules))
    }

    @Test
    fun `channel labels also match`() {
        val rules = listOf(ChannelRule(handle = "@khanacademy", label = "Khan Academy"))
        assertTrue(StudyRules.channelAllowed("Khan Academy", rules))
    }

    @Test
    fun `a youtube feed is not mistaken for a player`() {
        assertTrue(StudyRules.looksLikeYouTubeFeed(listOf("Home", "Shorts", "Subscribe")))
        assertFalse(StudyRules.looksLikeYouTubeFeed(listOf("Home", "12:04")))
    }
}
