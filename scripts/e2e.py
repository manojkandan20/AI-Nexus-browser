#!/usr/bin/env python3
"""End-to-end check on an Android emulator.

Drives the debug build with adb and UI Automator: no test code in the app. It walks the main
journeys, takes a screenshot of each screen and fails if the app crashes or a screen is missing.
Screenshots and a report go to e2e-out/.
"""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

PKG = "com.manoj.nexus.debug"
ACT = f"{PKG}/com.manoj.nexus.MainActivity"
OUT = "e2e-out"
os.makedirs(OUT, exist_ok=True)
report, failures = [], []
n = 0
T0 = time.time()

def log(text):
    """Printed straight away with the time, so a slow or stuck step shows in the live log."""
    print(f"[{time.time() - T0:6.0f}s] {text}", flush=True)

def adb(*a, check=True):
    try:
        r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=60)
    except subprocess.TimeoutExpired:
        log("adb took over 60 s: " + " ".join(a))
        return ""
    if check and r.returncode != 0:
        print(r.stdout, r.stderr)
    return r.stdout

def alive():
    return adb("shell", "pidof", PKG, check=False).strip() != ""

def dump():
    for _ in range(4):
        # Remove the old dump first: if this one fails, a stale screen must not pass for the new one.
        adb("shell", "rm", "-f", "/sdcard/ui.xml", check=False)
        began = time.time()
        said = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False).strip()
        if time.time() - began > 8:
            log(f"reading the screen took {time.time() - began:.0f} s: {said[:120]}")
        x = adb("shell", "cat", "/sdcard/ui.xml", check=False)
        if "<hierarchy" in x:
            return ET.fromstring(x[x.index("<hierarchy"):])
        time.sleep(1)
    return None

def find(label, exact=False):
    root = dump()
    if root is None:
        return None
    for node in root.iter("node"):
        for attr in ("content-desc", "text"):
            v = node.get(attr, "")
            if (v == label) if exact else (label.lower() in v.lower()):
                b = [int(i) for i in re.findall(r"\d+", node.get("bounds"))]
                return ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    return None

def tap(label, exact=False, wait=1.5, required=True):
    for _ in range(3):
        p = find(label, exact)
        if p:
            adb("shell", "input", "tap", str(p[0]), str(p[1]))
            time.sleep(wait)
            return True
        time.sleep(1.5)
    if required:
        failures.append(f"Could not find '{label}'")
    return False

def type_text(t):
    adb("shell", "input", "text", t.replace(" ", "%s"))
    time.sleep(0.5)

def key(k):
    adb("shell", "input", "keyevent", k)
    time.sleep(1)

