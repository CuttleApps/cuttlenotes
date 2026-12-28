#!/usr/bin/env python3
"""
Uses the app the way a person would, on an emulator, starting from an old version with notes in it.
It runs on the very file that will be released, because shrinking can break an app that passes every other test.
Usage: python3 ci/phone_test.py OLD.apk NEW.apk
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "io.github.shoalapps.squill"
VAULT = f"/data/data/{PKG}/files/vault"
SHOTS = Path("shots")
SHOTS.mkdir(exist_ok=True)


def adb(*args, timeout=90, check=False):
    r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout, errors="replace")
    if check and r.returncode:
        raise SystemExit(f"adb {' '.join(args)} failed: {r.stdout}{r.stderr}")
    return r.stdout + r.stderr


def shell(command, **kw):
    return adb("shell", command, **kw)


def shot(name):
    n = len(list(SHOTS.glob("*.png"))) + 1
    with open(SHOTS / f"{n:02d}_{name}.png", "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=60)


def nodes():
    """Everything on the screen, as (text, description, class, (left, top, right, bottom))."""
    for _ in range(4):
        shell("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        try:
            root = ET.fromstring(shell("cat /sdcard/ui.xml"))
        except ET.ParseError:
            time.sleep(1)
            continue
        return [(n.get("text", ""), n.get("content-desc", ""), n.get("class", ""), tuple(map(int, re.findall(r"\d+", n.get("bounds", "[0,0][0,0]"))))) for n in root.iter("node")]
    return []


def match(label, starts, screen=None):
    same = (lambda s: s.startswith(label)) if starts else (lambda s: s == label)
    return [n for n in screen or nodes() if same(n[0]) or same(n[1])]


def find(label, starts=False, wait=20):
    end = time.time() + wait
    boxes = 0
    while True:
        screen = nodes()
        # A busy emulator makes other apps, such as its home screen, ask whether to wait for them.
        # One that keeps asking is closed, and there is a limit, so this can't go on for ever.
        stuck = [t for t, _, _, _ in screen if t.endswith("isn't responding")]
        if stuck and boxes < 6 and not stuck[0].startswith(("CuttleNotes", "Squill")):
            boxes += 1
            answer = "Wait" if boxes < 3 else "Close app"
            print(f"{stuck[0]}: {answer}", flush=True)
            for left, top, right, bottom in [b for t, _, _, b in screen if t == answer][:1]:
                shell(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
            time.sleep(3)
            end = time.time() + wait
            continue
        found = match(label, starts, screen)
        if found:
            return found[0]
        if time.time() > end:
            shot("missing")
            on_screen = " | ".join(t or d for t, d, _, _ in nodes() if t or d)
            raise SystemExit(f'Expected "{label}" but the screen has: {on_screen}\n{crashes()}')
        time.sleep(1)


def tap(label, starts=False):
    left, top, right, bottom = find(label, starts)[3]
    shell(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
    time.sleep(1.2)


def type_text(words):
    shell("input text '" + words.replace(" ", "%s") + "'")
    time.sleep(1)


def hold(label, starts=False):
    left, top, right, bottom = find(label, starts)[3]
    x, y = (left + right) // 2, (top + bottom) // 2
    shell(f"input swipe {x} {y} {x} {y} 1000")
    time.sleep(1.2)


def graph_links():
    return int(re.search(r"and (\d+) links", find("Graph of", starts=True)[1]).group(1))


def links_become(right, wait):
    end = time.time() + wait
    while not right(graph_links()):
        if time.time() > end:
            return False
        time.sleep(.5)
    return True


def hide_keyboard():
    # Back leaves the screen instead when there's no keyboard to hide.
    if "mInputShown=true" in shell("dumpsys input_method"):
        shell("input keyevent BACK")
        time.sleep(1.2)


def drag(label):
    left, top, right, bottom = find(label, starts=True)[3]
    w, h = right - left, bottom - top
    shell(f"input swipe {left + w // 4} {top + h // 3} {left + 3 * w // 4} {top + h // 2} 600")
    time.sleep(1.5)


def scroll_to(label):
    for _ in range(12):
        if match(label, False):
            return
        shell("input swipe 500 1500 500 800 300")
        time.sleep(1)
    find(label, wait=1)


def launch():
    shell(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(3)


def restart():
    time.sleep(2)
    shell(f"am force-stop {PKG}")
    launch()


def read(name):
    return shell(f"cat '{VAULT}/{name}'")


def files():
    return shell(f"ls {VAULT}").split("\n")


def crashes():
    log = adb("logcat", "-d", "-b", "crash,main", "-v", "brief", timeout=120)
    lines = log.splitlines()
    out = []
    for i, line in enumerate(lines):
        if "FATAL EXCEPTION" in line and any(PKG in l for l in lines[i:i + 3]):
            out += lines[i:i + 60]
        # The phone itself can fall over as well, which looks like the app closing. This says which it was.
        elif re.search(r"Fatal signal \d+|FATAL EXCEPTION IN SYSTEM|>>> .* <<<|" + re.escape(PKG) + r".*has died|surfaceflinger.*died", line):
            out.append(line)
        elif re.search(r"(NoSuchMethodError|NoSuchFieldError|ClassNotFoundException|NoClassDefFoundError|SerializationException|UnsatisfiedLinkError)", line):
            out.append(line)
    return "\n".join(out)


def crashed():
    log = adb("logcat", "-d", "-b", "crash", "-v", "brief", timeout=120)
    return PKG in log


def done(what):
    shot(re.sub(r"\W+", "_", what.lower()))
    if crashed():
        raise SystemExit(f"The app crashed during: {what}\n{crashes()}")
    print(f"ok  {what}", flush=True)


def expect(condition, what):
    if not condition:
        shot("wrong")
        # Said in words too, as the log is quicker to reach than the pictures.
        screen = [n[0] or n[1] for n in nodes() if n[0] or n[1]]
        kept = shell(f"find /data/data/{PKG}/files -type f")
        raise SystemExit(f"Not true: {what}\nOn the screen: {screen}\nFiles: {kept}\n{crashes()}")


def main():
    old, new = sys.argv[1:]
    adb("root")
    time.sleep(3)
    adb("wait-for-device", timeout=120)
    adb("logcat", "-c")
    shell("settings put secure show_ime_with_hard_keyboard 0")
    # A slow home screen's "isn't responding" box can come up just as something is tapped, and take the tap.
    # The setting is read at the next change of configuration, such as dark mode. Turning the screen would do too,
    # but a slow emulator can be left on its side, where the app shows two panes.
    shell("settings put global hide_error_dialogs 1")
    for night in ("yes", "no"):
        shell(f"cmd uimode night {night}")
        time.sleep(3)

    # The old version, with something of every kind in it.
    adb("install", old, check=True)
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    launch()
    tap("Skip")
    tap("New note")
    tap("Note text")
    type_text("written in the old version")
    tap("Back")
    # The first save can take a moment on a busy emulator.
    end = time.time() + 20
    while "written in the old version" not in read("Untitled.md") and time.time() < end:
        time.sleep(1)
    expect("written in the old version" in read("Untitled.md"), "the old version saved the note")
    find("Untitled")
    for kind, canvas in (("New drawing", "Drawing canvas"), ("New painting", "Painting canvas")):
        tap("New checklist, drawing, painting or presentation")
        tap(kind)
        drag(canvas)
        time.sleep(2)
        tap("Back")
    tap("Reminders")
    tap("Jot down")
    tap("Reminder")
    type_text("from the old version")
    # The keyboard can still be on its way up, and take the tap meant for Save.
    hide_keyboard()
    tap("Save")
    find("from the old version")
    time.sleep(2)
    before = {f: shell(f"md5sum '{VAULT}/{f}'") for f in files() if f.endswith((".md", ".svg", ".ora"))}
    expect(len(before) >= 5, f"the old version saved its files, got {sorted(before)}")
    done("old version filled in")

    # That reminder is due on the hour, and popping up then it would cover the buttons at the top.
    shell("settings put global heads_up_notifications_enabled 0")

    # Updated in place, as a phone does it.
    adb("install", "-r", new, check=True)
    launch()
    find("Notes")
    tap("Notes")
    find("Untitled")
    after = {f: shell(f"md5sum '{VAULT}/{f}'") for f in before}
    expect(before == after, "updating leaves every file exactly as it was")
    tap("Untitled")
    find("written in the old version", starts=True)
    done("old note opens after the update")
    tap("Back")
    tap("Reminders")
    find("from the old version")
    done("old reminder is still there")
    tap("Notes")
    for label, canvas in (("Drawing", "Drawing canvas with 1"), ("Painting", "Painting canvas")):
        scroll_to(label)
        # The heading above the card is plural, so this is the card.
        tap(label)
        find(canvas, starts=True)
        done(f"old {label.lower()} opens after the update")
        tap("Back")

    # Making and changing things in the new version.
    # A checklist is boxes to tap, not the marks they're saved as.
    restart()
    tap("New checklist")
    type_text("milk")
    shell("input keyevent ENTER")
    type_text("eggs")
    expect(not [n for n in nodes() if "[ ]" in n[0]], "the boxes are shown as boxes while they're written")
    shot("see_writing_a_checklist")
    left, top, _, _ = find("Note text")[3]
    shell(f"input tap {left + 28} {top + 36}")
    time.sleep(2)
    shot("see_ticked_while_writing")
    tap("Note name")
    type_text("Shopping")
    tap("Back")
    find("1 of 2 done")
    expect(read("Shopping.md").strip() == "- [x] milk\n- [ ] eggs", f"the list is saved as Markdown, got {read('Shopping.md')!r}")
    tap("eggs")
    find("2 of 2 done")
    expect("- [x] eggs" in read("Shopping.md"), "ticking the card changes the file")
    restart()
    find("2 of 2 done")
    done("a checklist is written, ticked and reopened")

    # A note nobody names takes its first words, and one left empty goes.
    tap("New note")
    find("Note text")
    time.sleep(1)
    type_text("water the ferns")
    find("water the ferns")
    tap("Back")
    find("water the ferns")
    expect("water the ferns" in read("water the ferns.md"), "the note is named after its first words")
    count = len(files())
    tap("New note")
    find("Note text")
    tap("Back")
    find("water the ferns")
    time.sleep(1.5)
    expect(len(files()) == count, f"a note left empty goes, got {files()}")
    tap("water the ferns")
    tap("More")
    tap("Delete")
    find("Moved to the trash")
    expect("water the ferns.md" not in files(), "the note was deleted")
    tap("Undo")
    find("water the ferns")
    done("a note is named, deleted and brought back")

    tap("More")
    tap("Make something else")
    tap("Note from a template")
    tap("Make a first template")
    find("Note text")
    restart()
    tap("More")
    tap("Make something else")
    tap("Note from a template")
    tap("Meeting")
    find("Note text")
    time.sleep(2)
    made = [f for f in files() if f.startswith("Meeting 20")]
    expect(len(made) == 1 and f"Date: {made[0][8:18]}" in read(made[0]), f"a note starts from a template, got {made}")
    done("note from a template")
    restart()

    tap("More")
    tap("Make something else")
    tap("Drawing")
    drag("Drawing canvas")
    find("Drawing canvas with 1", starts=True)
    done("drawing with ink")
    tap("Back")
    tap("More")
    tap("Make something else")
    tap("Painting")
    drag("Painting canvas")
    done("painting")
    tap("Back")
    tap("More")
    tap("Make something else")
    tap("Presentation")
    tap("Present")
    done("presenting slides")
    restart()
    expect(any(f.endswith(".deck") for f in files()), "the presentation was saved")
    expect(sum(f.endswith(".svg") for f in files()) == 2, "both drawings were saved")
    expect(sum(f.endswith(".ora") for f in files()) == 2, "both paintings were saved")

    # The locked vault: its own keys, encryption and saved format.
    tap("More")
    tap("Locked notes")
    tap("Password")
    type_text("correct horse")
    tap("Password again")
    type_text("correct horse")
    hide_keyboard()
    tap("Create locked vault")
    tap("New locked note")
    tap("Name")
    type_text("Secret")
    tap("Locked note text")
    type_text("only for me")
    hide_keyboard()
    tap("Back")
    find("Secret")
    restart()
    tap("More")
    tap("Locked notes")
    tap("Password")
    type_text("correct horse")
    hide_keyboard()
    tap("Unlock")
    find("Secret")
    done("locked note opens again with its password")

    # The graph, search and the outside of the app.
    restart()
    tap("Search")
    type_text("old version")
    find("Untitled")
    done("search")
    restart()
    tap("More")
    tap("Graph of links")
    done("graph")
    links = graph_links()
    expect(links > 0, "the notes the app starts with are linked")
    left, top, right, bottom = find("Graph of", starts=True)[3]
    tap("Cut links")
    # Away from the sides, where a swipe means Back.
    # Where the notes settle isn't known here, so the cutter goes across and down until it catches a tentacle.
    cuts = [(left + 150, y, right - 150, y) for y in range(top + 200, bottom - 100, 150)] + [(x, top + 40, x, bottom - 40) for x in range(left + 150, right - 100, 150)]
    for cut in cuts:
        shell("input swipe %d %d %d %d 500" % cut)
        # The graph can take a moment to show a cut. Swiping again too soon cuts a second link, and Undo is for the last cut.
        if links_become(lambda n: n < links, 4):
            break
    left_over = graph_links()
    expect(left_over < links, "swiping across a tentacle cuts a link")
    # Undo is offered for ten seconds, so the picture comes after.
    tap("Undo")
    back = links_become(lambda n: n == links, 10)
    expect(back, f"undo puts the link back: {links} links, then {left_over}, then {graph_links()}")
    done("cutting links in the graph")

    restart()
    tap("Notes")
    kept = sorted(files())
    hold("Untitled")
    find("1 selected")
    tap("Select all")
    time.sleep(1)
    many = int(find("Stop selecting") and [n[0] for n in nodes() if n[0].endswith(" selected")][0].split()[0])
    expect(many > 5, f"everything is selected, got {many}")
    shot("selected")
    tap("Delete")
    find(f"{many} items moved to the trash")
    expect(not any(f.endswith((".md", ".svg", ".ora", ".deck")) for f in files()), "everything selected was deleted")
    tap("Undo")
    find("Untitled")
    time.sleep(1.5)
    expect(sorted(files()) == kept, "undo brings everything back")
    done("selecting, deleting and undoing")

    inside = shell(f"ls {VAULT}/Templates")
    expect("Meeting.md" in inside, "the template is in its folder")
    # The list stays where it is when things come back, which leaves the folders just above.
    shell("input swipe 500 900 500 1700 300")
    time.sleep(1)
    tap("Folder options")
    tap("Delete, with its notes")
    find("Templates moved to the trash")
    expect("Templates" not in files(), "the folder was deleted")
    tap("Undo")
    find("Folder options")
    expect(shell(f"ls {VAULT}/Templates") == inside, "undo brings the folder back with its notes")
    done("deleting a folder and undoing")

    tap("Reminders")
    tap("Jot down")
    tap("Reminder")
    type_text("kettle in 2 minutes")
    # Neither the suggestion nor the keyboard is dealt with first: the time in the words counts, and Save is in reach.
    find("Will ring", starts=True)
    tap("Save")
    find("kettle")
    shell("input keyevent HOME")
    end = time.time() + 180
    while "kettle" not in shell("dumpsys notification --noredact"):
        expect(time.time() < end, "the reminder rings within three minutes")
        time.sleep(5)
    shell("cmd statusbar expand-notifications")
    time.sleep(2)
    done("reminder rings")
    shell("cmd statusbar collapse")

    launch()
    tap("Settings")
    find("Support Cuttle Apps")
    done("settings")
    for i in range(8):
        if match("Privacy", False):
            break
        shell("input swipe 500 1700 500 500 400")
        time.sleep(1)
        shot(f"settings_{i + 2}")
    expect(match("Privacy", False), "the end of the settings is in reach")
    tap("Back")
    tap("Settings")
    scroll_to("Add widget to home screen")
    tap("Add widget to home screen")
    time.sleep(2)
    shot("widget_offer")
    tap("Add to home screen", starts=True) if match("Add to home screen", True) else tap("Add", starts=False)
    time.sleep(6)
    shell("input keyevent HOME")
    time.sleep(3)
    hosted = shell("dumpsys appwidget")
    expect(re.search(rf"id=\d+[\s\S]{{0,400}}{re.escape(PKG)}", hosted.split("Hosts:")[0].split("Widgets:")[-1]) is not None, "the widget is on the home screen")
    for _ in range(5):
        if match("CuttleNotes", False) and match("Jot down", False):
            break
        shell("input swipe 900 1200 150 1200 250")
        time.sleep(2)
    find("Jot down", wait=20)
    done("widget draws itself")

    # Someone new, who only wants to write something down.
    shell(f"pm clear {PKG}")
    launch()
    find("Start writing")
    shot("see_first_open")
    tap("Start writing")
    find("Welcome to CuttleNotes")
    time.sleep(1)
    shot("see_first_home")
    tap("New note")
    type_text("my first note")
    tap("Back")
    find("my first note")
    done("a first note, from nothing")
    tap("New note")
    type_text("## Trip to **Bath**")
    shell("input keyevent ENTER")
    type_text("Pack the *blue* bag")
    shell("input keyevent ENTER")
    type_text("- [ ] tickets")
    seen = " ".join(n[0] for n in nodes())
    expect("Trip to Bath" in seen and "blue bag" in seen and not re.search(r"[*#]|\[ \]", seen), f"headings, bold and boxes look finished while they're written, got {seen!r}")
    shot("see_writing_a_note")
    tap("Back")
    find("Trip to Bath")
    time.sleep(1.5)
    expect(read("Trip to Bath.md").strip() == "## Trip to **Bath**\nPack the *blue* bag\n- [ ] tickets", f"the file is still Markdown, got {read('Trip to Bath.md')!r}")
    shot("see_home_after")
    tap("More")
    shot("see_menu")
    done("formatting while writing")
    print("Everything passed")


if __name__ == "__main__":
    main()
