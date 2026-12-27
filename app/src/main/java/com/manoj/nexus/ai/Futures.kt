package com.manoj.nexus.ai

import com.manoj.nexus.data.HistoryEntry
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The logic behind the AI Life Workspace modules. Everything here is plain Kotlin with no Android
 * calls, so it runs on the phone without a network and is covered by unit tests (app/src/test).
 * AI, when connected, adds to these results; it never replaces the explanation of how they were made.
 */

// ------------------------------------------------------------------ 6. Decision Confidence Meter

data class ConfidenceFactor(val label: String, val level: String, val score: Int, val why: String)
data class ConfidenceReport(val overall: Int, val factors: List<ConfidenceFactor>, val gaps: List<String>, val couldChange: List<String>)

object ConfidenceMeter {
    private val strongHosts = listOf(".gov", ".gov.in", ".nic.in", ".edu", ".ac.in", "who.int", "un.org", "rbi.org.in", "sebi.gov.in", "nature.com", "science.org", "nih.gov", "wikipedia.org", "reuters.com", "apnews.com", "bbc.", "thehindu.com", "ieee.org", "acm.org", "github.com", "developer.android.com", "mozilla.org")
    private val weakHosts = listOf("blogspot.", "medium.com", "quora.com", "reddit.com", "pinterest.", "facebook.com", "instagram.com", "tiktok.com", "x.com", "twitter.com")

    fun hostScore(url: String): Int {
        val h = hostOf(url)
        return when {
            h.isBlank() -> 40
            strongHosts.any { h.endsWith(it.trimStart('.')) || h.contains(it) } -> 90
            weakHosts.any { h.contains(it) } -> 45
            else -> 65
        }
    }