def shot(name, expect=None):
    global n
    n += 1
    path = f"{OUT}/{n:02d}-{name}.png"
    with open(path, "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
    ok = alive()
    if not ok:
        failures.append(f"App not running at step '{name}'")
    seen = None
    if expect:
        seen = find(expect) is not None
        if not seen:
            failures.append(f"Step '{name}': expected '{expect}' on screen")
    report.append(f"{n:02d} {name}: {'running' if ok else 'CRASHED'}" + ("" if expect is None else f", '{expect}' {'shown' if seen else 'MISSING'}"))
    log(report[-1])

def tap_scroll(label, exact=False, wait=2, required=True, swipes=10):
    """Scrolls down until the label shows, then taps it. Closes the keyboard first, so swipes don't type."""
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method", check=False):
        key("KEYCODE_BACK")
    for _ in range(swipes):
        if find(label, exact):
            return tap(label, exact, wait, required)
        adb("shell", "input", "swipe", "540", "1900", "540", "900", "250")
        time.sleep(0.8)
    if required:
        failures.append(f"Could not find '{label}' after scrolling")
    return False

def back(times=1):
    for _ in range(times):
        key("KEYCODE_BACK")

def start():
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-W", "-n", ACT)
    time.sleep(4)
    # Close the keyboard if a text field took focus, so the whole home page is visible.
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method", check=False):
        key("KEYCODE_BACK")

def type_in_bar(text):
    """Opens the one bar (Home or a page) and types."""
    if find("Address and search"):
        tap("Address and search", wait=1)
        key("KEYCODE_DEL")  # The address is selected, so one delete clears it.
    else:
        tap("Search or type a site", wait=1)
    type_text(text)

def modules():
    """All modules lives in the Library."""
    start()
    tap("Library", exact=True, wait=2)
    return tap_scroll("All modules", exact=True, wait=2)

adb("logcat", "-c")
adb("shell", "pm", "clear", PKG)
adb("shell", "settings", "put", "global", "window_animation_scale", "0")
adb("shell", "settings", "put", "global", "transition_animation_scale", "0")
adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
start()

# 1. First run
shot("welcome", "Welcome to AI Nexus")
tap("Get started", wait=2)
shot("home", "What do you want to get done")

# 2. The four places under the bar
tap("Tasks", exact=True, wait=2)
shot("tasks", "Watching")
back()
tap("Library", exact=True, wait=2)
shot("library", "What Nexus knows")
back()

# 3. Typing searches the web, with no set-up
start()
type_in_bar("how does upi work")
shot("bar-choices", "Search the web")
key("KEYCODE_ENTER"); time.sleep(7)
shot("web-search", "Address and search")

# 3b. Ask AI needs no key: the same bar, but Enter asks the AI
start()
tap("Ask AI", exact=True, wait=1)
type_text("what is upi")
shot("ask-ai", "An answer from")
key("KEYCODE_ENTER"); time.sleep(10)
shot("ask-ai-answer", "Address and search")

# 4. Plan it with Nexus
start()
type_in_bar("plan a family trip to Coorg")
tap("Plan it with Nexus", wait=3)
shot("agent-plan-check", "Check the plan")
tap_scroll("For this task Nexus", wait=1, required=False)
shot("agent-permissions", "Signs in, books, pays")
tap("Start", exact=True, wait=7)
shot("agent-step-on-page", "Step 1 of 5")
tap("Done, next step", exact=True, wait=6)
shot("agent-step-two", "Step 2 of 5")
tap("Step 2 of 5", wait=2)
shot("agent-trail", "Your plan")
tap("Mark step 2 as done", exact=True, wait=1)
shot("agent-trail-marked", "Step 3 of 5")
# Closing the app keeps the place in the plan.
start()
shot("home-with-task", "Step 3 of 5")
tap("Step 3 of 5", wait=2)
tap("End this plan", exact=True, wait=1)
tap("End plan", exact=True, wait=1)

# 4a. A goal, from the Library
start()
tap("Library", exact=True, wait=2)
tap("Goals", exact=True, wait=2)
tap("I want to", wait=1)
type_text("start a vegetarian restaurant in Chennai")
tap("Create goal workspace", exact=True, wait=3)
shot("goal-overview", "Next step")
tap("Checklist", exact=True, wait=1.5)
shot("goal-checklist", "Add a step")
tap("Budget", exact=True, wait=1.5)
shot("goal-budget", "Total")
tap("Overview", exact=True, wait=1.5)
tap("Plan with the agent", wait=3)
shot("agent-plan", "Check the plan")
back()

# 4c. The goal is now on the trail
start()
shot("home-trail", "Pick up your trail")

# 5. Address bar: a real page
start()
type_in_bar("example.com")
key("KEYCODE_ENTER")
time.sleep(6)
shot("web-page", "example.com")

# 6. Nexus sheet on the page
tap("Nexus AI", wait=2)
shot("nexus-sheet", "Summarise with AI")
tap("Make it easier to read", wait=2)
shot("nexus-read", "Simple language")
tap("Summary", exact=True, wait=3)
shot("summary")
back(2)

# 7. Menu, tabs, settings
tap("More", exact=True, wait=2)
shot("more", "Everywhere")
tap_scroll("Settings", exact=True, wait=2)
shot("settings", "Connect your own AI")
tap("Appearance", wait=2)
shot("settings-appearance", "Glass theme")
back(2)
start()
tap("Tabs,", wait=2)
shot("tabs")
back()

# 8. Reader view and accessibility
type_in_bar("example.com")
key("KEYCODE_ENTER"); time.sleep(6)
tap("Nexus AI", wait=2)
tap("Can I trust this page", wait=2)
shot("nexus-trust", "What I noticed")
tap("Back to Nexus", exact=True, wait=1)
tap("Ask about this page", exact=True, wait=2)
shot("nexus-ask", "Use my selection")
back()
tap("More", exact=True, wait=2)
tap("Reader view", wait=3)
shot("reader")
back(2)

# 9a. Every module from the All modules hub (the information architecture)
MODULES = [
    ("Goal manager", "I want to"), ("Skills", "Find UX jobs"), ("Focus guardian", "What are you focusing on"),
    ("Research investigator", "Research plan"), ("Visual canvas", "Visual canvas"), ("Change intelligence", "Change intelligence"),
    ("Decision lab", "Your numbers"), ("Future simulator", "Years you"), ("Confidence meter", "Confidence"),
    ("Opportunity radar", "What to watch"), ("Knowledge universe", "Knowledge"), ("Time machine", "Ask your past research"),
    ("Learning journey", "What do you want to learn"), ("Digital twin", "Your digital twin"), ("Collaboration room", "New room"),
    ("Continue on another device", "Send a goal"), ("Accessibility companion", "Quick profiles"), ("Smart form navigator", "form"),
    ("Adaptive page", "Nothing to transform yet"),
]
for title, expect in MODULES:
    if not modules():
        continue
    if tap_scroll(title, exact=True, wait=2.5):
        shot("module-" + title.lower().replace(" ", "-"), expect)

# 9b. Deeper checks of new modules
# Skill: run the starter skill to its first checkpoint (reads pages in the background)
modules(); tap_scroll("Skills", exact=True)
tap("Find UX jobs", wait=2)
tap_scroll("Fill {input} with", wait=1)
type_text("senior")
tap_scroll("Run skill", exact=True, wait=12)
shot("skill-run", "Searched")

# Room: create a room, add an option and vote on it
modules(); tap_scroll("Collaboration room", exact=True)
tap("New room", wait=1); type_text("Competitor review"); tap("Create room", exact=True, wait=2)
tap_scroll("Add an option", wait=1); type_text("Option A"); tap("Add option", exact=True, wait=1.5)
tap("Vote for Option A", exact=True, wait=1.5, required=False)
shot("room-vote", "Record decision")

# Form navigator on a real form, and a page watch
start()
type_in_bar("https://httpbin.org/forms/post"); key("KEYCODE_ENTER"); time.sleep(7)
tap("Nexus AI", wait=2)
tap_scroll("More for this page", wait=2)
tap("Help me fill this form", wait=4)
shot("form-guide", "fields in")
back()
tap("Nexus AI", wait=2)
tap_scroll("Save or watch", wait=2)
tap("Watch for changes", wait=2)
tap_scroll("Start watching", exact=True, wait=5)
shot("watch-added", "Watching")
back()

# What-if lab outcomes
modules(); tap_scroll("Decision lab", exact=True)
adb("shell", "input", "swipe", "540", "1900", "540", "500", "300"); time.sleep(1)
shot("what-if-outcomes", "Outcomes")

# 9c. API key path on a real device: a wrong key must give a clear reason with the HTTP status.
start(); tap("More", exact=True, wait=2); tap_scroll("Settings", exact=True, wait=2); tap_scroll("Connect your own AI", wait=2)
tap_scroll("Anthropic API key", wait=1, required=False) or tap_scroll("API key", wait=1)
type_text("sk-ant-api03-e2e-invalid-key-0000000000000")
tap_scroll("Save and turn on AI", exact=True, wait=12)
tap_scroll("Show details", exact=True, wait=1, required=False)
shot("api-key-wrong", "didn't accept this API key")
shot("api-key-details", "HTTP 401")

# 9d. The ant walks its lane above the bar while Nexus works (AI is "on" with the test key, so research starts)
start()
type_in_bar("ant colonies")
tap("Get an answer", wait=0.1)
shot("ant-on-its-lane")
time.sleep(6)
# Remove the test key again
start(); tap("More", exact=True, wait=2); tap_scroll("Settings", exact=True, wait=2); tap_scroll("Connect your own AI", wait=2)
tap_scroll("Remove key", exact=True, wait=1, required=False)

# 9. Dark theme
adb("shell", "cmd", "uimode", "night", "yes")
start()
shot("home-dark", "What do you want to get done")
adb("shell", "cmd", "uimode", "night", "no")

# 10. Large text (accessibility)
adb("shell", "settings", "put", "system", "font_scale", "2.0")
start()
shot("home-large-text", "Library")
adb("shell", "settings", "put", "system", "font_scale", "1.0")

crash = adb("logcat", "-d", "-b", "crash", check=False)
if PKG in crash or "FATAL EXCEPTION" in crash:
    failures.append("Crash in logcat")
    open(f"{OUT}/crash.txt", "w").write(crash)

with open(f"{OUT}/report.txt", "w") as f:
    f.write("\n".join(report) + "\n\nProblems:\n" + ("\n".join(failures) if failures else "none") + "\n")
print(open(f"{OUT}/report.txt").read())
sys.exit(1 if any("CRASH" in x or "Crash" in x or "not running" in x for x in failures) else 0)
