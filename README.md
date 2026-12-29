# AI Nexus Browser

**Don't just browse. Achieve.**

An AI-native Android browser built with Kotlin, Jetpack Compose and Material 3, on a custom token-based design system
(see [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)) a contrast-checked palette where indigo is you and amber is Nexus, and a documented information architecture ([docs/INFORMATION_ARCHITECTURE.md](docs/INFORMATION_ARCHITECTURE.md)). It is a real browser (Android WebView) with an AI layer on top.

AI features use Claude through the official Anthropic Java SDK, with your own API key. **Without a key every feature still works**,
using simpler on-device tools, and the app says which one you're getting. Nothing is faked.

## What's new in 0.7: Ask AI, no key

- **Ask AI on Home.** Tap it, type, press Enter. The answer opens as a page. No key, no set-up.
- **Search stays simple.** Enter in the normal bar still opens a site or searches the web.
- **Summarise with AI** on any page: tap the ant. It sends only the page's title and address, so it works on public pages.
- **Pick your AI** in Settings → Browsing: Google AI Mode, Perplexity or Duck.ai. Each is that company's own website, with its own limits and privacy terms.

## What's new in 0.6: one bar

- **One bar, at the bottom.** Type and press Enter: an address opens, anything else searches the web. Nothing to set up. Tap *Plan it with Nexus* to hand it over.
- **A calmer Home.** One question, your four sites and a trail of what you left unfinished. Tasks, Library, Tabs and More are always named.
- **Colour with one meaning.** Indigo is you, amber is Nexus. The glass theme is now optional.
- **Easier to read.** Atkinson Hyperlegible Next, larger main buttons, and a layout that holds at 200% text.
- **The ant stays off the page.** It walks its own lane, only while a task runs.

## What's new in 0.5: the AI Life Workspace

*Beyond browsing. From intent to achievement.* All 20 concepts from the 2027–2030 plan, organised into six groups that are the same on the home page, in the menu and in **All modules**:

| Group | Modules |
|---|---|
| Achieve | Goal manager (Intent Navigator), Skills (Skill Creator), Focus guardian |
| Research | Research investigator, Nexus Search, Visual canvas, Change intelligence |
| Decide | Decision lab (What-if), Future simulator (ownership cost), Confidence meter |
| Know | Opportunity radar, Knowledge universe, Time machine and Browsing replay, Learning journey, Digital twin |
| Together | Collaboration room, Continue on another device |
| Comfort | Accessibility companion, Smart form navigator, Adaptive page |

Home: "What would you like to achieve today?" with Ask, Research or Project; active goals; suggestions; continue your journey; the eight main modules.

How the hard parts are handled:
- **Works without AI.** Every module has an on-device version: confidence scoring, what-if maths, journeys and replays, claim labels (fact, opinion, advertising, unverified), form guidance, change explanations and the canvas colour palette. AI (your Anthropic key) adds research, reports and picture understanding.
- **Human approval.** Skills stop at checkpoints and never sign in, buy, send or submit. The form navigator never reads or saves passwords or ID numbers, and never submits.
- **Not yet possible without a server:** live shared browsing and voice in rooms, and live sync between signed-in devices. Rooms and tasks are shared as a message the other person imports instead.
- **Tests.** `app/src/test` has unit tests for all module logic (run on every push), and `scripts/e2e.py` opens every module on an emulator.

## What's new in 0.4

- **Nexus Search, a new way to search.** Ask a question and get the answer first, with the sites it came from. Change the lens (Answer, Explain, Compare, Shop, Learn, Nearby, Fact-check, Latest) to reframe it, or ask a follow-up. Classic results stay one tap away. Without an AI key, the same page shows refinements and matches from your own history and memory.
- **Ask or Plan on the home page.** One box: Ask opens Nexus Search, Plan hands a goal to the agent.
- **Interaction design.** Swipe the toolbar left or right to change tabs (TalkBack: Next tab / Previous tab actions). Long-press Nexus to ask by voice. Short vibrations on key actions (Settings → Accessibility).
- **Surprises.** The background colours follow the time of day, and a daily discovery card reveals something new to explore.
- **End-to-end check.** Every push runs the app on an Android emulator and saves screenshots of the main screens (`scripts/e2e.py`).

## Get the APK

Every push to `main` runs the **Build debug APK** workflow (`.github/workflows/build-apk.yml`). When it finishes:

- **On your phone:** open this repo's **Releases**, pick **AI Nexus Browser (debug build)** and download `ai-nexus-browser-debug.apk`.
- **Or:** Actions tab → latest run → artifact `ai-nexus-browser-debug-apk`.

The debug build installs next to any other build (package `com.manoj.nexus.debug`). From version 0.3 every build is signed with the same debug key (`app/debug.keystore`), so new builds install over old ones. Android will ask you to allow installs from your browser or files app.

To build locally: open the folder in Android Studio, or run `./gradlew assembleDebug` with JDK 17 and the Android SDK (compileSdk 35).

## Turning on full AI

Settings → AI provider:

1. Paste an Anthropic API key (create one at console.anthropic.com). It is encrypted with a key kept in the Android Keystore.
2. The default model is `claude-opus-5-6`, which needs 30-day data retention on your Anthropic account. If requests fail, set the model to `claude-opus-5-5`.
3. Tap **Save and turn on AI**. It saves the key, allows sending page text, and runs a test.

