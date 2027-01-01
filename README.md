<div align="center">

<img src="docs/brand/readme-hero.webp" width="100%" alt="Untamed Recompiled. A motocross bike, an ATV and a buggy in a desert at sunset. Your disc. Your handheld. No emulator." />

![Status](https://img.shields.io/badge/status-early%20version-c4161c?style=for-the-badge&labelColor=1d1d1e)
![CI](https://img.shields.io/github/actions/workflow/status/itchyparrot53/untamed-recomp/ci.yml?branch=main&style=for-the-badge&label=CI&color=c4161c&labelColor=1d1d1e)
![Downloads](https://img.shields.io/github/downloads/itchyparrot53/untamed-recomp/Untamed.apk?displayAssetName=false&style=for-the-badge&label=Downloads&color=c4161c&labelColor=1d1d1e)
![Stars](https://img.shields.io/github/stars/itchyparrot53/untamed-recomp?style=for-the-badge&color=c4161c&labelColor=1d1d1e)
![Runs on Android 13 or newer](https://img.shields.io/badge/Android-13%2B-c4161c?style=for-the-badge&labelColor=1d1d1e&logo=android&logoColor=f0cf7c)
![Licence](https://img.shields.io/badge/Licence-MIT-c4161c?style=for-the-badge&labelColor=1d1d1e)

**[Website](https://itchyparrot53.github.io/untamed-recomp/)** · **[Download](#download)** · **[Quick start](#quick-start)** ·
**[User guide](docs/guide.md)** · **[How it works](docs/how-it-works.md)** · **[Discord](https://discord.gg/64KWWEbAGR)**

</div>

> [!IMPORTANT]
> **This is a very early version, and we've only tested it on one device:** the AYN Thor Max with 16 GB that it was built on and for. On anything else, please don't expect it to work flawlessly.
>
> **Something not right?** On the app's main screen, press **Game logs**, then **Support pack**. Share that zip on [our Discord](https://discord.gg/64KWWEbAGR), tell us which device you have, and we'll look into it. [What's in the pack?](docs/guide.md#support-pack)

## What is Untamed Recompiled?

Untamed Recompiled is MX vs. ATV Untamed, the 2007 Xbox 360 game, running as a real Android
app. You give it your own disc, it builds the game on your device in a few
minutes, and then you play. It isn't an emulator.

**There is no game in here.** You need your own disc, as an `.iso` file.

<div align="center">
  <img src="docs/images/tour.webp" width="100%" alt="A short tour of the app: Set up the game, find your disc image, Build the game, Play, and the settings." />
  <p><sub>The app, from the first start to Play.</sub></p>
</div>

https://github.com/user-attachments/assets/cdb4afe9-5765-499e-9845-46ddedfff5e2

<div align="center">
  <p><sub>A race on an AYN Thor, on Medium quality.</sub></p>
</div>

## Download

<div align="center">
  <a href="https://github.com/itchyparrot53/untamed-recomp/releases/latest/download/Untamed.apk"><img src="docs/brand/download-android.webp" width="60%" alt="Download for Android 13 or newer" /></a>
</div>

You bring your own disc. The app does the rest on your device.

| You need | |
| --- | --- |
| **A device** | Android 13 or newer, and a Snapdragon with Adreno 7xx graphics. We only test on an AYN Thor Max. Other devices may work, but we can't promise it. |
| **A controller** | Built in or Bluetooth. You can also play with buttons on the screen. |
| **Your disc** | *MX vs. ATV Untamed (World)*, as an `.iso` you made yourself. It's about 7.3 GB. |
| **A graphics driver** | Optional. The app offers to download the best one we know for this game (about 3 MB). On an AYN Thor it's about 15% faster than the built-in one. [Other chips may need another one](#which-graphics-driver). |
| **Free space** | Room for the `.iso`, which stays on your device, and about 1.5 GB more while the game builds. |
| **Internet** | Only to get the app and the driver. You can play offline. |

**Only that release works.** You can [check your `.iso` on the website](https://itchyparrot53.github.io/untamed-recomp/#check)
before you copy it. We can't help you find game files.

**Need a hand?** [Join us on Discord](https://discord.gg/64KWWEbAGR). You can ask for help, tell us how it
runs on your device, or just have a chat.

**Got a warning?** You probably will, because the app isn't from the Play Store.
[Here's what to press](docs/install.md).

## Quick start

**1. Copy your disc.** Put the `.iso` in Downloads or on your SD card.

**2. Set up the game.** The app finds the file, or you can choose it yourself. Then
press **Build the game**. That takes about 2 minutes on an AYN Thor, and you only do
it once.

**3. Press Play.** The first time, the app offers you a faster graphics driver.

## Which graphics driver?

The driver is the software that runs your device's graphics chip. **Different chips
need different drivers.** With the wrong one, the game can be slow, show glitches or
stay black. To find your chip, look up your device's specifications.

| Graphics chip | For example in | Try first | If that doesn't work |
| --- | --- | --- | --- |
| **Adreno 740** | AYN Thor, AYN Odin 2, Retroid Pocket 6 | StevenMXZ R4. **We tested this one** | StevenMXZ R2 |
| **Other Adreno 7xx** | Snapdragon 8 Gen 1 and 8 Gen 3 | StevenMXZ R4 | StevenMXZ R2 |
| **Adreno 8xx** (not supported yet) | AYN Odin 3, OnePlus Pad 3 | StevenMXZ R4 | [StevenMXZ Gen8 V41](https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/tag/v27-r4), then the built-in driver |
| **Adreno 6xx** (not supported yet) | AYN Thor Lite, Retroid Pocket 5 | [StevenMXZ R3](https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/tag/v40) | The built-in driver |
| **Mali, Xclipse and others** (not supported) | Dimensity, Tensor and Exynos phones | The built-in driver | These drivers only work with Adreno |

**Only the Adreno 740 is tested by us.** The rest are places to start, based on other
ports and on what players tell us. New drivers come out all the time, so please do
your own research into what works best on your device, and
[tell us what you find](https://discord.gg/64KWWEbAGR).

- **To change it,** open **Settings** and press the button under **Graphics driver**.
  The app can download R2 and R4 for you.
- **For R3 and Gen8 V41,** download the `.zip` from the links above. Don't unpack it.
  Then press **Add a driver from a .zip file**.
- **Don't use R3 on an Adreno 740.** It drew stripes across the picture in Shift 2.
- **If the game doesn't start,** go back to **Built-in driver**.

## Why Untamed Recompiled?

- **It's native.** The game's own program is translated to C++ and compiled for
  your device's processor.
- **It's yours.** It's built from your disc, on your device. The app only ever
  reads the disc.
- **Nothing else to install.** The C++ compiler is inside the app, which is still
  only 48 MB.
- **A sharper picture.** You can draw 2 or 4 times as many pixels as the console did.
- **One quality setting.** Choose Low, Medium, High or Best. A speed test in the
  game suggests the right one for your device.
- **A cooler device.** Limit the game to 30 or 40 frames per second to save the
  battery.
- **A wider view on long screens.** If your screen is longer than 16:9, you see more of
  the track at the sides, and nothing in a race is stretched. It's new, and we haven't
  tried it on a real phone yet.
- **The right driver.** The app marks the best one for this game, and you get it with
  one press.
- **A menu over the game.** Change the picture, sound, controls and cheats while
  you play.
- **Cheats.** Everything in the shop, money, hidden gold vehicles, all series and
  the game's own cheat codes, all as switches.
- **Several saves.** Make a copy of your save to play around in, or start a new one.
  Your real one stays as it is.
- **Backups.** Save your progress to one file, then restore it here or on another
  device.
- **Private.** There are no accounts and no tracking. The app only goes online to
  download a driver when you ask, and once a day to look for a newer version. You can
  turn that off.

<div align="center">
  <img src="docs/images/main.webp" alt="The main screen: a large Play button, the disc image, controls, saves, cheats, settings and logs, beside a motocross bike, an ATV and a buggy at sunset" width="100%" />
</div>

## From rough to crisp

The first version looked rough on a handheld. It was soft and jagged, and leaves
and fences were missing. Now the scenery is all there, edges are cleaner, and you
can draw the game with 2 or 4 times as many pixels as the console.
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

We've tried it on one device, an AYN Thor Max (Snapdragon 8 Gen 2, 16 GB,
Android 13).

| | |
| --- | --- |
| **Menus** | 60 frames per second |
| **Free ride, Low** | 55 frames per second |
| **Free ride, Medium** | 49 |
| **Race with a full field, Medium** | About 40 |
| **Free ride, High** | 28, and it looks clearly better |
| **Free ride, Best** | 18, so it needs a faster device |

The free rides are all the same one, at Clearwater, with no frame rate limit and the
recommended driver, StevenMXZ Turnip v27.0.0-R4. The built-in driver is about 15%
slower. Other places run faster or slower, and so do other vehicles: on a quad, version
1.3.0 made 52 on Low and 46 on Medium.

Free rides and a race have been played on the device, and several saves have been tried
there too. **Not tested on a device yet:** a whole career, long sessions, restoring a
backup, split screen and system link.

The first time you ride on a track, some scenery takes about half a minute to fill
in while its graphics are prepared. That can include rocks and barriers. It happens
once for each track, and again if you change the detail.

</details>

<details>
<summary><strong>Settings</strong></summary>

| Setting | What it does |
| --- | --- |
| **Quality** | Low, Medium, High or Best. Sets most of the others for you. |
| **Frame rate limit** | 30, 40, 60 or 120. A lower limit keeps the device cooler. |
| **Detail** | 1, 2 or 4 times as many pixels as the console. |
| **Trees and grass** | How far into the distance they're drawn. Lower is faster. |
| **Widescreen** | Fills a screen longer than 16:9 and shows more of the track at the sides. |
| **Cleaner edges** | Sharpens edges as the picture is enlarged. It makes almost no difference to speed. |
| **Vivid colours** | A little more contrast and colour than on the console. |
| **Graphics driver** | The built-in one, one you download in the app, or one from a file. The best one for this game is marked. |
| **On-screen controls** | Buttons on the screen, which you can move and resize. |

The [user guide](docs/guide.md) covers the rest.

</details>

<details>
<summary><strong>Cheats</strong></summary>

| Switch | What you get |
| --- | --- |
| **Everything in the shop** | All 796 items: vehicles, parts and rider gear |
| **Money** | $9,999,999, topped up as you spend it |
| **Gold vehicles** | 12 gold and platinum vehicles that the shop hides |
| **All series** | The whole X-Cross Tournament and Event Series |
| **The game's own codes** | A monster truck, Fox gear, graphics kits and handlebars |

They unlock when you open Single Player, and the game tells you when they have.
**Everything except money is permanent**, because the game has no way to take it
back. The app copies your save first. They only change the save you're playing, so you can
use them in a copy. [Where to find each one](docs/guide.md#cheats)

</details>

<details>
<summary><strong>Is it really not an emulator?</strong></summary>

An emulator reads the console's program while you play and acts it out. Here, that
program is translated once, compiled for your device, and then runs by itself.

Something still has to do the job of the console's system and graphics chip. That's
[ReXGlue](https://github.com/rexglue/rexglue-sdk), which grew out of the emulator
[Xenia](https://xenia.jp). [How it works](docs/how-it-works.md) explains it all.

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

The project is a C++ engine, a small Java app around it, and the scripts that put
them together. [How it works](docs/how-it-works.md) shows how it fits, and
[Making a release](docs/releasing.md) covers releases.

</details>

---

**Help:** [Installing](docs/install.md) · [User guide](docs/guide.md) ·
[Picture quality](docs/picture.md) · **Bugs and ideas:** [Issues](https://github.com/itchyparrot53/untamed-recomp/issues/new/choose) ·
**Security:** [SECURITY.md](SECURITY.md) · **Contributing:**
[CONTRIBUTING.md](CONTRIBUTING.md) · **Changes:** [CHANGELOG.md](CHANGELOG.md) ·
**Roadmap:** [ROADMAP.md](ROADMAP.md) · **AI:** [docs/ai.md](docs/ai.md)

This is an early version, and we've only tried it on one device. The
[roadmap](ROADMAP.md) has what comes next. If you try it on
another, [tell us how it went](https://github.com/itchyparrot53/untamed-recomp/issues/new/choose).

## Licence

Our own code is MIT. See [LICENSE](LICENSE). Everything else keeps its own
licence, listed in [THIRD_PARTY.md](THIRD_PARTY.md). None of this gives you any right
to the game.

This is a fan project. It isn't affiliated with or endorsed by THQ Nordic,
Rainbow Studios or Microsoft. MX vs. ATV is a
trademark of its owner.
