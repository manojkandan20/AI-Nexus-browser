package com.manoj.nexus

import com.manoj.nexus.ai.ChangeIntel
import com.manoj.nexus.ai.ClaimKind
import com.manoj.nexus.ai.ConfidenceMeter
import com.manoj.nexus.ai.FocusGuardian
import com.manoj.nexus.ai.FormField
import com.manoj.nexus.ai.FormNavigator
import com.manoj.nexus.ai.GraphEdge
import com.manoj.nexus.ai.GraphNode
import com.manoj.nexus.ai.Handoff
import com.manoj.nexus.ai.IntentNavigator
import com.manoj.nexus.ai.Investigator
import com.manoj.nexus.ai.JourneyBuilder
import com.manoj.nexus.ai.KnowledgeGraph
import com.manoj.nexus.ai.LearningJourney
import com.manoj.nexus.ai.LifeArea
import com.manoj.nexus.ai.OpportunityKind
import com.manoj.nexus.ai.OpportunityRadar
import com.manoj.nexus.ai.OwnershipInputs
import com.manoj.nexus.ai.OwnershipSimulator
import com.manoj.nexus.ai.SkillRunner
import com.manoj.nexus.ai.SkillStep
import com.manoj.nexus.ai.SkillStepType
import com.manoj.nexus.ai.Universe
import com.manoj.nexus.ai.WhatIfInputs
import com.manoj.nexus.ai.WhatIfLab
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuturesTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    @Test fun hostOfStripsWww() {
        assertEquals("example.com", hostOf("https://www.example.com/a?b=c"))
        assertEquals("news.ycombinator.com", hostOf("news.ycombinator.com/item"))
        assertEquals("", hostOf(""))
    }

    // 6. Confidence meter
    @Test fun confidenceRewardsStrongFreshAgreeingSources() {
        val strong = ConfidenceMeter.assess(
            "how does upi payment work", "UPI payment works by linking a bank account to a virtual address. Updated 2027.",
            listOf("https://www.npci.org.in/upi", "https://rbi.org.in/upi", "https://en.wikipedia.org/wiki/UPI"),
            listOf("UPI payment system bank account virtual address 2027", "UPI bank account payment address RBI 2026", "UPI payment bank virtual address"),
            2027,
        )
        val weak = ConfidenceMeter.assess("how does upi payment work", "Something.", listOf("https://someblog.blogspot.com/x"), listOf("random post 2015"), 2027)
        assertTrue("strong ${strong.overall} > weak ${weak.overall}", strong.overall > weak.overall)
        assertEquals(4, strong.factors.size)
        assertTrue(weak.gaps.any { it.contains("one source") })
    }

    @Test fun confidenceFindsNumberClashes() {
        val c = ConfidenceMeter.numberClashes(listOf("Battery lasts 10 hours", "battery gives 16 hours of use"))
        assertEquals(1, c.size)
        assertTrue(c.first().contains("battery"))
    }

    // 18. What-if lab
    @Test fun whatIfProfitAndBreakEven() {
        val o = WhatIfLab.project(WhatIfInputs(investment = 1_200_000.0, rentPerMonth = 50_000.0, staff = 4, salaryPerStaff = 20_000.0, pricePerOrder = 200.0, customersPerDay = 100, otherCostsPerMonth = 30_000.0, costOfGoodsPercent = 40.0, openDaysPerMonth = 25))
        assertEquals(500_000.0, o.revenue, 0.01)
        assertEquals(200_000.0 + 160_000.0, o.costs, 0.01)
        assertEquals(140_000.0, o.profit, 0.01)
        assertEquals(9, o.breakEvenMonths)
        assertNull(o.runwayMonths)
        assertEquals(54, o.breakEvenCustomersPerDay) // fixed 160,000 ÷ (₹120 margin × 25 days)
    }

    @Test fun whatIfLossGivesRunway() {
        val o = WhatIfLab.project(WhatIfInputs(investment = 600_000.0, customersPerDay = 10))
        assertTrue(o.profit < 0)
        assertNotNull(o.runwayMonths)
        assertEquals(3, WhatIfLab.scenarios(WhatIfInputs()).size)
        assertTrue(WhatIfLab.money(250_000.0).contains("lakh"))
    }

    // 2. Ownership simulator
    @Test fun ownershipCostIncludesRepairsAndResale() {
        val r = OwnershipSimulator.run(OwnershipInputs(price = 100_000.0, years = 3, repairPerYear = 2_000.0, batteryLossPerYear = 10.0, resalePercentAfter = 30.0))
        assertEquals(100_000.0 + 6_000.0 - 30_000.0, r.totalCost, 0.01)
        assertEquals(70.0, r.years.last().batteryHealth, 0.01)
        assertTrue(r.notes.any { it.contains("battery", ignoreCase = true) })
    }

    // 3 & 10. Journeys and replay
    private fun h(url: String, title: String, t: Long, s: Long, kw: List<String>) = HistoryEntry(url, title, t, s, kw)

    @Test fun journeyQueryUnderstandsTime() {
        val (from, to, words) = JourneyBuilder.parseQuery("show me everything I researched about restaurant equipment three months ago", now)
        assertTrue(from < now - 80 * day && to > now - 100 * day && to < now - 50 * day)
        assertEquals(listOf("restaurant", "equipment"), words)
    }

    @Test fun journeySearchAndReplay() {
        val old = now - 90 * day
        val history = listOf(
            h("https://shop.example.com/oven", "Commercial oven", old + 600_000, 7, listOf("restaurant", "oven")),
            h("https://ads.example.com/x", "Ad page", old + 590_000, 7, listOf("restaurant")),
            h("https://www.google.com/search?q=restaurant+equipment", "restaurant equipment - Search", old, 7, listOf("restaurant", "equipment")),
            h("https://news.example.com", "News", now - day, 8, listOf("news")),
        ).sortedByDescending { it.time }
        val found = JourneyBuilder.search(history, "restaurant equipment three months ago", now)
        assertEquals(1, found.size)
        val replay = JourneyBuilder.replay(found.first(), kept = setOf("https://shop.example.com/oven"), openItems = listOf("Compare 3 suppliers"))
        assertEquals("restaurant equipment", replay.wanted)
        assertTrue(replay.shortlisted.any { it.url.contains("oven") })
        assertTrue(replay.rejected.any { it.first.url.contains("ads") && it.second.contains("seconds") })
        assertEquals(listOf("Compare 3 suppliers"), replay.incomplete)
    }

    // 9. Investigator
    @Test fun investigatorClassifiesClaims() {
        assertEquals(ClaimKind.Advert, Investigator.classify("Buy now and get 20% off with code SAVE"))
        assertEquals(ClaimKind.Opinion, Investigator.classify("I think this is the best browser"))
        assertEquals(ClaimKind.Unverified, Investigator.classify("The company reportedly plans a new model"))
        assertEquals(ClaimKind.Fact, Investigator.classify("According to the 2026 survey, 64 percent of users switched"))
        val plan = Investigator.plan("Research AI browser innovations")
        assertEquals(5, plan.subQuestions.size)
        assertTrue(Investigator.gaps(plan, "").size == 5)
    }

    // 8. Radar
    @Test fun radarPicksKindsPerInterest() {
        val ops = OpportunityRadar.scan(listOf("UX design", "restaurant business", "UX design"))
        assertEquals(6, ops.size)
        assertEquals(OpportunityKind.Jobs, ops.first().kind)
        assertTrue(ops.any { it.interest == "restaurant business" && it.kind == OpportunityKind.Business })
    }

    // 14. Forms
    @Test fun formGuideGroupsFieldsAndFlagsSensitive() {
        val fields = FormNavigator.parse(listOf(
            "name\tFull name\ttext\t1",
            "email\tEmail\temail\t1",
            "phone\tMobile number\ttel\t0",
            "pin\tPin code\ttext\t1",
            "pan\tPAN number\ttext\t1",
            "pwd\tPassword\tpassword\t1",
            "cv\tUpload resume\tfile\t1",
            "go\tSubmit\tsubmit\t0",
        ).joinToString("\n"))
        assertEquals(8, fields.size)
        val g = FormNavigator.guide(fields)
        assertTrue(g.steps.size <= 5)
        assertTrue(g.steps.flatMap { it.fields }.none { it.type == "submit" })
        assertTrue(g.sensitive.any { it.id == "pwd" } && g.sensitive.any { it.id == "pan" })
        assertTrue(g.documents.contains("PAN card") && g.documents.contains("Resume (PDF)"))
        assertEquals(6, g.missingRequired.size)
        assertTrue(FormNavigator.explain(FormField("ifsc", "IFSC code", "text", true)).contains("bank"))
    }

    // 15. Change intelligence
    @Test fun changeIntelExplainsPriceDrop() {
        val r = ChangeIntel.compare("Phone X. Price ₹20,000. In stock.", "Phone X. Price ₹17,000. In stock.")
        assertTrue(r.changed)
        assertEquals("Price", r.kind)
        assertTrue(r.headline.contains("dropped"))
        assertFalse(ChangeIntel.compare("Same text here.", "Same text here.").changed)
        assertEquals("Availability", ChangeIntel.compare("Shoes. Available.", "Shoes. Sold out.").kind)
    }

    // 12. Skills
    @Test fun skillConditionSkipsToCheckpoint() {
        val steps = listOf(
            SkillStep(SkillStepType.Search, "{input} jobs Bangalore"),
            SkillStep(SkillStepType.IfContains, "remote"),
            SkillStep(SkillStepType.Ask, "List the roles"),
            SkillStep(SkillStepType.Checkpoint, "Review shortlist"),
            SkillStep(SkillStepType.Save, "Job search"),
        )
        val bound = SkillRunner.bind(steps, "UX designer")
        assertEquals("UX designer jobs Bangalore", bound.first().value)
        assertEquals(3, SkillRunner.next(bound, 1, "office only"))
        assertEquals(2, SkillRunner.next(bound, 1, "Remote friendly"))
    }

    // 19. Focus
    @Test fun focusFlagsUnrelatedEntertainment() {
        assertTrue(FocusGuardian.isDistracting("https://www.youtube.com/watch?v=1", "Funny cats", "finish portfolio case study"))
        assertFalse(FocusGuardian.isDistracting("https://www.youtube.com/watch?v=2", "Portfolio case study tips", "finish portfolio case study"))
        assertFalse(FocusGuardian.isDistracting("https://figma.com", "File", "finish portfolio"))
    }

    // 4. Universe
    @Test fun universeFindsCrossAreaLinks() {
        val g = KnowledgeGraph(listOf(GraphNode("design", 3), GraphNode("healthcare", 3), GraphNode("figma", 2)), listOf(GraphEdge("design", "healthcare", 2), GraphEdge("design", "figma", 3)))
        val links = Universe.unexpected(g)
        assertEquals(1, links.size)
        assertEquals(LifeArea.Design, links.first().areaA)
        assertEquals(LifeArea.Health, links.first().areaB)
    }

    // 17. Learning
    @Test fun learningNextStage() {
        assertEquals(6, LearningJourney.curriculum("SQL").size)
        assertEquals(2, LearningJourney.nextStage(setOf(0, 1), emptyMap(), 6))
        assertEquals(4, LearningJourney.nextStage((0..5).toSet(), mapOf(4 to 40, 1 to 60), 6))
    }

    // 1. Intent navigator
    @Test fun intentTemplatesFitTheGoal() {
        val t = IntentNavigator.template("I want to start a vegetarian restaurant in Chennai")
        assertEquals(LifeArea.Business, t.category)
        assertTrue(t.sections.contains("Equipment") && t.checklist.size >= 5 && t.budgetLines.isNotEmpty())
        assertEquals(LifeArea.Travel, IntentNavigator.template("Plan a trip to Goa").category)
    }

    // 20. Hand-off
    @Test fun handoffRoundTrips() {
        val text = Handoff.encode(listOf("title" to "Goa trip", "notes" to "Line one\nLine\ttwo"))
        val back = Handoff.decode("Sent from my phone\n$text")
        assertEquals("Goa trip", back!!.first { it.first == "title" }.second)
        assertEquals("Line one\nLine two", back.first { it.first == "notes" }.second)
        assertNull(Handoff.decode("nothing here"))
    }
}
