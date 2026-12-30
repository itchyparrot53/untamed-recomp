# Security

Found a way this app could harm someone? Please **don't open a public issue.** Use [Report a vulnerability](../../security/advisories/new) on the Security tab, and we'll look at it as soon as we can. This is a small project, so that may take a few days.

Only the newest version gets fixes.

## What the app does

- It reads your disc image and never writes to it.
- **Find it for me** needs access to all files, because Android has no smaller permission that shows an `.iso`. The app uses it to look for `.iso` files and to read yours. It doesn't keep a list of them or send anything. If you choose the file yourself, it never asks for this.
- It compiles and runs code made from that disc. It checks the disc first and only accepts the one it knows.
- It goes online for two things. Once a day it asks GitHub for the newest version of this app, and sends nothing about you or your device. You can turn that off in the settings. It also downloads a graphics driver from its maker's own page when you press the button for it. A driver is a program that runs inside the game, so only add ones you trust.
- **Support pack** makes a zip of logs, settings and facts about your device. It stays on your device until you save or share it yourself.
- Real releases are on this repository's Releases page and nowhere else. `SHA256SUMS.txt` is next to each one.
