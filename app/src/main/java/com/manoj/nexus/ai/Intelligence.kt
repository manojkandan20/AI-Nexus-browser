package com.manoj.nexus.ai

import android.net.Uri
import com.manoj.nexus.data.HistoryEntry
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What the page extractor script returns for the current page. */
data class PageInfo(
    val url: String,
    val title: String,
    val text: String,
    val headings: List<String> = emptyList(),
    val author: String = "",
    val published: String = "",
    val description: String = "",
    val outboundLinks: Int = 0,
    val citationLinks: Int = 0,
    val imagesWithoutAlt: Int = 0,
    val images: List<String> = emptyList(),
    val metaPrice: String = "",
    val metaCurrency: String = "",
    val lang: String = "",
) {
    val host: String get() = hostOf(url)
    val secure: Boolean get() = url.startsWith("https://")

    companion object {
        fun parse(url: String, json: String): PageInfo? = runCatching {
            // evaluateJavascript returns a JSON-encoded string, so it may be double-encoded.
            val raw = if (json.startsWith("\"")) org.json.JSONTokener(json).nextValue() as String else json
            val o = JSONObject(raw)
            val h = o.optJSONArray("headings")
            val im = o.optJSONArray("images")
            PageInfo(
                url = url,
                title = o.optString("title"),
                text = o.optString("text"),
                headings = if (h == null) emptyList() else List(h.length()) { h.getString(it) },
                author = o.optString("author"),
                published = o.optString("published"),
                description = o.optString("description"),
                outboundLinks = o.optInt("outbound"),
                citationLinks = o.optInt("citations"),
                imagesWithoutAlt = o.optInt("noAlt"),
                images = if (im == null) emptyList() else List(im.length()) { im.getString(it) },
                metaPrice = o.optString("price"),
                metaCurrency = o.optString("currency"),
                lang = o.optString("lang"),
            )
        }.getOrNull()
    }
}

/** Host without "www.", using java.net so it also works in plain JVM unit tests. */
fun hostOf(url: String): String = runCatching {
    val u = url.trim().let { if ("://" in it) it else "https://$it" }
    java.net.URI(u.replace(" ", "%20")).host?.removePrefix("www.")?.lowercase() ?: ""
}.getOrDefault("")

// ------------------------------------------------------------------ Trust Intelligence (7)

data class TrustSignal(val label: String, val detail: String, val positive: Boolean)
data class TrustReport(val score: Int, val signals: List<TrustSignal>, val readingEase: Int)

object TrustAnalyzer {
    private val SENSATIONAL = listOf(
        "shocking", "you won't believe", "unbelievable", "miracle", "destroyed", "slams", "epic", "insane",
        "jaw-dropping", "secret they", "doctors hate", "goes viral", "mind-blowing", "outrage", "exposed", "bombshell",
    )
    private val ABSOLUTE = listOf("always", "never", "guaranteed", "100%", "everyone knows", "no one", "proven fact", "undeniable")
    private val LOADED = listOf(
        "disgraceful", "radical", "evil", "idiotic", "pathetic", "corrupt", "traitor", "regime", "propaganda", "woke", "fascist",
        "brainwashed", "sheep", "elites", "hoax",
    )
    private val ATTRIBUTION = listOf("according to", "study", "researchers", "published in", "data from", "survey", "report by", "peer-reviewed", "sources say", "said in a statement")
    private val AI_PHRASES = listOf(
        "delve into", "in today's fast-paced world", "it's important to note", "in conclusion,", "as an ai", "tapestry",
        "navigating the complexities", "unlock the power", "in the ever-evolving", "a testament to",
    )

