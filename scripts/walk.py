"""Walks through the installed app on an emulator the way a person does, checks what each screen says, and keeps pictures of them.
walk.py <pictures folder> start|look|settings|own|store: each part starts from a freshly installed app, so they run on phones of their own."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET

OUT, PART = sys.argv[1:3]
APP = "com.hairlosscompare.tracker"


def adb(*args, binary=False):
    out = subprocess.run(["adb", *args], capture_output=True, timeout=60).stdout
    return out if binary else out.decode(errors="replace")


def nodes():
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        try:
            root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        except ET.ParseError:
            time.sleep(1)
            continue
        found = []
        for n in root.iter("node"):
            box = [int(v) for v in re.findall(r"-?\d+", n.get("bounds", ""))]
            for words in {n.get("text"), n.get("content-desc")} - {"", None}:
                found.append((words, box))
        return found
    fail("the screen could not be read")


def fail(why):
    shot(f"missing-{PART}")
    print(why)
    print(adb("logcat", "-d", "-t", "60", "AndroidRuntime:E", "CameraX:W", "*:S"))
    sys.exit(1)


def matches(words, said):
    return bool(words.search(said)) if isinstance(words, re.Pattern) else said == words


def find(words, seconds=20, last=False):
    until = time.time() + seconds
    while True:
        seen = nodes()
        hits = [b for w, b in seen if matches(words, w) and b[3] > b[1]]
        if hits:
            return hits[-1 if last else 0]
        if time.time() > until:
            fail(f"not on the screen: {words}\n" + "\n".join(w for w, _ in seen))
        time.sleep(0.6)


def press(box, across=0.5):
    adb("shell", "input", "tap", str(int(box[0] + (box[2] - box[0]) * across)), str((box[1] + box[3]) // 2))
    time.sleep(1.1)


def tap(words, across=0.5, **how):
    press(find(words, **how), across)
    print("tapped", words if isinstance(words, str) else words.pattern)


def shot(name):
    time.sleep(1)
    open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", binary=True))
    print("picture", name)


W, H = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])


def swipe(x1, y1, x2, y2, ms=500):
    adb("shell", "input", "swipe", *(str(int(v)) for v in (W * x1, H * y1, W * x2, H * y2, ms)))
    time.sleep(1.1)


def scroll():
    swipe(0.5, 0.74, 0.5, 0.34)


def scroll_to(words):
    """Until it stands clear of the tab bar at the bottom."""
    for _ in range(12):
        if any(matches(words, w) and b[3] > b[1] and b[3] < H * 0.88 for w, b in nodes()):
            return
        scroll()
    find(words, 1)


def back():
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.1)


def put_keyboard_away():
    """Back closes an open keyboard, and leaves the screen when there is none."""
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        back()


def start(first, *extras):
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", *extras)
    find(first, 60)


def opened(words):
    """Taps something that opens a page, says which page the phone was asked for, and comes back."""
    adb("logcat", "-c")
    tap(words)
    time.sleep(3)
    asked = re.findall(r"START u0 .*?dat=(\S+)", adb("logcat", "-d", "ActivityTaskManager:I", "ActivityManager:I", "*:S"))
    print("opened", asked)
    adb("shell", "am", "force-stop", "com.android.chrome")
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
    time.sleep(1)
    if not any("hairlosscompare.com" in a for a in asked):
        fail("it opened nothing")


def example(*extras):
    start("See an example first", *extras)
    tap("See an example first")
    find("Done today?", 60)


def crashes():
    log = adb("logcat", "-d", "-b", "crash")
    if APP in log:
        print(log[-4000:])
        sys.exit("the app crashed")


def store():
    """The store's pictures: the example without its note, and a drawn head in the camera."""
    adb("shell", "pm", "clear", APP)
    example("--ez", "store", "true")
    shot("store-today")
    tap("Photos")
    find("Crown")
    shot("store-photos")
    tap("Let someone pick, without the dates")
    tap("Show the photos")
    find("Which one has more hair?")
    shot("store-pick")
    tap("Close")
    scroll_to("Take photo")
    tap("Take photo")
    find("Move until it matches your first photo")
    shot("store-camera")
    tap("Close")
    tap("Shedding", last=True)
    find("Hairs in 60 seconds")
    shot("store-shedding")
    tap("Prices", last=True)
    find("You pay a month")
    shot("store-prices")


def first_look():
    """The first screen and the four tabs, filled with the example."""
    start("See an example first")
    shot("welcome")
    example()
    find("This is an example")
    shot("today")
    scroll_to("Why it says this")
    tap(re.compile("^Show all")) if any(w.startswith("Show all") for w, _ in nodes()) else None
    shot("today-more")
    tap("Photos")
    find("Two photos: Start and Month 7", 20)
    shot("photos")
    tap("Shedding", last=True)
    find("Hairs in 60 seconds")
    shot("shedding")
    tap("Prices", last=True)
    find("You pay a month")
    shot("prices")