    /**
     * Scores how far an answer can be trusted from what is known about its sources.
     * [sourceTexts] are titles or snippets; [question] is what was asked; [currentYear] makes the result testable.
     * The number is an explainable indicator, not a probability.
     */
    fun assess(question: String, answer: String, sourceUrls: List<String>, sourceTexts: List<String>, currentYear: Int): ConfidenceReport {
        val n = sourceUrls.size
        // Reliability: average source quality, and a small bonus for having several independent sites.
        val hosts = sourceUrls.map(::hostOf).filter { it.isNotBlank() }.distinct()
        val reliability = if (n == 0) 20 else min(100, sourceUrls.map(::hostScore).average().roundToInt() + min(10, (hosts.size - 1) * 3))

        // Freshness: the newest year mentioned in the sources or the answer.
        val years = Regex("\\b(19|20)\\d{2}\\b").findAll((sourceTexts + answer).joinToString(" ")).map { it.value.toInt() }.filter { it <= currentYear }.toList()
        val newest = years.maxOrNull()
        val freshness = when {
            newest == null -> 50
            currentYear - newest <= 1 -> 90
            currentYear - newest <= 3 -> 70
            currentYear - newest <= 6 -> 45
            else -> 25
        }

        // Agreement: how much the sources talk about the same things, and whether their numbers clash.
        val sets = sourceTexts.map { TextTools.contentWords(it).toSet() }.filter { it.isNotEmpty() }
        val overlap = if (sets.size < 2) 0.0 else {
            val pairs = sets.indices.flatMap { i -> (i + 1 until sets.size).map { j -> i to j } }
            pairs.map { (i, j) -> (sets[i] intersect sets[j]).size.toDouble() / max(1, min(sets[i].size, sets[j].size)) }.average()
        }
        val clashes = numberClashes(sourceTexts)
        val agreement = when {
            sets.size < 2 -> 40
            else -> (45 + overlap * 60 - clashes.size * 12).roundToInt().coerceIn(10, 95)
        }

        // Gaps: parts of the question the answer never touches.
        val asked = TextTools.contentWords(question).filter { it.length > 3 }.distinct()
        val said = TextTools.contentWords(answer).toSet()
        val missing = asked.filter { it !in said }
        val gaps = buildList {
            missing.take(3).forEach { add("The answer doesn't cover \"$it\".") }
            if (n == 0) add("No sources were found.")
            if (n == 1) add("Only one source, so nothing confirms it.")
            if (newest == null) add("No dates, so it's unclear how current this is.")
            clashes.forEach { add(it) }
        }
        val gapScore = (100 - gaps.size * 15).coerceIn(10, 100)

        val factors = listOf(
            ConfidenceFactor("Source reliability", level(reliability), reliability, if (n == 0) "No sources." else "${hosts.size} different sites; the strongest is ${hosts.maxByOrNull { hostScore("https://$it") } ?: "unknown"}."),
            ConfidenceFactor("Information freshness", level(freshness), freshness, newest?.let { "Newest date mentioned: $it." } ?: "No dates found."),
            ConfidenceFactor("Evidence agreement", level(agreement), agreement, when {
                sets.size < 2 -> "Not enough sources to compare."
                clashes.isNotEmpty() -> "Sources disagree on ${clashes.size} figure(s)."
                else -> "Sources cover the same ground."
            }),
            ConfidenceFactor("Missing information", "${gaps.size} gap${if (gaps.size == 1) "" else "s"}", gapScore, if (gaps.isEmpty()) "No obvious gaps." else gaps.first()),
        )
        val overall = (reliability * 0.35 + freshness * 0.2 + agreement * 0.25 + gapScore * 0.2).roundToInt().coerceIn(0, 100)
        val couldChange = buildList {
            if (freshness < 70) add("Newer information than these sources have.")
            if (n < 3) add("More independent sources.")
            if (clashes.isNotEmpty()) add("Settling which of the clashing figures is right.")
            if (missing.isNotEmpty()) add("Answers about ${missing.take(2).joinToString(" and ")}.")
        }
        return ConfidenceReport(overall, factors, gaps, couldChange)
    }

    fun level(score: Int) = when { score >= 75 -> "High"; score >= 50 -> "Medium"; else -> "Low" }

    /** Finds the same keyword followed by different numbers in different texts, e.g. "battery 10 hours" vs "battery 14 hours". */
    fun numberClashes(texts: List<String>): List<String> {
        val re = Regex("([a-zA-Z]{4,})\\D{0,12}?(\\d+(?:[.,]\\d+)?)")
        val seen = mutableMapOf<String, MutableSet<String>>()
        texts.forEach { t ->
            re.findAll(t.lowercase()).forEach { m ->
                val k = m.groupValues[1]
                if (k !in TextTools.STOP) seen.getOrPut(k) { mutableSetOf() }.add(m.groupValues[2].replace(",", ""))
            }
        }
        return seen.filter { (_, v) -> v.size > 1 && v.mapNotNull { it.toDoubleOrNull() }.let { d -> d.size > 1 && (d.max() - d.min()) / max(1.0, d.max()) > 0.15 } }
            .entries.take(3).map { (k, v) -> "Sources give different numbers for \"$k\": ${v.take(3).joinToString(", ")}." }
    }
}

// ------------------------------------------------------------------ 18. What-if Decision Lab

data class WhatIfInputs(
    val investment: Double = 2_000_000.0,
    val rentPerMonth: Double = 60_000.0,
    val staff: Int = 5,
    val salaryPerStaff: Double = 18_000.0,
    val pricePerOrder: Double = 250.0,
    val customersPerDay: Int = 80,
    val otherCostsPerMonth: Double = 40_000.0,
    val costOfGoodsPercent: Double = 35.0,
    val openDaysPerMonth: Int = 26,
)

data class WhatIfOutcome(
    val name: String,
    val revenue: Double,
    val costs: Double,
    val profit: Double,
    val breakEvenMonths: Int?,
    val runwayMonths: Int?,
    val breakEvenCustomersPerDay: Int,
)

object WhatIfLab {
    fun project(i: WhatIfInputs, name: String = "Base"): WhatIfOutcome {
        val revenue = i.pricePerOrder * i.customersPerDay * i.openDaysPerMonth
        val goods = revenue * i.costOfGoodsPercent / 100
        val fixed = i.rentPerMonth + i.staff * i.salaryPerStaff + i.otherCostsPerMonth
        val costs = goods + fixed
        val profit = revenue - costs
        val marginPerOrder = i.pricePerOrder * (1 - i.costOfGoodsPercent / 100)
        val beCustomers = if (marginPerOrder <= 0) Int.MAX_VALUE else ceil(fixed / (marginPerOrder * i.openDaysPerMonth)).toInt()
        return WhatIfOutcome(
            name, revenue, costs, profit,
            breakEvenMonths = if (profit > 0) ceil(i.investment / profit).toInt() else null,
            runwayMonths = if (profit < 0) (i.investment / -profit).toInt() else null,
            breakEvenCustomersPerDay = beCustomers,
        )
    }

    /** Pessimistic, base and optimistic cases from the same inputs, so the person sees a range, not one number. */
    fun scenarios(i: WhatIfInputs): List<WhatIfOutcome> = listOf(
        project(i.copy(customersPerDay = (i.customersPerDay * 0.7).roundToInt(), otherCostsPerMonth = i.otherCostsPerMonth * 1.15), "Cautious"),
        project(i, "Expected"),
        project(i.copy(customersPerDay = (i.customersPerDay * 1.3).roundToInt()), "Hopeful"),
    )

    fun explain(i: WhatIfInputs): List<String> {
        val base = project(i)
        val fmt = { d: Double -> money(d) }
        return buildList {
            add("At ${i.customersPerDay} customers a day and ${fmt(i.pricePerOrder)} an order, monthly sales are about ${fmt(base.revenue)}.")
            add("Fixed costs (rent, ${i.staff} staff, other) are ${fmt(i.rentPerMonth + i.staff * i.salaryPerStaff + i.otherCostsPerMonth)} a month; goods take ${i.costOfGoodsPercent.roundToInt()}% of sales.")
            if (base.profit > 0) add("That leaves about ${fmt(base.profit)} a month, so the ${fmt(i.investment)} investment comes back in about ${base.breakEvenMonths} months.")
            else add("That loses about ${fmt(-base.profit)} a month, so the ${fmt(i.investment)} lasts about ${base.runwayMonths} months.")
            add("You break even at about ${base.breakEvenCustomersPerDay} customers a day.")
            add("These are estimates from your own numbers, not a forecast.")
        }
    }