    fun analyze(page: PageInfo): TrustReport {
        val text = page.text.lowercase()
        val words = max(1, TextTools.words(page.text).size)
        val signals = mutableListOf<TrustSignal>()
        var score = 55

        if (page.secure) { signals += TrustSignal("Secure connection", "The page uses HTTPS.", true); score += 5 }
        else { signals += TrustSignal("Not a secure connection", "The page does not use HTTPS, so it could be changed in transit.", false); score -= 15 }

        if (page.author.isNotBlank()) { signals += TrustSignal("Named author", "Written by ${page.author.take(60)}.", true); score += 8 }
        else signals += TrustSignal("No author found", "The page does not name who wrote it.", false).also { score -= 5 }

        if (page.published.isNotBlank()) { signals += TrustSignal("Dated", "Published ${page.published.take(30)}.", true); score += 5 }
        else { signals += TrustSignal("No date found", "You can't tell how current this is.", false); score -= 4 }

        val attributions = ATTRIBUTION.sumOf { text.windowedCount(it) }
        if (attributions >= 2 || page.citationLinks >= 3) {
            signals += TrustSignal("Cites sources", "$attributions attributions and ${page.citationLinks} links to other sources.", true); score += 10
        } else signals += TrustSignal("Few sources cited", "Claims are rarely backed by a named source or link.", false).also { score -= 8 }

        val sensational = SENSATIONAL.filter { text.contains(it) || page.title.lowercase().contains(it) }
        if (sensational.isNotEmpty()) {
            signals += TrustSignal("Sensational wording", "Uses phrases like \"${sensational.take(3).joinToString("\", \"")}\".", false)
            score -= 6 * min(3, sensational.size)
        }
        val exclaim = page.text.count { it == '!' } * 1000 / words
        if (exclaim > 5) { signals += TrustSignal("Lots of exclamation marks", "More emotional than most reporting.", false); score -= 5 }
        val caps = Regex("\\b[A-Z]{4,}\\b").findAll(page.text).count() * 1000 / words
        if (caps > 8) { signals += TrustSignal("Shouting in capitals", "Many words are in ALL CAPS.", false); score -= 4 }

        val absolute = ABSOLUTE.sumOf { text.windowedCount(it) } * 1000 / words
        if (absolute > 4) { signals += TrustSignal("Absolute claims", "Words like \"always\", \"never\" and \"guaranteed\" appear often.", false); score -= 4 }

        val loaded = LOADED.filter { text.contains(it) }
        if (loaded.size >= 2) {
            signals += TrustSignal("Possibly biased language", "Loaded words such as \"${loaded.take(3).joinToString("\", \"")}\".", false)
            score -= 8
        }

        val ai = AI_PHRASES.filter { text.contains(it) }
        if (ai.size >= 2) {
            signals += TrustSignal(
                "Possible AI-written text (weak signal)",
                "Contains stock phrases common in generated text. This is often wrong, so treat it as a hint only.",
                false,
            )
            score -= 3
        }

        val ease = TextTools.readingEase(page.text)
        return TrustReport(score.coerceIn(5, 95), signals, ease)
    }

    private fun String.windowedCount(needle: String): Int {
        var i = indexOf(needle); var n = 0
        while (i >= 0) { n++; i = indexOf(needle, i + needle.length) }
        return n
    }

    data class Conflict(val topic: String, val a: Pair<String, String>, val b: Pair<String, String>)

    /** Research Detective (offline): sentences on the same topic across pages that state different numbers. */
    fun conflicts(pages: List<PageInfo>): List<Conflict> {
        val out = mutableListOf<Conflict>()
        val numberSentences = pages.map { p ->
            p to TextTools.sentences(p.text).filter { Regex("\\d").containsMatchIn(it) }.take(120)
        }
        for (i in numberSentences.indices) for (j in i + 1 until numberSentences.size) {
            val (pa, sa) = numberSentences[i]; val (pb, sb) = numberSentences[j]
            if (pa.host == pb.host) continue
            for (x in sa) for (y in sb) {
                if (TextTools.similarity(x, y) < 0.6) continue
                val nx = Regex("\\d[\\d,.]*").findAll(x).map { it.value }.toSet()
                val ny = Regex("\\d[\\d,.]*").findAll(y).map { it.value }.toSet()
                if (nx.isNotEmpty() && ny.isNotEmpty() && nx != ny) {
                    val topic = TextTools.keywords(x + " " + y, limit = 2).joinToString(" ")
                    out += Conflict(topic, pa.host to x, pb.host to y)
                    if (out.size >= 8) return out
                }
            }
        }
        return out
    }
}

