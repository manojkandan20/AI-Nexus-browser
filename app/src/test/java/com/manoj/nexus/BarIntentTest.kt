package com.manoj.nexus

import com.manoj.nexus.data.WebAi
import com.manoj.nexus.data.pageQuestion
import com.manoj.nexus.data.webAiUrl
import com.manoj.nexus.ui.BarIntent
import com.manoj.nexus.ui.barChoices
import com.manoj.nexus.ui.pickIntent
import org.junit.Assert.assertEquals
import org.junit.Test

/** Enter must always do the same simple thing. */
class BarIntentTest {
    private val texts = listOf("How does UPI work?", "Plan a three-day family trip under ₹20,000", "best budget laptop")

    @Test fun wordsSearchTheWeb() = texts.forEach { assertEquals(it, BarIntent.Web, pickIntent(it)) }

    @Test fun anAddressOpensTheSite() = assertEquals(BarIntent.Site, pickIntent("https://example.com/a"))

    @Test fun entersChoiceIsFirst() = (texts + "https://example.com").forEach { t ->
        listOf(true, false).forEach { ai -> assertEquals(t, pickIntent(t), barChoices(t, ai).first()) }
    }

    @Test fun answersShowOnlyWithAnAi() {
        assertEquals(listOf(BarIntent.Web, BarIntent.Ai, BarIntent.Task), barChoices("How does UPI work?", aiOn = false))
        assertEquals(listOf(BarIntent.Web, BarIntent.Ai, BarIntent.Task, BarIntent.Answer), barChoices("How does UPI work?", aiOn = true))
    }

    @Test fun askingSendsEverythingToTheAi() = (texts + "https://example.com").forEach { t ->
        assertEquals(BarIntent.Ai, pickIntent(t, asking = true))
        assertEquals(listOf(BarIntent.Ai, BarIntent.Web), barChoices(t, aiOn = false, asking = true))
    }

    @Test fun aiQuestionsAreEncoded() =
        assertEquals("https://www.google.com/search?udm=50&q=rent+%26+tax%3F", webAiUrl(WebAi.Google, " rent & tax? "))

    @Test fun pageQuestionsCarryTheAddressOnly() =
        assertEquals("Summarise\n\nPage: Hello https://a.com/v?id=1", pageQuestion("Summarise", "Hello", "https://a.com/v?id=1#part"))
}
