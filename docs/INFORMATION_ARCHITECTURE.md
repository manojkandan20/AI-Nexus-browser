# Information architecture

AI Nexus is organised around three questions: **where am I** (the page), **what can Nexus do for me** (AI), and **what have I kept** (library).
Each place in the app answers one of them, and every tool lives in exactly one place.

## Primary navigation

```
┌──────────────────────────────────────────────┐
│ 🔒 site.com                          ⟳        │  Address bar: search, site or goal
├──────────────────────────────────────────────┤
│                                              │
│                 Web page / Home              │
│                                              │
├──────────────────────────────────────────────┤
│ Next steps  [Reviews] [Compare] [Price…]  ⌄  │  Only on pages, hidden in Focus mood
│ 🐜 Searching the web…                         │  Only while the agent works
├──────────────────────────────────────────────┤
│  ←      ⌂      [ ✦ Nexus ]      ▢ 3      ☰   │  Back · Home · Nexus · Tabs · Menu
└──────────────────────────────────────────────┘
```

The centre **Nexus** button is the one emphasised control: it is wider, filled with the AI colour and labelled in words.

## Sitemap

```
Home (new tab)
├─ Greeting + mode switch (opens Mode and mood)
├─ Nexus the ant: greets you, tap for tips, walks off when you start a task
├─ Ask or Plan box (Ask → Nexus Search, Plan → Agent)
├─ Today's discovery
├─ "What do you want to achieve?"  → Task agent
├─ Continue        (unfinished workspaces, last session, price drops)
├─ Shortcuts       (most visited and bookmarked sites)
└─ For <mode>      (4 tools that fit the current mode)

Nexus sheet (centre button)
├─ On a page
│  ├─ Understand: Summary · Visual cards · Step-by-step · Simple language · Translate · Read aloud
│  ├─ Check: Can I trust this? · Compare with my tabs
│  ├─ Ask and learn: Ask about this page · Quiz and flashcards
│  ├─ Keep: Save (bookmark, workspace, memory)
│  └─ Reading comfort: Dyslexia-friendly · High contrast · Less clutter
└─ On Home
   └─ Start a task · Latest research · Ask my memory · Search my history

Tabs (toolbar)
├─ Group by topic · Tidy up (closes duplicates, archives idle tabs)
├─ ⋮ Save all as a workspace · Close all tabs
├─ Tabs, grouped
├─ Archived
└─ Last session

Menu (toolbar)
├─ New tab
├─ This page        Forward · Bookmark · Find in page · Share link · Reader view · Desktop site
├─ Do more          Task agent · Future simulator · Price watch · Learning companion
├─ Library          History and time travel · Bookmarks · Workspaces · Knowledge map · Clipboard
├─ You              My memory · Mode and mood
└─ Settings
   ├─ AI provider
   ├─ Appearance
   ├─ Accessibility
   ├─ Browsing
   ├─ Privacy and data
   └─ About
```

## Rules

1. **One home per tool.** A tool appears in one group. Shortcuts to it (home cards, next-step chips) are entry points, not new homes.
2. **Groups are named for what the person wants**, not for the technology: "Understand", "Check", "Library", not "AI tools".
3. **Every row says what it does** in one plain line under its name.
4. **Context first.** "This page" only appears when a page is open, and the Nexus sheet changes with what's on screen.
5. **Progressive disclosure.** The browsing screen shows five controls. Everything else is one tap away in a named group, and settings are split into six pages instead of one long list.
6. **Same pattern everywhere.** Sheets and menus use the same group heading and row components (`SheetGroup`, `SheetRow`), so the structure reads the same to sighted and TalkBack users. Group names are headings, so TalkBack users can jump between them.

## Nexus Search

Search
├─ Query bar (voice)
├─ Lenses: Answer · Explain · Compare · Shop · Learn · Nearby · Fact-check · Latest
├─ Answer cards with numbered sources, follow-up box
├─ Save as workspace · Plan it with the agent
├─ Refine · You've seen this before · From your memory (on the phone)
└─ Classic results (search engine, Wikipedia, YouTube, Maps)
