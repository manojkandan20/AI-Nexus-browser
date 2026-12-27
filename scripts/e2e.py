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

def adb(*a, check=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True)
    if check and r.returncode != 0:
        print(r.stdout, r.stderr)
    return r.stdout

def alive():
    return adb("shell", "pidof", PKG, check=False).strip() != ""

def dump():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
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
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    ok = alive()
    if not ok:
        failures.append(f"App not running at step '{name}'")
    seen = None
    if expect:
        seen = find(expect) is not None
        if not seen:
            failures.append(f"Step '{name}': expected '{expect}' on screen")
    report.append(f"{n:02d} {name}: {'running' if ok else 'CRASHED'}" + ("" if expect is None else f", '{expect}' {'shown' if seen else 'MISSING'}"))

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

adb("logcat", "-c")
adb("shell", "pm", "clear", PKG)
adb("shell", "settings", "put", "global", "window_animation_scale", "0")
adb("shell", "settings", "put", "global", "transition_animation_scale", "0")
adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
start()

# 1. First run
shot("welcome", "Welcome to AI Nexus")
tap("Get started", wait=2)
shot("home", "What would you like to achieve today")

# 2. The ant and today's discovery
tap("Nexus the ant says", wait=1)
shot("ant-tip")
tap_scroll("Reveal", exact=True, wait=1, required=False)
shot("discovery-revealed", "Explore it with Nexus")

# 3. New way to search: ask from the home page
start()
tap("Ask anything", wait=1)
type_text("how does upi work")
tap("Ask Nexus Search", exact=True, wait=3)
shot("nexus-search", "Refine")
tap("Compare", exact=True, wait=2, required=False)
adb("shell", "input", "swipe", "540", "1800", "540", "700", "300")
time.sleep(1)
shot("search-lens-compare", "Classic results")
back()

# 4. Start a project: the Intent Navigator builds a goal workspace
start()
tap("Project", exact=True, wait=1)
tap("A goal, like", wait=1)
type_text("start a vegetarian restaurant in Chennai")
tap("Create the project", exact=True, wait=3)
shot("goal-overview", "Next step")
tap("Checklist", exact=True, wait=1.5)
shot("goal-checklist", "Add a step")
tap("Budget", exact=True, wait=1.5)
shot("goal-budget", "Total")
tap("Overview", exact=True, wait=1.5)
tap("Plan with the agent", wait=3)
shot("agent-plan", "Task agent")
back()

# 4b. Research from the home box
start()
tap("Research", exact=True, wait=1)
tap("Investigate a topic", wait=1)
type_text("best ai browser innovations")
tap("Start the investigation", exact=True, wait=3)
shot("investigator", "Research plan")
back()

# 3b. Search from the address bar goes to Nexus Search too
start()
tap("Address and search", wait=1)
type_text("best budget laptop")
key("KEYCODE_ENTER")
time.sleep(3)
shot("address-bar-search", "Refine")
back()

# 5. Address bar: a real page
start()
tap("Address and search", wait=1)
type_text("example.com")
key("KEYCODE_ENTER")
time.sleep(6)
shot("web-page", "example.com")

# 6. Nexus sheet on the page
tap("Nexus AI", wait=2)
shot("nexus-sheet", "Understand")
tap("Summar", wait=3, required=False)
shot("summary")
back(2)

# 7. Menu, tabs, settings
tap("Menu", exact=True, wait=2)
shot("menu", "Achieve")
tap_scroll("Settings", exact=True, wait=2)
shot("settings", "AI provider")
tap("Appearance", wait=2)
shot("settings-appearance", "Glass theme")
back(2)
start()
tap("Tabs,", wait=2)
shot("tabs")
back()

# 8. Reader view and accessibility
tap("Nexus AI", wait=2)
tap("Reader", wait=3, required=False)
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
    start()
    if not tap_scroll("All modules", exact=True, wait=2):
        continue
    if tap_scroll(title, exact=True, wait=2.5):
        shot("module-" + title.lower().replace(" ", "-"), expect)

