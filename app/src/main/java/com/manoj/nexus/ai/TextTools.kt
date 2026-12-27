package com.manoj.nexus.ai

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * On-device text tools. They run with no network and no key, so every AI feature has a
 * working baseline. They are simple statistics, not a language model, and the UI says so.
 */
object TextTools {
    internal val STOP = (
        "a about above after again against all also am an and any are aren't as at be because been before being below between both but by " +
            "can can't cannot could couldn't did didn't do does doesn't doing don't down during each few for from further get gets got had hadn't has hasn't " +
            "have haven't having he he'd he'll he's her here here's hers herself him himself his how how's i i'd i'll i'm i've if in into is isn't it it's its " +
            "itself just let's like may me might more most much must mustn't my myself new no nor not now of off on once one only or other ought our ours ourselves " +
            "out over own per same say says said see shan't she she'd she'll she's should shouldn't so some such than that that's the their theirs them themselves " +
            "then there there's these they they'd they'll they're they've this those through to too two under until up upon us use used using very via was wasn't " +
            "we we'd we'll we're we've were weren't what what's when when's where where's which while who who's whom why why's will with won't would wouldn't " +
            "you you'd you'll you're you've your yours yourself yourselves www com http https html amp nbsp read more click here also however first make made way " +
            "many well even back time year years day days people thing things get getting know want go going"
        ).split(" ").toHashSet()

    fun words(text: String): List<String> =
        Regex("[\\p{L}][\\p{L}\\p{N}'-]+").findAll(text.lowercase()).map { it.value.trim('\'', '-') }.toList()

    fun contentWords(text: String) = words(text).filter { it.length > 2 && it !in STOP && !it.all(Char::isDigit) }

    /** Top keywords, with the title counted three times. */
    fun keywords(text: String, title: String = "", limit: Int = 8): List<String> {
        val counts = HashMap<String, Double>()
        contentWords(text).forEach { counts[it] = (counts[it] ?: 0.0) + 1.0 }
        contentWords(title).forEach { counts[it] = (counts[it] ?: 0.0) + 3.0 }
        return counts.entries
            .sortedByDescending { it.value * (1 + ln(it.key.length.toDouble())) }
            .take(limit).map { it.key }
    }

    fun sentences(text: String): List<String> =
        text.replace(Regex("\\s+"), " ")
            .split(Regex("(?<=[.!?])\\s+(?=[\\p{Lu}\"“(])"))
            .map { it.trim() }
            .filter { it.length in 25..400 }

    /** Extractive summary: picks the sentences that carry the page's main words, kept in page order. */
    fun summarize(text: String, title: String = "", count: Int = 5): List<String> {
        val sents = sentences(text)
        if (sents.size <= count) return sents
        val kw = keywords(text, title, 20).withIndex().associate { (i, w) -> w to (20 - i).toDouble() }
        val scored = sents.mapIndexed { i, s ->
            val ws = contentWords(s)
            val score = ws.sumOf { kw[it] ?: 0.0 } / max(6, ws.size) +
                (if (i < 3) 1.5 else 0.0) + (if (Regex("\\d").containsMatchIn(s)) 0.4 else 0.0)
            i to score
        }
        return scored.sortedByDescending { it.second }.take(count).map { it.first }.sorted().map { sents[it] }
    }

    /** Flesch reading ease, 0 (very hard) to 100 (very easy). */
    fun readingEase(text: String): Int {
        val ws = words(text)
        val ss = max(1, sentences(text).size)
        if (ws.isEmpty()) return 0
        val syl = ws.sumOf { syllables(it) }
        val score = 206.835 - 1.015 * (ws.size.toDouble() / ss) - 84.6 * (syl.toDouble() / ws.size)
        return score.toInt().coerceIn(0, 100)
    }

    fun readingLevelWord(ease: Int) = when {
        ease >= 70 -> "easy to read"
        ease >= 50 -> "fairly hard"
        ease >= 30 -> "hard"
        else -> "very hard"
    }

    fun readingMinutes(text: String) = max(1, words(text).size / 220)

    private fun syllables(w: String): Int {
        val groups = Regex("[aeiouy]+").findAll(w).count()
        return max(1, if (w.endsWith("e") && groups > 1) groups - 1 else groups)
    }

