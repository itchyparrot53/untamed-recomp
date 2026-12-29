<div align="center">

<img src="docs/brand/readme-hero.webp" width="100%" alt="Untamed Recompiled. A motocross bike, an ATV and a buggy in a desert at sunset. Your disc. Your handheld. No emulator." />

![Status](https://img.shields.io/badge/status-early%20version-c4161c?style=for-the-badge&labelColor=1d1d1e)
![CI](https://img.shields.io/github/actions/workflow/status/itchyparrot53/untamed-recomp/ci.yml?branch=main&style=for-the-badge&label=CI&color=c4161c&labelColor=1d1d1e)
![Downloads](https://img.shields.io/github/downloads/itchyparrot53/untamed-recomp/Untamed.apk?displayAssetName=false&style=for-the-badge&label=Downloads&color=c4161c&labelColor=1d1d1e)
![Stars](https://img.shields.io/github/stars/itchyparrot53/untamed-recomp?style=for-the-badge&color=c4161c&labelColor=1d1d1e)
![Runs on Android 13 or newer](https://img.shields.io/badge/Android-13%2B-c4161c?style=for-the-badge&labelColor=1d1d1e&logo=android&logoColor=f0cf7c)
![Licence](https://img.shields.io/badge/Licence-MIT-c4161c?style=for-the-badge&labelColor=1d1d1e)

**[Website](https://itchyparrot53.github.io/untamed-recomp/)** · **[Download](#download)** · **[Quick start](#quick-start)** ·
**[User guide](docs/guide.md)** · **[How it works](docs/how-it-works.md)**

</div>

## What is Untamed Recompiled?

MX vs. ATV Untamed, the 2007 Xbox 360 game, as a real Android program. You give
the app your own disc, it builds the game on your device in a few minutes, and
then you play. It isn't an emulator.

**There is no game in here.** You need your own disc, as an `.iso` file.

<div align="center">
  <img src="docs/images/tour.webp" width="100%" alt="A short tour of the app: Set up the game, find your disc image, Build the game, Play, and the settings." />
  <p><sub>The app, from the first start to Play.</sub></p>
</div>

## Download

<div align="center">
  <a href="https://github.com/itchyparrot53/untamed-recomp/releases/latest/download/Untamed.apk"><img src="docs/brand/download-android.webp" width="60%" alt="Download for Android 13 or newer" /></a>
</div>

| You need | |
| --- | --- |
| **A device** | Android 13 or newer, a Snapdragon with Adreno 7xx graphics. Made on an AYN Thor. Others are untested. |
| **A controller** | Built in or Bluetooth. Or play with buttons on the screen. |
| **Your disc** | *MX vs. ATV Untamed (World)*, as an `.iso` you made. About 7.3 GB. |
| **Space** | About 1.5 GB more while the game is built. |

**Got a warning?** You probably will, because the app isn't from the Play Store.
[Here's what to press](docs/install.md).

## Quick start

**1. Copy your disc.** Put the `.iso` in Downloads or on the memory card.

**2. Set up the game.** The app finds the file, or you choose it. Then press
**Build the game**. It takes about 2 minutes on an AYN Thor, and happens once.

**3. Press Play.** That's it.

## Why Untamed Recompiled?

- **Native.** The game's own program, translated to C++ and compiled for your
  device's processor.
- **Yours.** Built from your disc, on your device. The disc is only ever read.
- **Self-contained.** The app has its own C++ compiler inside, and is still only
  48 MB.
- **Sharper, if you like.** Draw 2 or 4 times the console's pixels.
- **Quality in one choice.** Low, Medium, High or Best. A speed test in the game
  suggests the right one for your device.
- **Cooler, if you like.** Hold it at 30 or 40 frames and save the battery.
- **Your driver.** Use your device's own, or get a Turnip driver in one press.
- **Yours to adjust.** A menu over the game: picture, sound, controls, cheats, exit.
- **Unlockable.** Everything in the shop, money, hidden gold vehicles, all series, and
  the game's own cheat codes, as switches.
- **Safe.** Back up your save to one file, and bring it back here or on another
  device.
- **Private.** No accounts and no tracking. It goes online to fetch a driver
  when you ask, and once a day to look for a newer version. You can turn that off.

<div align="center">
  <img src="docs/images/main.webp" alt="The main screen: a large Play button, the disc, controls, saves and settings, cheats, and a motocross bike, an ATV and a buggy at sunset" width="100%" />
</div>

## From rough to crisp

The first version looked rough on a handheld: soft, jagged, and with leaves and
fences missing. Now the scenery is all there, edges are cleaner, and the game can
be drawn with 2 or 4 times the console's pixels.
**[How we did it, and what we measured](docs/picture.md)**

<div align="center">
  <a href="docs/picture.md"><img src="docs/images/before-after.webp" width="100%" alt="The same spot in the game, four times: stretched as before, with cleaner edges, at Detail 2 and at Detail 4. The palm leaves and the trees get clearer each time." /></a>
  <p><sub>The same spot in the game, magnified. The game's artwork belongs to its owners.</sub></p>
</div>

<details>
<summary><strong>More screenshots</strong></summary>

<img src="docs/images/setup.webp" alt="Step 1 of 4: find your disc image" width="100%" />
<img src="docs/images/settings.webp" alt="The settings: quality from Low to Best, and the graphics driver" width="100%" />

</details>

---

<details>
<summary><strong>How well does it run?</strong></summary>

It has been tried on one device, an AYN Thor (Snapdragon 8 Gen 2, 16 GB,
Android 13).

| | |
| --- | --- |
| **Menus** | 60 frames per second |
| **Free ride, Low** | 46 frames per second |
| **Free ride, Medium** | 42 |
| **Free ride, High** | 25, and it looks clearly better |
| **Free ride, Best** | 15, so it needs a faster device |

The free rides are all the same one, at Clearwater, with no limit on the frames.
Other places are faster or slower.

Menus and free ride have been played on the device. A whole race with saving has
been played with the PC build of the same code. **Not tested on a device yet:** a
whole race, career, long sessions, split screen, system link and the on-screen
controls.

The first time you ride on a track, some scenery fills in over about half a minute
while its graphics are prepared. That can include rocks and barriers. It happens once
for each track, and again after you change the detail.

</details>

<details>
<summary><strong>Settings</strong></summary>

| Setting | What it does |
| --- | --- |
| **Quality** | Low, Medium, High or Best. Sets most of the others for you. |
| **Most frames per second** | 30, 40, 60 or 120. Fewer keeps the device much cooler. |
| **Detail** | 1, 2 or 4 times the console's pixels. |
| **Trees and grass** | How far away they are drawn. Fewer is faster. |
| **Cleaner edges** | Enlarges the picture along its edges. Costs almost nothing. |
| **Vivid colours** | A little more contrast and colour than the console had. |
| **Graphics driver** | Your device's own, or another one. |
| **On-screen controls** | Buttons on the screen, which you can move and resize. |

The [user guide](docs/guide.md) has the rest.

</details>

<details>
<summary><strong>Cheats</strong></summary>

| Switch | What you get |
| --- | --- |
| **Everything in the shop** | All 796 things it sells: vehicles, parts and rider gear |
| **Money** | $9,999,999, filled up as you spend it |
| **Gold vehicles** | 12 gold and platinum vehicles that the shop hides |
| **All series** | The whole X-Cross Tournament and Event Series |
| **The game's own codes** | A monster truck, Fox gear, graphics kits and handlebars |

They arrive in the menus of Single Player, and the game tells you. **All but money
are for good:** the game has no way to take them back. The app keeps a copy of your
save from before. [Where to find each one](docs/guide.md#cheats)

</details>

<details>
<summary><strong>Is it really not an emulator?</strong></summary>

An emulator reads the console's program while you play, and acts it out. Here,
that program is translated once, compiled for your device, and then runs by
itself.

What the console's system and graphics chip did still has to be done by
something. That is [ReXGlue](https://github.com/rexglue/rexglue-sdk), which grew
out of the emulator [Xenia](https://xenia.jp).
[How it works](docs/how-it-works.md) explains it all.

</details>

<details id="development">
<summary><strong>Development</strong></summary>

You need Windows, [Visual Studio](https://visualstudio.microsoft.com) 2022 or
newer with "C++ Clang tools" and "C++ CMake tools", Git, Python 3.12 and about
40 GB of space. You don't need the disc.

```powershell
git clone https://github.com/itchyparrot53/untamed-recomp.git
cd untamed-recomp
.\scripts\setup.ps1             # the engine and Android's tools, into tools/
.\scripts\build-toolchain.ps1   # the compiler inside the app, about half an hour
.\scripts\build-all.ps1         # the app, in port/out/untamed.apk
```

A C++ engine, a small Java app around it, and scripts that put them together. How
it fits is in [docs/how-it-works.md](docs/how-it-works.md), and how to release is
in [docs/releasing.md](docs/releasing.md).

</details>

---

**Help:** [Installing](docs/install.md) · [User guide](docs/guide.md) ·
[Picture quality](docs/picture.md) · **Bugs and ideas:** [Issues](https://github.com/itchyparrot53/untamed-recomp/issues/new/choose) ·
**Security:** [SECURITY.md](SECURITY.md) · **Contributing:**
[CONTRIBUTING.md](CONTRIBUTING.md) · **Changes:** [CHANGELOG.md](CHANGELOG.md) ·
**AI:** [docs/ai.md](docs/ai.md)

An early version, tried on one device. If you try it on another,
[tell me how it went](https://github.com/itchyparrot53/untamed-recomp/issues/new/choose).

## Licence

Our own code is MIT. See [LICENSE](LICENSE). Everything else keeps its own
licence, listed in [THIRD_PARTY.md](THIRD_PARTY.md). None of this gives any right
to the game.

This is a fan project. It isn't affiliated with or endorsed by THQ Nordic,
Rainbow Studios or Microsoft. MX vs. ATV is a trademark of its owner.