def look():
    """Two photos compared, picked blind and shared, and the prices with a state and an own price."""
    example()
    tap("Photos")
    find("Two photos: Start and Month 7", 20)
    swipe(0.5, 0.4, 0.82, 0.4)
    shot("photos-slid")
    tap("Let someone pick, without the dates")
    shot("hand-over")
    tap("Show the photos")
    tap("Photo A has more hair")
    find("Thank you")
    tap("Next person")
    tap("Show the photos") if any(w == "Show the photos" for w, _ in nodes()) else None
    tap("I see no difference")
    tap("Done")
    find(re.compile("^5 picks so far"))
    scroll_to("Share side by side")
    tap("Share side by side")
    find(re.compile("side-by-side|Shar", re.I))
    shot("share")
    back()
    scroll_to("All crown photos")
    scroll()
    shot("photos-all")
    tap("Prices", last=True)
    find("You pay a month")
    tap("What you pay a month, in dollars")
    adb("shell", "input", "text", "60")
    put_keyboard_away()
    find(re.compile("^A year at what you pay now: \\$720"))
    tap("Your state: Every state")
    tap("California")
    find("Your state: California")
    shot("prices-own")
    opened(re.compile("^(Amazon|Ro)$"))
    scroll_to("If you stop")
    scroll_to("Laser caps")
    shot("prices-more")
    scroll_to(re.compile("^Prices checked by HairLossCompare"))
    scroll()
    shot("prices-end")


def settings():
    """Reminders, the plan, the one-page summary, the sources, the dark theme, and everything deleted."""
    example()
    tap("Settings")
    tap("Every day")
    if any(w == "Allow" for w, _ in nodes()):
        tap("Allow")
    find("At")
    shot("settings")
    if "*walarm*:daily" not in adb("shell", "dumpsys", "alarm"):
        fail("no reminder was set")
    # Ring it now, as the phone's own clock would.
    adb("root")
    time.sleep(3)
    adb("shell", "am", "broadcast", "-a", "daily", "-n", f"{APP}/.ReminderReceiver")
    time.sleep(2)
    if "Time for your daily routine" not in adb("shell", "dumpsys", "notification", "--noredact"):
        fail("the reminder did not appear")
    print("the reminder appeared")
    tap(re.compile("^Treatment and start"))
    find("Month you started")
    shot("plan")
    back()
    scroll_to(re.compile("^Make a one-page summary"))
    tap(re.compile("^Make a one-page summary"))
    find(re.compile("Hair treatment summary|Shar|PDF", re.I), 30)
    shot("summary-share")
    open(f"{OUT}/summary.pdf", "wb").write(adb("exec-out", "cat", f"/data/data/{APP}/cache/shared/Hair treatment summary.pdf", binary=True))
    back()
    scroll_to("Sources")
    tap("Sources")
    shot("sources")
    back()
    adb("shell", "cmd", "uimode", "night", "yes")
    time.sleep(2)
    shot("dark-settings")
    back()
    find("Done today?")
    shot("dark-today")
    tap("Photos")
    shot("dark-photos")
    adb("shell", "cmd", "uimode", "night", "no")
    time.sleep(2)
    tap("Today", last=True)
    tap("Settings")
    scroll_to("Delete everything")
    tap("Delete everything")
    tap("Delete everything", last=True)
    find("See an example first")


def own():
    """A record of one's own, with the camera and a count, still there after the app was closed."""
    start("See an example first")
    tap("Start")
    tap("A man's")
    shot("setup-treatment")
    tap("Minoxidil") if any(w == "Minoxidil" for w, _ in nodes()) else tap(re.compile("^Minoxidil"))
    tap(re.compile("^At the crown"))
    shot("setup-month")
    tap("Next")
    shot("setup-before")
    tap("I am 18 or older, start")
    tap("Take your first photo")
    scroll_to("Take photo")
    shot("photos-empty")
    tap("Take photo")
    tap(re.compile("While using the app|^Allow$|Only this time", re.I))
    find("Fill the square with the part you are treating")
    time.sleep(4)
    shot("camera")
    tap("Take the photo")
    find("Your photo", 40)
    swipe(0.5, 0.5, 0.6, 0.55)
    shot("align-first")
    tap("Save")
    find("Your next photo goes beside this one.", 40)
    scroll_to("Take photo")
    tap("Take photo")
    find("Move until it matches your first photo")
    time.sleep(3)
    shot("camera-ghost")
    tap("Take the photo")
    find("Line it up", 40)
    tap("Save")
    time.sleep(2)
    if any(w == "Hard to compare" for w, _ in nodes()):
        tap("Keep it anyway")
    find("Let someone pick, without the dates", 40)
    shot("photos-own")
    tap("Shedding", last=True)
    tap("Start the timer")
    tap("Start")
    time.sleep(3)
    shot("comb")
    tap("I already counted")
    adb("shell", "input", "text", "14")
    time.sleep(1)
    shot("comb-count")
    tap("Save")
    find("14 hairs")
    adb("shell", "am", "force-stop", APP)
    start("Done today?")
    tap("Shedding", last=True)
    find("14 hairs")


adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
demo = ["shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command"]
for words in (["enter"], ["clock", "-e", "hhmm", "0941"], ["battery", "-e", "level", "100", "-e", "plugged", "false"], ["network", "-e", "wifi", "show", "-e", "level", "4"], ["notifications", "-e", "visible", "false"]):
    adb(*demo, *words)
adb("logcat", "-c")
adb("logcat", "-b", "crash", "-c")

{"start": first_look, "look": look, "settings": settings, "own": own, "store": store}[PART]()
crashes()
print(f"the walk is done: {PART}")
