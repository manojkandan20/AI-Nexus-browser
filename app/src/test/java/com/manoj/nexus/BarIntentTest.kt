package com.manoj.nexus

import com.manoj.nexus.ui.BarIntent
import com.manoj.nexus.ui.barChoices
import com.manoj.nexus.ui.pickIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one bar has to guess right, because Enter follows the guess. */
class BarIntentTest {
    @Test fun aTaskGoesToNexus() {
        assertEquals(BarIntent.Task, pickIntent("Plan a three-day family trip under ₹20,000", answerFirst = true))
        assertEquals(BarIntent.Task, pickIntent("Learn the basics of AI agents", answerFirst = false))
    }

    @Test fun aQuestionFollowsTheAnswerSetting() {
        assertEquals(BarIntent.Answer, pickIntent("How does UPI work?", answerFirst = true))
        assertEquals(BarIntent.Web, pickIntent("How does UPI work?", answerFirst = false))
    }

    @Test fun anAddressOpensTheSite() {
        assertEquals(BarIntent.Site, pickIntent("https://example.com/a", answerFirst = true))
        assertTrue(BarIntent.Task !in barChoices("https://example.com/a"))
    }

    @Test fun theSuggestionIsAlwaysOneOfTheChoicesShown() {
        listOf("Plan a three-day family trip under ₹20,000", "How does UPI work?", "https://example.com").forEach { t ->
            listOf(true, false).forEach { a -> assertTrue(t, pickIntent(t, a) in barChoices(t)) }
        }
    }
}