// ------------------------------------------------------------------ Predictive navigation (9)

data class Suggestion(val label: String, val query: String? = null, val url: String? = null)

object Predictor {
    enum class Topic { Job, Shopping, Travel, Recipe, Learning, Code, Finance, Health, News, General }

    fun topicOf(title: String, url: String, text: String): Topic {
        val t = (title + " " + url + " " + text.take(3000)).lowercase()
        fun has(vararg w: String) = w.count { t.contains(it) }
        val scores = mapOf(
            Topic.Job to has("job", "hiring", "careers", "apply now", "vacancy", "linkedin.com/jobs", "naukri", "recruiter", "salary", "experience required"),
            Topic.Shopping to has("add to cart", "buy now", "price", "₹", "offer", "in stock", "amazon.", "flipkart", "reviews", "specifications", "emi"),
            Topic.Travel to has("hotel", "flight", "itinerary", "booking", "resort", "trip", "train", "visa", "tourist", "things to do"),
            Topic.Recipe to has("recipe", "ingredients", "tablespoon", "preheat", "minutes", "serves", "cook"),
            Topic.Learning to has("tutorial", "course", "lesson", "learn", "guide", "chapter", "introduction to", "how to"),
            Topic.Code to has("github.com", "stackoverflow", "function", "api", "kotlin", "javascript", "error:", "npm", "gradle"),
            Topic.Finance to has("stock", "mutual fund", "interest rate", "loan", "investment", "nifty", "sensex", "returns"),
            Topic.Health to has("symptoms", "treatment", "doctor", "diagnosis", "medicine", "health"),
            Topic.News to has("breaking", "reported", "news", "updated", "minister", "election"),
        )
        val best = scores.maxByOrNull { it.value }
        return if (best == null || best.value < 2) Topic.General else best.key
    }

    fun suggest(title: String, url: String, text: String, keywords: List<String>, history: List<HistoryEntry>): List<Suggestion> {
        val subject = keywords.take(3).joinToString(" ").ifBlank { title.take(60) }
        val org = hostOf(url).substringBefore('.').replaceFirstChar(Char::uppercase)
        val list = when (topicOf(title, url, text)) {
            Topic.Job -> listOf(
                Suggestion("Research $org", "$org company culture reviews"),
                Suggestion("Salary insights", "$subject salary India"),
                Suggestion("Interview preparation", "$org interview questions"),
                Suggestion("Skills to highlight", "$subject required skills"),
                Suggestion("Tailor your resume", "resume tips for $subject"),
                Suggestion("Portfolio case studies", "$subject portfolio case study examples"),
            )
            Topic.Shopping -> listOf(
                Suggestion("Read reviews", "$subject review"),
                Suggestion("Compare alternatives", "$subject vs alternatives"),
                Suggestion("Price history", "$subject price history"),
                Suggestion("Find coupons", "$subject coupon code"),
                Suggestion("Common problems", "$subject problems complaints"),
            )
            Topic.Travel -> listOf(
                Suggestion("Hotels nearby", "$subject hotels"),
                Suggestion("Weather", "$subject weather"),
                Suggestion("How to get there", "$subject train flight bus"),
                Suggestion("Things to do", "things to do $subject"),
                Suggestion("Budget tips", "$subject budget trip"),
            )
            Topic.Recipe -> listOf(
                Suggestion("Ingredient swaps", "$subject substitutes"),
                Suggestion("Video version", "$subject recipe video"),
                Suggestion("Nutrition", "$subject nutrition"),
            )
            Topic.Learning -> listOf(
                Suggestion("Beginner explanation", "$subject explained simply"),
                Suggestion("Practice exercises", "$subject exercises"),
                Suggestion("Go deeper", "$subject advanced"),
                Suggestion("Common mistakes", "$subject common mistakes"),
            )
            Topic.Code -> listOf(
                Suggestion("Official docs", "$subject documentation"),
                Suggestion("Examples", "$subject example code"),
                Suggestion("Known issues", "$subject issue fix"),
            )
            Topic.Finance -> listOf(
                Suggestion("Risks", "$subject risks"),
                Suggestion("Compare options", "$subject comparison"),
                Suggestion("Tax rules", "$subject tax India"),
            )
            Topic.Health -> listOf(
                Suggestion("Trusted sources", "$subject site:who.int OR site:nhs.uk OR site:mayoclinic.org"),
                Suggestion("When to see a doctor", "$subject when to see a doctor"),
            )
            Topic.News -> listOf(
                Suggestion("Other coverage", "$subject news"),
                Suggestion("Background", "$subject explained"),
                Suggestion("Fact checks", "$subject fact check"),
            )
            Topic.General -> listOf(
                Suggestion("Learn more", "$subject"),
                Suggestion("Explained simply", "$subject explained"),
            )
        }
        return (list + fromHabits(hostOf(url), history)).distinctBy { it.label }.take(7)
    }