    fun money(d: Double): String {
        val a = abs(d)
        val s = when {
            a >= 10_000_000 -> "%.1f crore".format(a / 10_000_000)
            a >= 100_000 -> "%.1f lakh".format(a / 100_000)
            else -> "%,.0f".format(a)
        }
        return (if (d < 0) "-₹" else "₹") + s
    }
}

// ------------------------------------------------------------------ 2. Future Browsing Simulator (ownership)

data class OwnershipInputs(
    val price: Double = 70_000.0,
    val years: Int = 3,
    val repairPerYear: Double = 3_000.0,
    val batteryLossPerYear: Double = 12.0,
    val resalePercentAfter: Double = 35.0,
    val upgradeCost: Double = 0.0,
)

data class OwnershipYear(val year: Int, val cumulativeCost: Double, val batteryHealth: Double)
data class OwnershipResult(val totalCost: Double, val costPerMonth: Double, val years: List<OwnershipYear>, val notes: List<String>)

object OwnershipSimulator {
    fun run(i: OwnershipInputs): OwnershipResult {
        var cost = i.price
        val yearsList = (1..i.years).map { y ->
            cost += i.repairPerYear
            if (y == 2 && i.upgradeCost > 0) cost += i.upgradeCost
            OwnershipYear(y, cost, max(0.0, 100 - i.batteryLossPerYear * y))
        }
        val resale = i.price * i.resalePercentAfter / 100
        val total = cost - resale
        val battery = yearsList.lastOrNull()?.batteryHealth ?: 100.0
        val notes = buildList {
            add("Over ${i.years} years it costs about ${WhatIfLab.money(total)} after selling it for ${WhatIfLab.money(resale)}.")
            add("That's about ${WhatIfLab.money(total / (i.years * 12))} a month.")
            if (battery < 80) add("Battery health drops to about ${battery.roundToInt()}%, so plan for a battery replacement.")
            if (i.upgradeCost > 0) add("The upgrade in year 2 is included.")
        }
        return OwnershipResult(total, total / (i.years * 12), yearsList, notes)
    }
}

// ------------------------------------------------------------------ 3 & 10. Time Machine journeys and Browsing Replay

data class Journey(
    val sessionId: Long,
    val start: Long,
    val end: Long,
    val topic: String,
    val keywords: List<String>,
    val pages: List<HistoryEntry>,
)

data class ReplayStep(val title: String, val url: String, val seconds: Long)
data class Replay(
    val wanted: String,
    val explored: List<String>,
    val shortlisted: List<ReplayStep>,
    val rejected: List<Pair<ReplayStep, String>>,
    val incomplete: List<String>,
)

object JourneyBuilder {
    /** Groups history into research journeys, newest first. History is stored newest first. */
    fun journeys(history: List<HistoryEntry>): List<Journey> =
        history.groupBy { it.sessionId }.values.map { pages ->
            val ordered = pages.sortedBy { it.time }
            val kw = ordered.flatMap { it.keywords }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(6)
            Journey(
                ordered.first().sessionId, ordered.first().time, ordered.last().time,
                topic = kw.take(3).joinToString(", ").ifBlank { hostOf(ordered.first().url).ifBlank { "Browsing" } },
                keywords = kw, pages = ordered,
            )
        }.sortedByDescending { it.start }