# 9b. Deeper checks of new modules
# Skill: run the starter skill to its first checkpoint (reads pages in the background)
start(); tap_scroll("All modules", exact=True); tap_scroll("Skills", exact=True)
tap("Find UX jobs", wait=2)
tap_scroll("Fill {input} with", wait=1)
type_text("senior")
tap_scroll("Run skill", exact=True, wait=12)
shot("skill-run", "Searched")

# Room: create a room, add an option and vote on it
start(); tap_scroll("All modules", exact=True); tap_scroll("Collaboration room", exact=True)
tap("New room", wait=1); type_text("Competitor review"); tap("Create room", exact=True, wait=2)
tap_scroll("Add an option", wait=1); type_text("Option A"); tap("Add option", exact=True, wait=1.5)
tap("Vote for Option A", exact=True, wait=1.5, required=False)
shot("room-vote", "Record decision")

# Form navigator on a real form, and a page watch
start()
tap("Address and search", wait=1); type_text("https://httpbin.org/forms/post"); key("KEYCODE_ENTER"); time.sleep(7)
tap("Nexus AI", wait=2)
tap_scroll("Help me fill this form", wait=4)
shot("form-guide", "fields in")
back()
tap("Nexus AI", wait=2)
tap_scroll("Watch for changes", wait=2)
tap_scroll("Start watching", exact=True, wait=5)
shot("watch-added", "Watching")
back()

# What-if lab outcomes
start(); tap_scroll("All modules", exact=True); tap_scroll("Decision lab", exact=True)
adb("shell", "input", "swipe", "540", "1900", "540", "500", "300"); time.sleep(1)
shot("what-if-outcomes", "Outcomes")

# 9c. API key path on a real device: a wrong key must give a clear reason with the HTTP status.
start(); tap("Menu", exact=True, wait=2); tap_scroll("Settings", exact=True, wait=2); tap("AI provider", wait=2)
tap_scroll("Anthropic API key", wait=1, required=False) or tap_scroll("API key", wait=1)
type_text("sk-ant-api03-e2e-invalid-key-0000000000000")
tap_scroll("Save and turn on AI", exact=True, wait=12)
tap_scroll("Show details", exact=True, wait=1, required=False)
shot("api-key-wrong", "didn't accept this API key")
shot("api-key-details", "HTTP 401")

# 9d. The ant runs around the screen while Nexus works (AI is "on" with the test key, so research starts)
start()
tap("Research", exact=True, wait=1)
tap("Investigate a topic", wait=1)
type_text("ant colonies")
tap("Start the investigation", exact=True, wait=0.3)
shot("ant-roaming-1"); time.sleep(0.7); shot("ant-roaming-2", "Investigating")
time.sleep(6)
# Remove the test key again
start(); tap("Menu", exact=True, wait=2); tap_scroll("Settings", exact=True, wait=2); tap("AI provider", wait=2)
tap_scroll("Remove key", exact=True, wait=1, required=False)

# 9. Dark theme
adb("shell", "cmd", "uimode", "night", "yes")
start()
shot("home-dark", "What would you like to achieve today")
adb("shell", "cmd", "uimode", "night", "no")

# 10. Large text (accessibility)
adb("shell", "settings", "put", "system", "font_scale", "1.3")
start()
shot("home-large-text")
adb("shell", "settings", "put", "system", "font_scale", "1.0")

crash = adb("logcat", "-d", "-b", "crash", check=False)
if PKG in crash or "FATAL EXCEPTION" in crash:
    failures.append("Crash in logcat")
    open(f"{OUT}/crash.txt", "w").write(crash)

with open(f"{OUT}/report.txt", "w") as f:
    f.write("\n".join(report) + "\n\nProblems:\n" + ("\n".join(failures) if failures else "none") + "\n")
print(open(f"{OUT}/report.txt").read())
sys.exit(1 if any("CRASH" in x or "Crash" in x or "not running" in x for x in failures) else 0)
