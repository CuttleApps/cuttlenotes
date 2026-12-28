"""Pictures of the same few steps in the last release and in this one. Only for looking at while this is being changed."""
import sys
from phone_test import *


def steps(kind, apk):
    adb("uninstall", PKG)
    adb("install", apk, check=True)
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    launch()
    shot(f"look_{kind}_1_first_open")
    if match("Skip", False):
        tap("Skip")
    else:
        tap("Start writing")
    find("Welcome to CuttleNotes")
    time.sleep(1)
    shot(f"look_{kind}_2_home")
    if kind == "before":
        tap("New")
        shot("look_before_3_new")
        tap("New checklist")
    else:
        tap("New checklist")
    tap("Note text")
    shell("input keyevent MOVE_END")
    for i, item in enumerate(("milk", "eggs", "bread")):
        if i:
            shell("input keyevent ENTER")
        type_text(item)
    if kind == "after":
        left, top, _, _ = find("Note text")[3]
        shell(f"input tap {left + 28} {top + 36}")
        time.sleep(1.5)
    shot(f"look_{kind}_4_checklist")
    tap("Back")
    find("milk")
    tap("New note")if kind == "after" else (tap("New"), tap("New note"))
    tap("Note text")
    for text in ("## Trip to **Bath**", "Pack the *blue* bag"):
        type_text(text.replace("*", "\\*").replace("#", "\\#"))
        shell("input keyevent ENTER")
    shot(f"look_{kind}_5_note")
    tap("Back")
    time.sleep(2)
    shot(f"look_{kind}_6_home")


adb("root")
time.sleep(3)
steps("before", sys.argv[1])
steps("after", sys.argv[2])
