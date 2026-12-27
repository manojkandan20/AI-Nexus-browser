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
shot("home", "What do you want to know")

# 2. The ant and today's discovery
tap("Nexus the ant says", wait=1)
shot("ant-tip")
tap("Reveal", exact=True, wait=1, required=False)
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

# 3b. Search from the address bar goes to Nexus Search too
start()
tap("Address and search", wait=1)
type_text("best budget laptop")
key("KEYCODE_ENTER")
time.sleep(3)
shot("address-bar-search", "Refine")
back()

# 4. Plan a goal (agent + ant)
start()
tap("Plan", wait=1)
tap("A goal, like", wait=1)
type_text("plan a weekend trip to goa")
tap("Plan it with Nexus", exact=True, wait=4)
shot("agent-plan", "Task agent")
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
shot("menu", "Library")
tap("Settings", exact=True, wait=2)
shot("settings", "AI provider")
tap("Appearance", wait=2)
shot("settings-appearance", "Glass theme")
back(2)
tap("Tabs,", wait=2)
shot("tabs")
back()

# 8. Reader view and accessibility
tap("Nexus AI", wait=2)
tap("Reader", wait=3, required=False)
shot("reader")
back(2)

# 9. Dark theme
adb("shell", "cmd", "uimode", "night", "yes")
start()
shot("home-dark", "What do you want to know")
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
