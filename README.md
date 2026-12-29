<a href="https://cuttleapps.github.io/"><picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttlenotes-dark.svg">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttlenotes.svg" alt="CuttleNotes" width="100%">
</picture></a>

CuttleNotes is a notes app for Android that keeps everything as ordinary files. You can draw, paint, edit slides and set
reminders in it too. It's one of the [Cuttle Apps](https://cuttleapps.github.io), and it used to be called Squill.

<p>
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/squill-notes.webp" alt="Notes as coloured cards" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/squill-note.webp" alt="A note with headings, tick boxes and links" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/squill-graph.webp" alt="The graph of linked notes" width="32%">
</p>

## Install

Download `CuttleNotes.apk` from the [latest release](../../releases/latest) and open it on your phone. You need Android 8 or newer.

You can also get it through [Obtainium](https://obtainium.imranr.dev):

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.shoalapps.squill%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FCuttleApps%2Fcuttlenotes%22%2C%22author%22%3A%22Cuttle%20Apps%22%2C%22name%22%3A%22CuttleNotes%22%2C%22additionalSettings%22%3A%22%7B%5C%22verifyLatestTag%5C%22%3Atrue%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22build%20%5C%5C%5C%5Cd%2B%24%5C%22%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ECuttleNotes%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22autoApkFilterByArch%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22build-%28%5C%5C%5C%5Cd%2B%29%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%220.1.%241%5C%22%7D%22%7D"><img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/obtainium.png" alt="Get CuttleNotes on Obtainium" height="48"></a>

There's a [version for Linux, Windows and Mac](../../releases/tag/desktop-latest) as well.

## Notes

- Markdown files in folders, which other Markdown apps can open
- `[[Links]]` between notes, with backlinks and a graph. Renaming a note updates the links to it
- Cards with colours, tags, pins and checklists, and a widget to tick things off
- Search with `tag:`, `folder:`, `title:`, `is:todo` and `is:pinned`
- Templates, a note for today, find and replace, tables and code blocks
- Older versions kept for 30 days, and a trash
- Imports from Obsidian, Google Keep, Evernote and Notion

Any note in the `Templates` folder can start a new one. `{{date}}`, `{{day}}`, `{{time}}` and `{{title}}` get filled in, and a
template called `Today` starts each day's note.

## Drawing and painting

Drawings are SVG files. There's a pen, marker and highlighter, with pressure where the pen has it, and shapes that tidy
themselves if you hold still. Once you've used a pen, your fingers move the page instead of drawing.

The painting studio has layers and groups, 26 blend modes, 19 brushes, selections, filters, rulers and perspective guides. It saves
as OpenRaster, which Krita can open. It doesn't have filter masks, vector layers, animation, CMYK or plugins.

## Documents and slides

- Notes can be saved as Word or PDF, and Word files open as notes
- Presentations open and save as PowerPoint, and you can edit text, shapes, pictures and speaker notes on a phone
- Reveal steps stay in CuttleNotes. Animations and master slides from PowerPoint don't come across

## Reminders

Type something like "call mum tomorrow 5pm" to set one. Reminders can repeat, snooze and show on a widget. If one was due while your phone was
off, it rings when the phone starts again.

## Sync

Pair your phone with a computer using a one-time code. They sync over your own network, encrypted, with no account.
If you change a note in both places first, both versions are kept.

## Passwords

You can lock single notes in a separate encrypted vault, or encrypt all of them with AES-256-GCM. If you encrypt everything, file names
stay visible, backups aren't encrypted, and reminders stay readable on the phone so they can still ring.

There's no way to recover a forgotten password, so those notes would be lost.

## AI disclosure

This app was mostly made by AI. Claude, from Anthropic, wrote most of the code, the tests, the release notes and
this README, and drew the icon. By 28 December 2026 it was credited on 54 of the 55 changes in this repository, not
counting automatic updates.

[calamityCocoa](https://github.com/calamityCocoa) decides what the app should do. Each release is tested
automatically on an emulator first, but nobody has read every line of the code, and some features haven't been
tried on a real phone. If something looks wrong, please [open an issue](../../issues).
The app has no AI features and doesn't send anything to an AI company.

## Privacy, licence and support

There are no ads, no tracking and no error reports. CuttleNotes only connects to a computer you've paired it with. The
[privacy policy](https://cuttleapps.github.io/privacy.html) covers all the apps. The app is in English only for now.

CuttleNotes is free software under the GNU General Public License, version 3.

If you'd like to give something, there's a [Liberapay page](https://liberapay.com/CuttleApps). It doesn't unlock anything.