    private val SIMPLER = mapOf(
        "approximately" to "about", "assistance" to "help", "commence" to "start", "consequently" to "so",
        "demonstrate" to "show", "endeavour" to "try", "endeavor" to "try", "facilitate" to "help",
        "furthermore" to "also", "however" to "but", "implement" to "do", "indicate" to "show",
        "individuals" to "people", "initiate" to "start", "magnitude" to "size", "methodology" to "method",
        "numerous" to "many", "objective" to "goal", "obtain" to "get", "participate" to "take part",
        "prior to" to "before", "purchase" to "buy", "regarding" to "about", "require" to "need",
        "subsequently" to "later", "sufficient" to "enough", "terminate" to "end", "utilize" to "use",
        "utilise" to "use", "nevertheless" to "still", "therefore" to "so", "additional" to "more",
        "approximately," to "about,", "comprehensive" to "full", "component" to "part", "modification" to "change",
    )

    /** Basic plain-language rewrite: swaps formal words and splits very long sentences. */
    fun simplify(text: String): List<String> = sentences(text).take(40).flatMap { s ->
        var out = s
        SIMPLER.forEach { (hard, easy) -> out = out.replace(Regex("\\b$hard\\b", RegexOption.IGNORE_CASE), easy) }
        if (words(out).size > 28) out.split(Regex(";\\s+|,\\s+(?=which|and|but|so|while)")).map { it.trim().replaceFirstChar(Char::uppercase) }
        else listOf(out)
    }.filter { it.isNotBlank() }

    /** Pulls step-like lines (numbered, or starting with an action word) into an ordered guide. */
    fun steps(text: String, headings: List<String>): List<String> {
        val lines = text.split('\n').map { it.trim() }.filter { it.length in 12..300 }
        val numbered = lines.filter { Regex("^(step\\s*)?\\d{1,2}[.):]\\s+", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        if (numbered.size >= 3) return numbered.take(25)
        val stepSentences = sentences(text).filter { Regex("^step\\s*\\d{1,2}[.):]", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        if (stepSentences.size >= 3) return stepSentences.take(25)
        val stepHeadings = headings.filter { Regex("^(step|\\d)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        if (stepHeadings.size >= 3) return stepHeadings.take(25)
        val verbs = setOf("add", "open", "click", "tap", "select", "choose", "install", "run", "set", "create", "go", "enter",
            "type", "press", "remove", "mix", "place", "cut", "heat", "check", "make", "use", "turn", "start", "download", "save", "connect")
        return sentences(text).filter { words(it).firstOrNull() in verbs }.take(15)
    }

    data class Card(val front: String, val back: String)

    /** Fill-in-the-blank flashcards from the page's key sentences. */
    fun flashcards(text: String, title: String = "", count: Int = 8): List<Card> {
        val kw = keywords(text, title, 30)
        val used = HashSet<String>()
        return summarize(text, title, count * 2).mapNotNull { s ->
            // Prefer a word not already asked about, so the cards test different ideas.
            val fits = kw.filter { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(s) }
            val target = fits.firstOrNull { it !in used } ?: fits.firstOrNull() ?: return@mapNotNull null
            used += target
            Card(s.replace(Regex("\\b${Regex.escape(target)}\\b", RegexOption.IGNORE_CASE), "_____"), target)
        }.take(count)
    }

    data class Question(val prompt: String, val options: List<String>, val answer: Int)

    fun quiz(text: String, title: String = "", count: Int = 5): List<Question> {
        val kw = keywords(text, title, 30)
        return flashcards(text, title, count).mapIndexed { i, card ->
            val distractors = kw.filter { it != card.back }.shuffled(kotlin.random.Random(i)).take(3)
            val options = (distractors + card.back).shuffled(kotlin.random.Random(i * 7 + 1))
            Question(card.front, options, options.indexOf(card.back))
        }
    }

    /** Word-level diff of two versions of a page, for Time Travel compare. */
    data class Change(val added: List<String>, val removed: List<String>)

    fun diffSentences(old: String, new: String): Change {
        val a = sentences(old).toSet()
        val b = sentences(new).toSet()
        return Change(added = (b - a).take(30), removed = (a - b).take(30))
    }

    fun similarity(a: String, b: String): Double {
        val x = contentWords(a).toSet()
        val y = contentWords(b).toSet()
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return x.intersect(y).size.toDouble() / min(x.size, y.size)
    }
}
