# Security

Found a way that this app could harm someone? Please **don't open a public issue.** Use [Report a vulnerability](../../security/advisories/new) on the Security tab, and we'll look at it as soon as we can. This is a small project, so that may take some days.

Only the newest version gets fixes.

## What the app does

- It reads your disc image, and never writes to it.
- **Find it for me** needs Android's access to all files, as Android has no smaller permission that shows an `.iso`. The app uses it to look for `.iso` files and to read yours. It keeps no list of them and sends nothing. If you choose the file yourself, it never asks for this.
- It compiles and runs code made from that disc, and accepts only the one disc it knows, by its checksum.
- It goes online for two things. Once a day it asks GitHub for the newest version of this app, and sends nothing about you or your device. You can turn that off in the settings. And it gets a graphics driver when you press the button for it, from its maker's own page. A driver is a program that runs inside the game: only add ones you trust.
- **Support pack** makes a zip of logs, settings and facts about your device. It stays on your device until you save or share it yourself.
- Real releases are on this repository's Releases page and nowhere else. `SHA256SUMS.txt` is beside each one.