    /** Sites the person usually visits right after this one, from their own history (stays on device). */
    private fun fromHabits(host: String, history: List<HistoryEntry>): List<Suggestion> {
        if (host.isBlank()) return emptyList()
        val next = HashMap<String, Pair<Int, String>>()
        val chron = history.take(1500).reversed()
        for (i in 0 until chron.size - 1) {
            if (hostOf(chron[i].url) == host) {
                val h = hostOf(chron[i + 1].url)
                if (h.isNotBlank() && h != host) next[h] = ((next[h]?.first ?: 0) + 1) to chron[i + 1].url
            }
        }
        return next.entries.filter { it.value.first >= 3 }.sortedByDescending { it.value.first }.take(2)
            .map { Suggestion("You often go to ${it.key} next", url = "https://${it.key}") }
    }
}

// ------------------------------------------------------------------ Intent engine (1)

data class IntentPlan(
    val goal: String,
    val summary: String,
    val steps: List<Suggestion>,
    val budget: String? = null,
    val notes: List<String> = emptyList(),
    val fromAi: Boolean = false,
)

object IntentEngine {
    private val GOAL_WORDS = listOf(
        "plan", "find", "compare", "best", "under", "cheapest", "how to", "help me", "research", "learn", "book", "buy", "choose",
        "recommend", "organize", "prepare", "trip", "budget", "should i", "what happens if",
    )

    /** True for "plan a three-day family trip under ₹20,000", false for "weather" or "github.com". */
    fun looksLikeGoal(input: String): Boolean {
        val t = input.trim().lowercase()
        if (t.contains(' ').not() || t.startsWith("http")) return false
        val words = t.split(Regex("\\s+")).size
        return words >= 4 && GOAL_WORDS.any { t.contains(it) }
    }

    fun budgetOf(t: String): String? {
        val m = Regex("(?:₹|rs\\.?|inr|\\$|usd|€|£)\\s?([\\d,]+(?:\\.\\d+)?)\\s?(k|lakh|lakhs)?|([\\d,]+)\\s?(k|lakh|rupees|rs)", RegexOption.IGNORE_CASE).find(t)
            ?: return null
        return m.value.trim()
    }

    /** The destination in "plan a family trip to Coorg under ₹20,000", or null when none is named. */
    fun placeOf(goal: String): String? {
        if (listOf("trip", "travel", "vacation", "holiday", "itinerary").none { goal.contains(it, true) }) return null
        return Regex("\\b(?:trip|travel|vacation|holiday|itinerary)\\b.*?\\b(?:to|in)\\s+(\\p{L}[\\p{L} .'-]*?)(?=\\s+(?:under|below|within|for|with|from|on|by|in|and)\\b|\\s*[,?!.₹\\d]|\\s*$)", RegexOption.IGNORE_CASE)
            .find(goal)?.groupValues?.get(1)?.trim()?.takeIf { p -> p.length > 2 && p.lowercase().split(" ").none { it in NOT_PLACES } }
    }

    private val NOT_PLACES = setOf("a", "an", "the", "my", "me", "us", "our", "two", "three", "four", "five", "days", "family", "friends", "kids", "couple", "couples", "summer", "winter", "january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december", "next", "this")