    /**
     * Understands requests like "restaurant equipment three months ago" or "laptops last week":
     * returns the time window and the remaining topic words.
     */
    fun parseQuery(q: String, now: Long): Triple<Long, Long, List<String>> {
        val day = 86_400_000L
        val numbers = mapOf("a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "twelve" to 12)
        val lower = q.lowercase()
        var from = 0L; var to = now; var cleaned = lower
        val ago = Regex("(\\d+|a|an|one|two|three|four|five|six|seven|eight|nine|ten|twelve)\\s+(day|week|month|year)s?\\s+ago").find(lower)
        when {
            ago != null -> {
                val n = ago.groupValues[1].toIntOrNull() ?: numbers[ago.groupValues[1]] ?: 1
                val unit = when (ago.groupValues[2]) { "day" -> day; "week" -> 7 * day; "month" -> 30 * day; else -> 365 * day }
                val centre = now - n * unit
                from = centre - unit / 2 - unit / 2; to = centre + unit / 2 + unit / 2
                cleaned = lower.replace(ago.value, " ")
            }
            "yesterday" in lower -> { from = now - 2 * day; to = now - day / 2; cleaned = lower.replace("yesterday", " ") }
            "last week" in lower -> { from = now - 14 * day; to = now - 5 * day; cleaned = lower.replace("last week", " ") }
            "last month" in lower -> { from = now - 60 * day; to = now - 25 * day; cleaned = lower.replace("last month", " ") }
            "today" in lower -> { from = now - day; cleaned = lower.replace("today", " ") }
        }
        val filler = setOf("show", "me", "everything", "what", "researched", "research", "about", "looked", "at", "the", "i", "my", "find", "pages", "on", "from")
        val words = TextTools.words(cleaned).filter { it.length > 2 && it !in filler }
        return Triple(from, to, words)
    }

    fun search(history: List<HistoryEntry>, q: String, now: Long): List<Journey> {
        val (from, to, words) = parseQuery(q, now)
        return journeys(history.filter { it.time in from..to }).filter { j ->
            words.isEmpty() || words.any { w -> j.keywords.any { it.contains(w) } || j.pages.any { p -> p.title.lowercase().contains(w) } }
        }
    }

    /** Turns one journey into a story: what was wanted, explored, kept, dropped and left open. */
    fun replay(j: Journey, kept: Set<String>, openItems: List<String>): Replay {
        val steps = j.pages.mapIndexed { i, p ->
            val next = j.pages.getOrNull(i + 1)?.time ?: (p.time + 60_000)
            ReplayStep(p.title.ifBlank { hostOf(p.url) }, p.url, max(0, (next - p.time) / 1000))
        }
        val visits = j.pages.groupingBy { it.url }.eachCount()
        val searches = j.pages.mapNotNull { searchTermOf(it.url) }
        val wanted = searches.firstOrNull() ?: j.topic
        val shortlisted = steps.filter { it.url in kept || (visits[it.url] ?: 0) > 1 || it.seconds >= 90 }.distinctBy { it.url }
        val rejected = steps.filter { s -> searchTermOf(s.url) == null && shortlisted.none { it.url == s.url } }
            .distinctBy { it.url }
            .map { it to if (it.seconds < 20) "Left after ${it.seconds} seconds" else "Looked at, not kept" }
        return Replay(
            wanted = wanted,
            explored = j.pages.map { hostOf(it.url) }.filter { it.isNotBlank() }.distinct(),
            shortlisted = shortlisted,
            rejected = rejected,
            incomplete = openItems,
        )
    }

    fun searchTermOf(url: String): String? {
        val m = Regex("[?&](q|query|search_query|p|text)=([^&#]+)").find(url) ?: return null
        return runCatching { java.net.URLDecoder.decode(m.groupValues[2], "UTF-8") }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}

// ------------------------------------------------------------------ 9. Research Investigator

enum class ClaimKind(val label: String) { Fact("Fact"), Opinion("Opinion"), Advert("Advertising"), Unverified("Unverified") }
data class Claim(val text: String, val kind: ClaimKind, val source: String)
data class InvestigationPlan(val question: String, val subQuestions: List<String>)

object Investigator {
    private val adWords = listOf("buy now", "discount", "% off", "sponsored", "affiliate", "limited offer", "use code", "deal", "order now", "free shipping", "sale ends")
    private val opinionWords = listOf("i think", "i believe", "in my opinion", "we love", "best", "worst", "amazing", "terrible", "should", "must-have", "favourite", "favorite", "awesome", "beautiful")
    private val unverifiedWords = listOf("reportedly", "rumour", "rumor", "allegedly", "could be", "might", "sources say", "it is said", "claims", "unconfirmed", "leaked", "may ")

    fun plan(question: String): InvestigationPlan {
        val q = question.trim().trimEnd('?')
        val subject = q.replace(Regex("(?i)^(research|investigate|find out|study|analyse|analyze)\\s+"), "")
        return InvestigationPlan(q, listOf(
            "What is the current state of $subject?",
            "Who are the main players or options in $subject?",
            "What evidence or data supports the main claims?",
            "Where do sources disagree about $subject?",
            "What is still unknown or changing?",
        ))
    }

    fun classify(sentence: String): ClaimKind {
        val s = sentence.lowercase()
        return when {
            adWords.any { it in s } -> ClaimKind.Advert
            unverifiedWords.any { it in s } -> ClaimKind.Unverified
            opinionWords.any { Regex("\\b${Regex.escape(it.trim())}\\b").containsMatchIn(s) } -> ClaimKind.Opinion
            Regex("\\d").containsMatchIn(s) || Regex("\\b(according to|study|survey|report|data|percent|research)\\b").containsMatchIn(s) -> ClaimKind.Fact
            else -> ClaimKind.Unverified
        }
    }

    fun claims(texts: List<Pair<String, String>>, perSource: Int = 6): List<Claim> =
        texts.flatMap { (source, text) -> TextTools.summarize(text, "", perSource).map { Claim(it, classify(it), source) } }

    /** Sub-questions that none of the collected text addresses. */
    fun gaps(plan: InvestigationPlan, collected: String): List<String> {
        val have = TextTools.contentWords(collected).toSet()
        return plan.subQuestions.filter { sq -> TextTools.contentWords(sq).filter { it.length > 4 }.none { it in have } }
    }
}

// ------------------------------------------------------------------ 8. Opportunity Radar

enum class OpportunityKind(val label: String, val suffix: String) {
    Jobs("Job openings", "jobs hiring"),
    Business("Business ideas", "business opportunity India"),
    Trends("Technology trends", "latest trends 2027"),
    Grants("Competitions and grants", "competition grant fellowship apply"),
    Learning("Learning", "free course certificate"),
    Products("New products", "new launch"),
    Events("Events", "conference meetup event India"),
}

data class Opportunity(val interest: String, val kind: OpportunityKind, val query: String, val why: String)

object OpportunityRadar {
    fun scan(interests: List<String>, kinds: Set<OpportunityKind> = OpportunityKind.entries.toSet(), perInterest: Int = 3): List<Opportunity> {
        val clean = interests.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(8)
        return clean.flatMap { interest ->
            val order = kindsFor(interest).filter { it in kinds }
            order.take(perInterest).map { k -> Opportunity(interest, k, "$interest ${k.suffix}", "Because you follow $interest.") }
        }
    }

    /** Picks the most likely kinds of opportunity for an interest, so the radar doesn't show the same mix for everything. */
    fun kindsFor(interest: String): List<OpportunityKind> {
        val s = interest.lowercase()
        val first = when {
            Regex("design|developer|engineer|manager|ux|product|job|career|analyst").containsMatchIn(s) -> listOf(OpportunityKind.Jobs, OpportunityKind.Events, OpportunityKind.Learning)
            Regex("business|startup|restaurant|shop|store|brand").containsMatchIn(s) -> listOf(OpportunityKind.Business, OpportunityKind.Grants, OpportunityKind.Events)
            Regex("ai|tech|robot|software|app|browser|data").containsMatchIn(s) -> listOf(OpportunityKind.Trends, OpportunityKind.Products, OpportunityKind.Grants)
            Regex("learn|course|study|sql|python|language").containsMatchIn(s) -> listOf(OpportunityKind.Learning, OpportunityKind.Grants, OpportunityKind.Events)
            else -> listOf(OpportunityKind.Trends, OpportunityKind.Events, OpportunityKind.Learning)
        }
        return first + OpportunityKind.entries.filter { it !in first }
    }
}

// ------------------------------------------------------------------ 14. Smart Form Navigator

data class FormField(val id: String, val label: String, val type: String, val required: Boolean, val options: List<String> = emptyList(), val value: String = "")
data class FormStep(val title: String, val fields: List<FormField>)
data class FormGuide(
    val steps: List<FormStep>,
    val minutes: Int,
    val documents: List<String>,
    val missingRequired: List<FormField>,
    val sensitive: List<FormField>,
)

object FormNavigator {
    private val glossary = mapOf(
        "pan" to "Permanent Account Number: the 10-character tax ID on your PAN card.",
        "aadhaar" to "Your 12-digit Aadhaar number from UIDAI.",
        "ifsc" to "An 11-character bank branch code, printed on your cheque book.",
        "gst" to "Goods and Services Tax registration number (15 characters), for businesses.",
        "pincode" to "Your 6-digit postal code.",
        "pin code" to "Your 6-digit postal code.",
        "postal" to "Your postal code.",
        "zip" to "Your postal code.",
        "dob" to "Date of birth.",
        "date of birth" to "Date of birth, usually as day, month and year.",
        "nationality" to "The country you're a citizen of.",
        "marital" to "Whether you are single, married, divorced or widowed.",
        "father" to "Your father's full name as on your ID.",
        "mother" to "Your mother's full name as on your ID.",
        "occupation" to "What you do for work.",
        "annual income" to "Your total income in a year, before tax.",
        "uan" to "Universal Account Number for your provident fund.",
        "passport" to "The number on your passport's photo page.",
        "linkedin" to "The web address of your LinkedIn profile.",
        "portfolio" to "A link to your work samples.",
        "cover letter" to "A short letter explaining why you fit the role.",
        "resume" to "Your CV as a file, usually PDF.",
        "cv" to "Your resume as a file, usually PDF.",
        "notice period" to "How many days before you can join.",
        "ctc" to "Cost to company: your total yearly pay package.",
        "captcha" to "A check that you're human. You'll need to do this yourself.",
    )
    private val documentHints = mapOf(
        "pan" to "PAN card", "aadhaar" to "Aadhaar card", "passport" to "Passport", "resume" to "Resume (PDF)", "cv" to "Resume (PDF)",
        "photo" to "A recent photo", "signature" to "A scan of your signature", "address proof" to "Address proof", "ifsc" to "Bank account details",
        "income" to "Income proof such as payslips", "marksheet" to "Mark sheets", "certificate" to "Certificates", "gst" to "GST certificate",
    )
    private val sensitiveWords = listOf("password", "passcode", "otp", "cvv", "cvc", "card number", "pin", "aadhaar", "pan", "ssn", "social security", "account number", "captcha", "security answer")

    fun explain(f: FormField): String {
        val l = f.label.lowercase()
        glossary.entries.firstOrNull { l.contains(it.key) }?.let { return it.value }
        return when (f.type) {
            "email" -> "An email address you check."
            "tel" -> "A phone number, usually with your country code."
            "date" -> "A date."
            "file" -> "Upload a file."
            "checkbox" -> "Tick if it applies to you. Read the text before you tick."
            "select", "radio" -> if (f.options.isNotEmpty()) "Pick one: ${f.options.take(5).joinToString(", ")}." else "Pick one option."
            "number" -> "A number."
            "url" -> "A web address."
            else -> "Type ${f.label.lowercase().ifBlank { "the answer" }}."
        }
    }

    fun isSensitive(f: FormField): Boolean {
        val l = (f.label + " " + f.id).lowercase()
        return f.type == "password" || sensitiveWords.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(l) }
    }

    private fun category(f: FormField): String {
        val l = (f.label + " " + f.id).lowercase()
        return when {
            Regex("name|gender|dob|birth|age|marital|father|mother|nationality").containsMatchIn(l) -> "About you"
            Regex("email|phone|mobile|tel|contact").containsMatchIn(l) || f.type in listOf("email", "tel") -> "Contact"
            Regex("address|city|state|pin|zip|postal|country|street|district").containsMatchIn(l) -> "Address"
            Regex("pan|aadhaar|passport|bank|ifsc|account|income|gst|tax|uan|ctc|salary").containsMatchIn(l) -> "ID and money"
            Regex("resume|cv|photo|signature|upload|document|certificate").containsMatchIn(l) || f.type == "file" -> "Documents"
            Regex("experience|education|degree|college|company|role|skill|notice|portfolio|linkedin").containsMatchIn(l) -> "Experience"
            else -> "Other details"
        }
    }

    fun guide(fields: List<FormField>): FormGuide {
        val visible = fields.filter { it.type !in listOf("hidden", "submit", "button", "reset", "image") }
        val order = listOf("About you", "Contact", "Address", "Experience", "ID and money", "Documents", "Other details")
        val grouped = visible.groupBy(::category)
        var steps = order.mapNotNull { k -> grouped[k]?.let { FormStep(k, it) } }
        // Keep it to five steps at most by folding the smallest groups into "Other details".
        while (steps.size > 5) {
            val smallest = steps.dropLast(1).minBy { it.fields.size }
            steps = steps.filter { it !== smallest }.let { rest ->
                val last = rest.last()
                rest.dropLast(1) + FormStep(if (last.title == "Other details") last.title else "More details", last.fields + smallest.fields)
            }
        }
        val seconds = visible.sumOf { f ->
            when (f.type) { "file" -> 60; "textarea" -> 90; "checkbox", "radio" -> 5; "select" -> 8; "date" -> 15; else -> 12 }.toInt()
        }
        val docs = visible.flatMap { f -> documentHints.filter { (k, _) -> f.label.lowercase().contains(k) }.values }.distinct()
        return FormGuide(
            steps = steps,
            minutes = max(1, ceil(seconds / 60.0).toInt()),
            documents = docs,
            missingRequired = visible.filter { it.required && it.value.isBlank() },
            sensitive = visible.filter(::isSensitive),
        )
    }

    /** Reads the JSON-ish list that the page script returns: one field per line, tab-separated. */
    fun parse(raw: String): List<FormField> = raw.lines().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < 4) null else FormField(p[0], p[1].trim(), p[2].lowercase(), p[3] == "1", p.getOrNull(4)?.split('|')?.filter { it.isNotBlank() } ?: emptyList(), p.getOrNull(5) ?: "")
    }
}

