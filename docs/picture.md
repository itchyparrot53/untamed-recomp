# From rough to crisp

This is how the game went from its first run on a handheld to how it looks now.

<img src="images/before-after.webp" width="100%" alt="The same spot in the game, four times: stretched as before, with cleaner edges, at Detail 2 and at Detail 4. The palm leaves and the trees get clearer each time." />

These show the same spot in the game, magnified. We took them on a PC with the same engine, and the Detail pictures don't use Cleaner edges. The game's artwork belongs to its owners.

## How it looked at first

The first version ran on an AYN Thor at about 12 frames per second, and it looked rough:

- **Soft and jagged.** The Xbox 360 drew this game at 1280 × 720. Stretching that over a 1920 × 1080 screen blurs it and makes every jagged edge bigger.
- **Things were missing.** Leaves and fences weren't drawn properly.

## What we changed

### 1. The missing leaves and fences

The game draws leaves and fences as flat pictures with see-through holes. The Thor's graphics driver doesn't support the way it did that, so it skipped them. In one test, 18,960 drawings failed. We now decide pixel by pixel what is solid and what is a hole, which every driver can do. The same test then skipped none, and the trees are full.

### 2. A smarter way to fill the screen

The finished picture still has to be enlarged to fit your screen. Instead of stretching it, the app looks at the 12 pixels around each point, works out which way the edge runs, and blends along it. Slanted lines come out smoother and stay crisp.

The method is from AMD's FidelityFX Super Resolution 1.0. There is no AI in it. It makes almost no difference to speed, so **Cleaner edges** is on by default.

### 3. Drawing more to begin with

This makes the biggest difference. Enlarging can't bring back what was never drawn, so the app can draw the whole game with more pixels than the console did. Palm leaves, tyre tracks and distant trees show detail you never saw on the Xbox 360, and it all comes from the game's own models and textures.

| Detail | What is drawn | On an AYN Thor |
|---|---|---|
| 1 | 1280 × 720, like the console | About 42 frames per second in our test ride |
| 2 | 1280 × 1440 | About 25 in the same ride |
| 4 | 2560 × 1440 | About 15 in the same ride |

We measured these with the Thor's built-in driver. The driver that the app now recommends is about 15% faster.

**The default is 1,** because it's the fastest. For a crisper picture, open **Settings** and set **Detail** to 2 or 4. The next start can stay black for a minute or two.

Detail 2 doubles the number of lines, not columns. We tried both, and more lines helped more.

### 4. Making it fast enough

A sharper picture is no use at 12 frames per second. The game kept copying its picture between the graphics chip and memory, hundreds of times a frame. A PC hardly notices, but it's slow on a handheld. In a race on a PC, we got that down from more than 430 copies a frame to 46. On the Thor, the same ride now runs at about 42 frames per second at Detail 1 with the built-in driver, or 49 with the recommended one.

Many of those fixes come from [ProjectShift](https://github.com/punitr2007/ProjectShift).

## Did it really get better?

We didn't want to trust our eyes alone. So we took the same view of the game on a PC with each setting, and scored each picture against one with nine times as many pixels as the console. A perfect match would score 100.

| | Score |
|---|---|
| Just stretched, as before | 72 |
| Cleaner edges | 73 |
| Detail 2 | **83** |
| Detail 4 | **89** |

Smarter enlarging helps a little. Drawing more helps a lot.

The score is the average of four others: overall likeness, edges, fine detail and colours. It comes from one view with the camera still, and we scored Detail without Cleaner edges.

## What didn't make it

- **Extra sharpening.** It scored lower, so it's off.
- **Finer texture filtering.** You couldn't really see the difference.
- **Console edge smoothing.** It runs slow and hot on a handheld, so it's off. You can switch it on in the settings.
- **New textures.** The app uses the game's own and can't swap them yet.

There's also a **Vivid colours** switch, which adds a little contrast and colour. Whether that's better is up to you.

## Where the code is

The upscaler is `guest_output_upscale.ps.hlsl` in [the engine patch](../port/patches/rexglue-v0.16.1.patch), and [Prefs.java](../android/java/com/untamed/recomp/Prefs.java) turns the settings into options. Drawing more pixels is a feature of [ReXGlue](https://github.com/rexglue/rexglue-sdk). Everyone's licences are in [THIRD_PARTY.md](../THIRD_PARTY.md).