    fun offlinePlan(goal: String): IntentPlan {
        val t = goal.lowercase()
        val budget = budgetOf(goal)
        val core = goal
            .replace(Regex("(?i)^(plan|find|help me|show me|research|i want to|compare|prepare for)\\s+"), "")
            .replace(Regex("(?i)\\s*(under|below|within|for less than)\\s*(₹|rs\\.?|inr|\\$)?\\s?[\\d,]+(k|\\s?lakh|\\s?rupees)?"), "")
            .replace(Regex("(?i)^(a|an|the|me)\\s+"), "")
            .trim()
        val within = budget?.let { " under $it" } ?: ""
        val steps = when {
            // "trip to Coorg": the place is already chosen, so don't suggest choosing one.
            placeOf(goal) != null -> placeOf(goal)!!.let { place -> listOf(
                Suggestion("See what's there", "things to do in $place"),
                Suggestion("Compare stays", "best places to stay in $place$within"),
                Suggestion("Compare transport", "how to reach $place"),
                Suggestion("Build a day plan", "$place itinerary"),
                Suggestion("Check costs", "$place trip cost$within"),
            ) }
            listOf("trip", "travel", "vacation", "holiday", "itinerary").any { t.contains(it) } -> listOf(
                Suggestion("Shortlist destinations", "best destinations for a $core$within"),
                Suggestion("Compare stays", "best value hotels for a $core$within"),
                Suggestion("Compare transport", "cheapest way to travel for a $core"),
                Suggestion("Build a day plan", "$core itinerary ideas"),
                Suggestion("Check costs", "$core budget breakdown$within"),
            )
            listOf("buy", "best", "phone", "laptop", "smartphone", "under", "cheapest").any { t.contains(it) } -> listOf(
                Suggestion("Find top picks", "$core$within ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}"),
                Suggestion("Compare specifications", "$core specs comparison"),
                Suggestion("Read owner reviews", "$core reviews reddit"),
                Suggestion("Check price history", "$core price history"),
                Suggestion("Look for offers", "$core bank offers coupons"),
            )
            listOf("learn", "course", "understand", "study").any { t.contains(it) } -> listOf(
                Suggestion("Start with basics", "$core for beginners"),
                Suggestion("Find a course", "$core free course"),
                Suggestion("Practise", "$core exercises"),
                Suggestion("Go further", "$core advanced topics"),
            )
            listOf("job", "interview", "career", "resume").any { t.contains(it) } -> listOf(
                Suggestion("Research the company", "$core company"),
                Suggestion("Salary range", "$core salary"),
                Suggestion("Interview questions", "$core interview questions"),
                Suggestion("Polish your resume", "$core resume keywords"),
            )
            else -> listOf(
                Suggestion("Overview", core),
                Suggestion("Step-by-step guide", "$core guide"),
                Suggestion("Compare options", "$core comparison"),
                Suggestion("What people say", "$core reviews"),
            )
        }
        return IntentPlan(
            goal = goal,
            summary = "Here is a research plan. Open each step and I'll keep the results together in one workspace.",
            steps = steps,
            budget = budget,
            notes = listOf("Made on your phone. Open each step to search it."),
        )
    }

    const val SYSTEM = "You are the intent engine of a mobile web browser. The person describes a goal. " +
        "Reply with JSON only, no prose, in this shape: {\"summary\": string, \"budget\": string or null, " +
        "\"steps\": [{\"title\": string, \"query\": string}], \"notes\": [string]}. " +
        "Give 4 to 7 steps; each query is a web search the browser will open. Notes hold costs, assumptions and risks. " +
        "Never claim to have booked, bought or contacted anyone."

    fun parseAiPlan(goal: String, text: String): IntentPlan? = runCatching {
        val json = text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1)
        val o = JSONObject(json)
        val s = o.getJSONArray("steps")
        val n = o.optJSONArray("notes")
        IntentPlan(
            goal = goal,
            summary = o.optString("summary"),
            steps = List(s.length()) { s.getJSONObject(it).let { st -> Suggestion(st.optString("title"), st.optString("query")) } },
            budget = o.optString("budget").takeIf { it.isNotBlank() && it != "null" },
            notes = if (n == null) emptyList() else List(n.length()) { n.getString(it) },
            fromAi = true,
        )
    }.getOrNull()
}

