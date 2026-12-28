# Security

Found a way that this app could harm someone? Please **don't open a public issue.** Use [Report a vulnerability](../../security/advisories/new) on the Security tab, and we'll look at it as soon as we can. This is a small project, so that may take some days.

Only the newest version gets fixes.

## What the app does

- It reads your disc image, and never writes to it.
- It compiles and runs code made from that disc, and accepts only the one disc it knows, by its checksum.
- It goes online only when you press the button that gets a graphics driver. That comes from its maker's own page. A driver is a program that runs inside the game: only add ones you trust.
- Real releases are on this repository's Releases page and nowhere else. `SHA256SUMS.txt` is beside each one.