// ------------------------------------------------------------------ 15. Website Change Intelligence

data class ChangeReport(val changed: Boolean, val kind: String, val headline: String, val why: String, val action: String, val added: List<String>, val removed: List<String>)

object ChangeIntel {
    private val priceRe = Regex("(₹|rs\\.?|inr|\\$|€|£)\\s?([\\d,]+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)

    fun firstPrice(text: String): Double? = priceRe.find(text)?.groupValues?.get(2)?.replace(",", "")?.toDoubleOrNull()

    fun compare(old: String, new: String, focus: String = ""): ChangeReport {
        val scope = { t: String -> if (focus.isBlank()) t else TextTools.sentences(t).filter { s -> TextTools.contentWords(focus).any { s.lowercase().contains(it) } }.joinToString(" ").ifBlank { t } }
        val a = scope(old); val b = scope(new)
        // Page changes are often short lines ("Price ₹17,000", "Sold out"), so split finer than reading sentences.
        val split = { t: String -> t.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }.filter { it.length >= 3 }.toSet() }
        val sa = split(a); val sb = split(b)
        val diff = TextTools.Change(added = (sb - sa).toList().take(30), removed = (sa - sb).toList().take(30))
        if (diff.added.isEmpty() && diff.removed.isEmpty()) return ChangeReport(false, "None", "No change", "The page says the same as last time.", "Nothing to do.", emptyList(), emptyList())
        val pOld = firstPrice(a); val pNew = firstPrice(b)
        val lowerNew = b.lowercase(); val lowerOld = a.lowercase()
        val (kind, headline, why, action) = when {
            pOld != null && pNew != null && pOld != pNew -> {
                val down = pNew < pOld
                val pct = (abs(pNew - pOld) / pOld * 100).roundToInt()
                listOf("Price", "Price ${if (down) "dropped" else "went up"} $pct%: ${pOld.toLong()} → ${pNew.toLong()}",
                    if (down) "It's cheaper than when you last looked." else "It costs more than when you last looked.",
                    if (down) "If you still want it, this is a better time to buy." else "Consider waiting or comparing other sellers.")
            }
            ("out of stock" in lowerNew || "unavailable" in lowerNew || "sold out" in lowerNew) && !("out of stock" in lowerOld || "sold out" in lowerOld) ->
                listOf("Availability", "Now out of stock", "You may not be able to buy it right now.", "Look for other sellers or watch for a restock.")
            ("in stock" in lowerNew || "available now" in lowerNew) && ("out of stock" in lowerOld || "sold out" in lowerOld) ->
                listOf("Availability", "Back in stock", "It became available again.", "If you need it, buy soon before it sells out.")
            Regex("polic|terms|privacy|refund|return").containsMatchIn(diff.added.joinToString(" ").lowercase()) ->
                listOf("Policy", "Policy wording changed", "Terms you agreed to may now be different.", "Read the changed lines below before you rely on the old terms.")
            Regex("experience|responsibilit|requirement|salary|location|apply").containsMatchIn(diff.added.joinToString(" ").lowercase()) ->
                listOf("Job", "Job details changed", "The role's requirements or details were updated.", "Check whether you still fit and update your application.")
            Regex("announce|launch|release|new|update").containsMatchIn(diff.added.joinToString(" ").lowercase()) ->
                listOf("News", "Something new was announced", "There's new information on the page.", "Read the new lines below.")
            else -> listOf("Content", "${diff.added.size} new and ${diff.removed.size} removed lines", "The page was edited.", "Skim the changes below.")
        }
        return ChangeReport(true, kind, headline, why, action, diff.added.take(8), diff.removed.take(8))
    }
}