// ------------------------------------------------------------------ Smart tabs (4)

object TabOrganizer {
    fun normalize(url: String): String = url.substringBefore('#').removeSuffix("/").replace("://www.", "://").lowercase()

    /** A short group name for a tab: the topic word it shares with other tabs, else its site. */
    fun groupKey(title: String, url: String, keywords: List<String>, allKeywords: Map<String, Int>): String {
        val shared = keywords.firstOrNull { (allKeywords[it] ?: 0) >= 2 }
        return shared?.replaceFirstChar(Char::uppercase) ?: hostOf(url).ifBlank { "New tabs" }
    }

    fun sessionSummary(titles: List<String>, keywords: List<String>): String {
        if (titles.isEmpty()) return "No pages yet."
        val topics = keywords.take(4).joinToString(", ")
        return "${titles.size} pages" + if (topics.isNotBlank()) " about $topics." else "."
    }
}

// ------------------------------------------------------------------ Knowledge graph (8)

data class GraphNode(val id: String, val weight: Int, var x: Float = 0f, var y: Float = 0f, val pages: List<HistoryEntry> = emptyList())
data class GraphEdge(val a: String, val b: String, val weight: Int)
data class KnowledgeGraph(val nodes: List<GraphNode>, val edges: List<GraphEdge>)

object GraphBuilder {
    fun build(history: List<HistoryEntry>, maxNodes: Int = 24): KnowledgeGraph {
        val recent = history.take(400).filter { it.keywords.isNotEmpty() }
        val count = HashMap<String, Int>()
        recent.forEach { h -> h.keywords.take(5).forEach { count[it] = (count[it] ?: 0) + 1 } }
        val top = count.entries.filter { it.value >= 2 }.sortedByDescending { it.value }.take(maxNodes).map { it.key }.toSet()
        val pair = HashMap<Pair<String, String>, Int>()
        recent.forEach { h ->
            val ks = h.keywords.take(5).filter { it in top }.sorted()
            for (i in ks.indices) for (j in i + 1 until ks.size) {
                val k = ks[i] to ks[j]; pair[k] = (pair[k] ?: 0) + 1
            }
        }
        val nodes = top.map { k -> GraphNode(k, count[k] ?: 1, pages = recent.filter { k in it.keywords }.distinctBy { it.url }.take(12)) }
        val edges = pair.map { GraphEdge(it.key.first, it.key.second, it.value) }
        layout(nodes, edges)
        return KnowledgeGraph(nodes, edges)
    }

    /** Small force-directed layout in a unit square. Deterministic, so the map doesn't jump around. */
    private fun layout(nodes: List<GraphNode>, edges: List<GraphEdge>) {
        val n = nodes.size
        if (n == 0) return
        nodes.forEachIndexed { i, node ->
            val a = 2 * Math.PI * i / n
            node.x = (0.5 + 0.35 * cos(a)).toFloat(); node.y = (0.5 + 0.35 * sin(a)).toFloat()
        }
        val index = nodes.withIndex().associate { it.value.id to it.index }
        repeat(220) {
            val dx = FloatArray(n); val dy = FloatArray(n)
            for (i in 0 until n) for (j in 0 until n) if (i != j) {
                val ex = nodes[i].x - nodes[j].x; val ey = nodes[i].y - nodes[j].y
                val d2 = max(0.0004f, ex * ex + ey * ey)
                dx[i] += 0.0009f * ex / d2; dy[i] += 0.0009f * ey / d2
            }
            edges.forEach { e ->
                val i = index[e.a] ?: return@forEach; val j = index[e.b] ?: return@forEach
                val ex = nodes[j].x - nodes[i].x; val ey = nodes[j].y - nodes[i].y
                val d = sqrt(ex * ex + ey * ey)
                val f = 0.04f * min(4, e.weight) * (d - 0.18f)
                dx[i] += f * ex; dy[i] += f * ey; dx[j] -= f * ex; dy[j] -= f * ey
            }
            for (i in 0 until n) {
                nodes[i].x = (nodes[i].x + dx[i].coerceIn(-0.03f, 0.03f) + (0.5f - nodes[i].x) * 0.01f).coerceIn(0.06f, 0.94f)
                nodes[i].y = (nodes[i].y + dy[i].coerceIn(-0.03f, 0.03f) + (0.5f - nodes[i].y) * 0.01f).coerceIn(0.06f, 0.94f)
            }
        }
    }

