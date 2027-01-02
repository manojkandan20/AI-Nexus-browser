package com.manoj.nexus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.manoj.nexus.designsystem.Mood
import com.manoj.nexus.designsystem.NexusMode
import com.manoj.nexus.designsystem.ThemeChoice
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class SearchEngine(val label: String, val template: String) {
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    Google("Google", "https://www.google.com/search?q=%s"),
    Bing("Bing", "https://www.bing.com/search?q=%s"),
    Brave("Brave Search", "https://search.brave.com/search?q=%s"),
}

/** Where "Ask AI" goes. Each one answers on its own web page, so nothing has to be set up in the app. */
enum class WebAi(val label: String, val template: String) {
    Google("Google AI Mode", "https://www.google.com/search?udm=50&q=%s"),
    Perplexity("Perplexity", "https://www.perplexity.ai/search?q=%s"),
    DuckDuckGo("Duck.ai", "https://duckduckgo.com/?ia=chat&q=%s"),
}

fun webAiUrl(ai: WebAi, question: String): String =
    ai.template.replace("%s", java.net.URLEncoder.encode(question.trim(), "UTF-8"))

/** A question about a page. Only the title and address go along, never the page's text. */
fun pageQuestion(question: String, title: String, url: String): String =
    question.trim() + "\n\nPage: " + (if (title.isBlank()) "" else title.trim() + " ") + url.substringBefore('#')

/**
 * All preferences, observable by Compose. Backed by SharedPreferences.
 * The AI key is encrypted with a key held in the Android Keystore, so it is never stored in plain text.
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE)

    var theme by pref("theme", ThemeChoice.System.name) { v -> ThemeChoice.valueOf(v) }
    var mode by pref("mode", NexusMode.Explore.name) { v -> NexusMode.valueOf(v) }
    var mood by pref("mood", Mood.Default.name) { v -> Mood.valueOf(v) }
    var searchEngine by pref("search", SearchEngine.DuckDuckGo.name) { v -> SearchEngine.valueOf(v) }
    var webAi by pref("web_ai", WebAi.Google.name) { v -> WebAi.valueOf(v) }

    var highContrast by boolPref("high_contrast", false)
    /** Frosted-glass panels over a soft colour backdrop. Off means solid surfaces. */
    var glassTheme by boolPref("glass", false)
    /** null means "follow the system animation setting". */
    var reduceMotionOverride by boolPref("reduce_motion", false)
    var dynamicColor by boolPref("dynamic_color", false)
    var simplifiedUi by boolPref("simplified_ui", false)
    var dyslexiaReading by boolPref("dyslexia_reading", false)
    var webTextZoom by intPref("web_zoom", 100)
    /** 13. Information density: 1 light, 2 balanced, 3 full. */
    var density by intPref("density", 2)
    var forceDarkPages by boolPref("force_dark_pages", false)
    var desktopMode by boolPref("desktop_mode", false)
    var blockThirdPartyCookies by boolPref("block_3p_cookies", true)
    var javascriptEnabled by boolPref("js", true)

    /** Digital Twin: learning from browsing is OFF until the person turns it on. */
    var learnFromBrowsing by boolPref("learn", false)
    var predictiveNavigation by boolPref("predictive", true)
    var ambientSuggestions by boolPref("ambient", true)
    var savePageVersions by boolPref("page_versions", true)
    var priceWatch by boolPref("price_watch", true)
    var onboarded by boolPref("onboarded", false)
    var mascotEnabled by boolPref("mascot", true)
    var haptics by boolPref("haptics", true)

    var aiModel by stringPref("ai_model", DEFAULT_MODEL)
    var aiEffort by stringPref("ai_effort", "medium")
    /** Allow sending page text to the AI provider. Asked once, can be turned off any time. */
    var aiConsent by boolPref("ai_consent", false)

    /** The plan the person is working through, as JSON. Empty when there is none. */
    var agentTask by stringPref("agent_task", "")

    private var encryptedKey by stringPref("ai_key_enc", "")

    /** Why the saved key couldn't be read back, if it couldn't. Shown in Settings. */
    var keyProblem by mutableStateOf("")

    var apiKey: String
        get() {
            val e = encryptedKey
            if (e.isBlank()) return ""
            // Some phones' secure hardware refuses to encrypt; then the key is kept in this app's private storage.
            if (e.startsWith("plain:")) return e.removePrefix("plain:")
            return runCatching { KeyVault.decrypt(e) }.getOrElse { keyProblem = "The saved key couldn't be read (${it.javaClass.simpleName}). Save it again."; "" }
        }
        set(value) {
            val v = com.manoj.nexus.ai.cleanApiKey(value)
            keyProblem = ""
            encryptedKey = if (v.isBlank()) "" else runCatching { KeyVault.encrypt(v) }.getOrElse {
                keyProblem = "This phone's secure storage wasn't available, so the key is kept in the app's private storage."
                "plain:$v"
            }
        }

    val aiConfigured: Boolean get() = encryptedKey.isNotBlank()

    // ---- tiny delegate helpers ----
    private fun <T> pref(key: String, default: String, parse: (String) -> T) = object {
        var state by mutableStateOf(runCatching { parse(prefs.getString(key, default) ?: default) }.getOrElse { parse(default) })
        operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): T = state
        operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, value: T) {
            state = value
            prefs.edit().putString(key, (value as Enum<*>).name).apply()
        }
    }

    private fun boolPref(key: String, default: Boolean) = object {
        var state by mutableStateOf(prefs.getBoolean(key, default))
        operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): Boolean = state
        operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, value: Boolean) {
            state = value; prefs.edit().putBoolean(key, value).apply()
        }
    }

    private fun intPref(key: String, default: Int) = object {
        var state by mutableStateOf(prefs.getInt(key, default))
        operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): Int = state
        operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, value: Int) {
            state = value; prefs.edit().putInt(key, value).apply()
        }
    }

    private fun stringPref(key: String, default: String) = object {
        var state by mutableStateOf(prefs.getString(key, default) ?: default)
        operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): String = state
        operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, value: String) {
            state = value; prefs.edit().putString(key, value).apply()
        }
    }

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-6"
    }
}

/** AES-GCM with a non-exportable key in the Android Keystore. */
internal object KeyVault {
    private const val ALIAS = "nexus_ai_key"
    private const val TRANSFORM = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance(TRANSFORM)
        c.init(Cipher.ENCRYPT_MODE, key())
        val out = c.doFinal(plain.toByteArray())
        return Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        val (iv, data) = stored.split(":", limit = 2)
        val c = Cipher.getInstance(TRANSFORM)
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return String(c.doFinal(Base64.decode(data, Base64.NO_WRAP)))
    }
}