// ------------------------------------------------------------------ 12. Skill Creator

enum class SkillStepType(val label: String, val hint: String) {
    Open("Open a site", "Web address"),
    Search("Search for", "Search words"),
    Read("Read the page", "What to pull out (optional)"),
    IfContains("If the page mentions", "Word or phrase; otherwise skip to the next checkpoint"),
    Ask("Ask Nexus", "Question about the page"),
    Save("Save to a goal", "Goal name"),
    Checkpoint("Checkpoint: wait for me", "What to check before going on"),
}

data class SkillStep(val type: SkillStepType, val value: String)

object SkillRunner {
    /** Fills {input} placeholders so one skill can be reused with different words, like a job title or city. */
    fun bind(steps: List<SkillStep>, input: String): List<SkillStep> = steps.map { it.copy(value = it.value.replace("{input}", input)) }

    /** Where to continue after a step, given what the page said. Conditions that fail skip to the next checkpoint. */
    fun next(steps: List<SkillStep>, index: Int, pageText: String): Int {
        val s = steps.getOrNull(index) ?: return steps.size
        if (s.type == SkillStepType.IfContains && !pageText.lowercase().contains(s.value.lowercase())) {
            val after = (index + 1 until steps.size).firstOrNull { steps[it].type == SkillStepType.Checkpoint }
            return after ?: steps.size
        }
        return index + 1
    }