    /** "Missing information": topics that sit next to your topics but that you never opened a page for. */
    fun gaps(graph: KnowledgeGraph): List<String> =
        graph.nodes.filter { node -> graph.edges.count { it.a == node.id || it.b == node.id } <= 1 && node.weight <= 2 }.map { it.id }.take(5)
}

// ------------------------------------------------------------------ Shopping (10)

object PriceExtractor {
    private val PRICE = Regex("(₹|Rs\\.?|INR|\\$|€|£)\\s?([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)")

    /** Returns (amount, currency) from page metadata first, else the most repeated price on the page. */
    fun extract(page: PageInfo): Pair<Double, String>? {
        page.metaPrice.replace(",", "").toDoubleOrNull()?.let { if (it > 0) return it to page.metaCurrency.ifBlank { "₹" } }
        val found = PRICE.findAll(page.text.take(20_000)).mapNotNull { m ->
            val v = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            if (v < 10) null else v to normalizeCurrency(m.groupValues[1])
        }.toList()
        if (found.isEmpty()) return null
        return found.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    private fun normalizeCurrency(c: String) = when (c.lowercase().trimEnd('.')) {
        "rs", "inr", "₹" -> "₹"
        else -> c
    }

    fun format(amount: Double, currency: String): String =
        currency + if (amount % 1.0 == 0.0) "%,.0f".format(amount) else "%,.2f".format(amount)

    /** Purchase timing advice from the person's own price records. */
    fun timing(records: List<Double>): String {
        if (records.size < 2) return "I'll start tracking this price. Visit again to see how it moves."
        val latest = records.first(); val low = records.min(); val high = records.max()
        return when {
            latest <= low -> "This is the lowest price you've seen. A good time to buy if you need it now."
            latest >= high -> "This is the highest price you've seen. Waiting may save money."
            else -> "Price is in the middle of what you've seen (low ${"%,.0f".format(low)}, high ${"%,.0f".format(high)})."
        }
    }
}

// ------------------------------------------------------------------ Future scenario simulator (18)

data class ScenarioOption(
    val name: String,
    val upfront: Double,
    val monthly: Double,
    /** Value you get back at the end, e.g. resale, as a fraction of upfront (0.4 = 40%). */
    val resaleFraction: Double = 0.0,
)

data class ScenarioResult(val name: String, val totalCost: Double, val byMonth: List<Double>)

object Simulator {
    fun run(options: List<ScenarioOption>, months: Int): List<ScenarioResult> = options.map { o ->
        val series = (0..months).map { m -> o.upfront + o.monthly * m - if (m == months) o.upfront * o.resaleFraction else 0.0 }
        ScenarioResult(o.name, series.last(), series)
    }

    /** First month where option a becomes cheaper than option b, if any. */
    fun breakEven(a: ScenarioResult, b: ScenarioResult): Int? =
        a.byMonth.indices.firstOrNull { it > 0 && a.byMonth[it] <= b.byMonth[it] && a.byMonth[it - 1] > b.byMonth[it - 1] }

    fun explain(results: List<ScenarioResult>, months: Int): String {
        if (results.size < 2) return ""
        val sorted = results.sortedBy { it.totalCost }
        val diff = abs(sorted[1].totalCost - sorted[0].totalCost)
        return "Over $months months, ${sorted[0].name} costs about ${"%,.0f".format(diff)} less than ${sorted[1].name}. " +
            "This assumes prices stay the same and ignores interest, maintenance and inflation."
    }
}