If an AI feature shows an error, the message says what to do, and **Show details** gives the exact reason
(for example a rejected key, no credit on the account, or a model your account can't use). If the newest model isn't available
on your account, Nexus retries once with `claude-opus-5-5`.

Requests use the beta Messages API with server-side refusal fallbacks, and the agent's research uses Claude's web search tool.

## Feature map

Status: **Works** = usable now. **AI** = needs a key for the full version; an on-device version runs without one. **Not built** = not in this build.

### Top 10

| # | Feature | Status | Where |
|---|---|---|---|
| 1 | Intent engine | Works + AI | Type a goal in the address bar or on the home page. Plans with steps, budget and notes; opens steps as tabs; saves a workspace |
| 2 | Digital twin | Works | Menu → You → My memory. Opt-in learning of repeat interests, your own preferences, all deletable; used as AI context only when on |
| 3 | Time travel | Works + AI | Menu → Library → History and time travel. Natural-language history search ("last week", "3 months ago"), timeline by session, restore tabs, replay journey, compare page versions |
| 4 | Autonomous task agent | AI | Menu → Do more → Task agent → Research for me. Specialist agents (research, shopping, learning, productivity, creative). Never buys or books. Without a key it opens the plan's searches |
| 5 | Webpage transformer | Works + AI | Nexus button → Understand. Summary, visual cards, step-by-step, simple language, outline, clean reading, translate |
| 6 | Knowledge graph | Works + AI | Menu → Library → Knowledge map. Topic map from your browsing, gaps to explore, AI topic summary, list view for screen readers |
| 7 | Predictive navigation | Works | "Next steps" chips under pages (jobs, shopping, travel, recipes, learning, code, finance, health, news) plus your own habits |
| 8 | Smart tab management | Works | Tabs screen. Group by topic, Tidy up (duplicates and idle tabs), save as workspace, session summaries, restore last session |
| 9 | Trust intelligence | Works + AI | Nexus button → Can I trust this? Credibility signals and score, bias and sensational-language hints, AI fact-check, contradictions across tabs |
| 10 | Future simulator | Works + AI | Menu → Do more → Future simulator. Compare options over time, break-even month, chart, AI risks and assumptions |

### More from the list

| Feature | Status |
|---|---|
| Ant mascot (AI agent avatar) | Works. Greets you on the home page (tap it for tips) and walks off when you start a task. Forages in its own lane above the toolbar while research runs, then says how many sites it found; tap to see them. Still with reduced motion; announced to TalkBack |
| Shopping negotiator | Works + AI: price recorded on product pages, price history and timing advice, AI review sentiment, alternatives and coupon tips. Live comparison across stores: via agent research only |
| Visual search lens | AI: long-press an image to describe it (also an accessibility aid) or find similar images; ask about selected text |
| Personal memory assistant | Works + AI: "What was that restaurant I found last week?" |
| Mood-adaptive browser | Works: Focus, Relax, Creative, Learning, Professional presets |
| Meeting and research workspace | Works + AI: notes, research summary, meeting prep, action items, report, presentation outline, decision canvas |
| Accessibility companion | Works: dyslexia-friendly pages, high contrast, less clutter, text size, read aloud, voice search, simple language, image descriptions (AI) |
| Learning companion | Works + AI: flashcards and quiz on-device, AI explanations, personal quiz, learning path, knowledge gaps, levels, saved progress |
| Ambient intelligence | Works: home-page briefing (restore session, resume workspaces, price drops) and next steps. No background monitoring or notifications |
| Adaptive homepage, five modes | Works: Explore, Work, Personal, Learn, Creative change the tools and accent |
| Smart clipboard, session replay, research detective, multi-agent team, idea studio | Works |
| Spatial browser, AR, 3D | Not built |
| Collaborative browsing | Not built (needs a server for shared sessions) |
| Meeting audio summaries, family profiles, knowledge subscriptions, web composer, background monitoring | Not built |

## Architecture

```
MainActivity
 └─ AppState (navigation, AI provider, ant mascot, text-to-speech)
     ├─ BrowserController (tabs, WebView, history recording, page reading, downloads)
     ├─ NexusStore (history, bookmarks, workspaces, memory, page versions, prices, clipboard: JSON files on the phone)
     ├─ SettingsStore (preferences, Keystore-encrypted API key)
     └─ AI layer
         ├─ AiProvider → ClaudeProvider (Anthropic Java SDK) or OfflineProvider
         ├─ TextTools (keywords, summary, readability, simplify, steps, flashcards, quiz, diff)
         └─ Intelligence (intent, trust, predictions, tabs, knowledge graph, prices, simulator)
```

To add another AI provider, implement `AiProvider` in `ai/AiProvider.kt` and return it from `AppState.ai`.

## Privacy

- History, memory and everything else stay in the app's private storage. Settings → Delete all my data clears it.
- Learning from browsing is off until you turn it on.
- Page text goes to Anthropic only when you use an AI feature and have allowed it.
- Third-party cookies are blocked by default; Safe Browsing is on; file access from pages is off.

## What to test first

1. Open a few sites; check the address bar, back and forward, tabs, find in page and the Tabs screen (grouping, duplicates).
2. Type "Plan a three-day family trip under ₹20,000" in the address bar.
3. On an article, tap the centre **Nexus** button: Summary, Visual cards, and Can I trust this?
4. Turn on TalkBack and large font size and move through the home page, the toolbar and Settings.
5. Add an API key, then try Research for me and watch the ant.