    fun describe(steps: List<SkillStep>): String = steps.mapIndexed { i, s -> "${i + 1}. ${s.type.label}${if (s.value.isNotBlank()) ": ${s.value}" else ""}" }.joinToString("\n")
}

// ------------------------------------------------------------------ 19. Focus Guardian

object FocusGuardian {
    private val entertainment = listOf("youtube.com", "netflix.com", "instagram.com", "facebook.com", "x.com", "twitter.com", "reddit.com", "hotstar.com", "primevideo.com", "tiktok.com", "9gag.com", "cricbuzz.com", "spotify.com", "twitch.tv")
    fun isDistracting(url: String, title: String, objective: String): Boolean {
        val h = hostOf(url)
        if (h.isBlank()) return false
        val goalWords = TextTools.contentWords(objective).filter { it.length > 3 }
        val related = goalWords.any { title.lowercase().contains(it) || url.lowercase().contains(it) }
        return !related && entertainment.any { h.endsWith(it) }
    }
}

// ------------------------------------------------------------------ 4. Personal Knowledge Universe

enum class LifeArea(val label: String) { Work("Work"), Learning("Learning"), Business("Business"), Finance("Finance"), Travel("Travel"), Design("Design"), Health("Health"), Personal("Personal") }

data class UnexpectedLink(val a: String, val b: String, val areaA: LifeArea, val areaB: LifeArea, val shared: List<String>, val idea: String)

object Universe {
    fun areaOf(topic: String): LifeArea {
        val t = topic.lowercase()
        return when {
            Regex("design|ux|ui|figma|typography|colour|color|brand|interior").containsMatchIn(t) -> LifeArea.Design
            Regex("stock|fund|invest|tax|loan|bank|price|budget|money|finance|crypto|insurance").containsMatchIn(t) -> LifeArea.Finance
            Regex("trip|travel|hotel|flight|train|beach|visa|tour").containsMatchIn(t) -> LifeArea.Travel
            Regex("startup|business|restaurant|market|customer|sales|supplier|shop").containsMatchIn(t) -> LifeArea.Business
            Regex("course|learn|tutorial|python|sql|exam|study|lesson").containsMatchIn(t) -> LifeArea.Learning
            Regex("health|diet|fitness|yoga|doctor|hospital|medicine|nutrition").containsMatchIn(t) -> LifeArea.Health
            Regex("job|career|resume|interview|salary|meeting|project|team|ai|software").containsMatchIn(t) -> LifeArea.Work
            else -> LifeArea.Personal
        }
    }

    /** Topics from different areas that share words: hints of an idea that connects them. */
    fun unexpected(graph: KnowledgeGraph): List<UnexpectedLink> =
        graph.edges.mapNotNull { e ->
            val aa = areaOf(e.a); val bb = areaOf(e.b)
            if (aa == bb) null else UnexpectedLink(e.a, e.b, aa, bb, listOf(e.a, e.b), "Your ${aa.label.lowercase()} interest in ${e.a} meets your ${bb.label.lowercase()} interest in ${e.b}. Explore \"${e.a} for ${e.b}\".")
        }.sortedByDescending { it.shared.size }.take(5)
}

// ------------------------------------------------------------------ 17. Learning Journey

data class LearningStage(val title: String, val query: String)

object LearningJourney {
    fun curriculum(topic: String): List<LearningStage> {
        val t = topic.trim()
        return listOf(
            LearningStage("What $t is and why it matters", "$t introduction for beginners"),
            LearningStage("Core ideas of $t", "$t core concepts explained"),
            LearningStage("Hands-on practice", "$t exercises with solutions"),
            LearningStage("A small project", "$t beginner project ideas"),
            LearningStage("Common mistakes", "$t common mistakes"),
            LearningStage("Going further", "$t advanced topics"),
        )
    }

    /** The next stage to study: the first not done, or the weakest by quiz score. */
    fun nextStage(done: Set<Int>, scores: Map<Int, Int>, total: Int): Int? =
        (0 until total).firstOrNull { it !in done } ?: scores.filter { it.value < 70 }.minByOrNull { it.value }?.key
}

// ------------------------------------------------------------------ 1. Intent Navigator: goal workspace template

data class GoalTemplate(val category: LifeArea, val sections: List<String>, val checklist: List<String>, val budgetLines: List<String>)

object IntentNavigator {
    fun template(goal: String): GoalTemplate {
        val area = Universe.areaOf(goal)
        val g = goal.lowercase()
        return when {
            Regex("restaurant|cafe|shop|business|startup|store").containsMatchIn(g) -> GoalTemplate(LifeArea.Business,
                listOf("Business research", "Equipment", "Location", "Budget", "Suppliers", "Licences"),
                listOf("Research similar businesses nearby", "List the equipment you need", "Shortlist 3 locations", "Draft a budget", "Compare 3 suppliers", "Check licences and registrations", "Plan the opening"),
                listOf("Rent deposit", "Equipment", "Interiors", "Licences", "Staff (first 3 months)", "Marketing", "Buffer"))
            Regex("trip|travel|visit|holiday|vacation").containsMatchIn(g) -> GoalTemplate(LifeArea.Travel,
                listOf("Places", "Getting there", "Stay", "Budget", "Packing"),
                listOf("Pick dates", "Book travel", "Book a stay", "Plan each day", "Check weather and documents", "Pack"),
                listOf("Travel", "Stay", "Food", "Activities", "Buffer"))
            Regex("job|career|interview|role|hire").containsMatchIn(g) -> GoalTemplate(LifeArea.Work,
                listOf("Roles", "Companies", "Portfolio", "Applications", "Interview prep"),
                listOf("Update resume", "Refresh portfolio", "Shortlist 10 companies", "Apply to 5 roles", "Prepare interview stories", "Follow up"),
                emptyList())
            Regex("learn|course|study|master").containsMatchIn(g) -> GoalTemplate(LifeArea.Learning,
                listOf("Curriculum", "Resources", "Practice", "Progress"),
                listOf("Pick a course", "Set a weekly schedule", "Finish the basics", "Build a small project", "Take a self-test"),
                listOf("Course fees", "Books"))
            Regex("buy|purchase|laptop|phone|car|house").containsMatchIn(g) -> GoalTemplate(LifeArea.Finance,
                listOf("Needs", "Options", "Reviews", "Cost of ownership", "Decision"),
                listOf("Write down must-haves", "Shortlist 3 options", "Read reviews", "Simulate ownership cost", "Decide"),
                listOf("Price", "Accessories", "Warranty", "Running costs"))
            else -> GoalTemplate(area, listOf("Research", "Plan", "Actions", "Progress"), listOf("Define what done looks like", "Research options", "Make a plan", "Take the first step", "Review progress"), emptyList())
        }
    }
}

// ------------------------------------------------------------------ 20. Cross-device continuity: compact text format

object Handoff {
    const val HEADER = "NEXUS-HANDOFF/1"

    /** A plain-text bundle that survives chat apps and email: header, then key<TAB>value lines. */
    fun encode(fields: List<Pair<String, String>>): String =
        (listOf(HEADER) + fields.map { (k, v) -> k + "\t" + v.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", " ") }).joinToString("\n")

    fun decode(text: String): List<Pair<String, String>>? {
        val lines = text.trim().lines()
        val start = lines.indexOfFirst { it.trim() == HEADER }
        if (start < 0) return null
        return lines.drop(start + 1).mapNotNull { l ->
            val i = l.indexOf('\t'); if (i <= 0) null
            else l.substring(0, i) to l.substring(i + 1).replace("\\n", "\n").replace("\\\\", "\\")
        }
    }
}
