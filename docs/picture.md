# From rough to crisp

How the game went from its first run on a handheld to how it looks now.

<img src="images/before-after.webp" width="100%" alt="The same spot in the game, four times: stretched as before, with cleaner edges, at Detail 2 and at Detail 4. The palm leaves and the trees get clearer each time." />

The same spot in the game, magnified, taken on a PC with the same engine. The Detail pictures are without Cleaner edges. The game's artwork belongs to its owners.

## How it looked at first

The first version ran on an AYN Thor at about 12 frames per second, and it looked rough:

- **Soft and jagged.** The Xbox 360 drew this game at 1280 × 720. That picture was simply stretched over a 1920 × 1080 screen, which blurs it and makes every jagged edge bigger.
- **Things were missing.** Leaves and fences weren't drawn properly.

## What we changed

### 1. The missing leaves and fences

The game draws leaves and fences as flat pictures with see-through holes. It did that in a way the Thor's graphics driver refuses, so it skipped them: 18,960 failed drawings in one test. We now decide for each pixel whether it is there or not, which every driver can do. The same test then skipped none, and the trees are full.

### 2. A smarter way to fill the screen

The game's finished picture still has to grow to fit your screen. Instead of stretching it, the app looks at the 12 pixels around each point, finds out which way the edge there runs, and blends along it. Slanted lines come out smoother and stay crisp.

The method is from AMD's FidelityFX Super Resolution 1.0. There is no AI in it. It costs almost nothing, so **it's on from the start**, as **Cleaner edges on the screen**.

### 3. Drawing more to begin with

This is the big one. Enlarging can't bring back what was never drawn, so the app can draw the whole game with more pixels than the console did. Palm leaves, tyre tracks and distant trees get detail that the Xbox 360 never showed. It's all from the game's own models and textures.

| Detail | What is drawn | On an AYN Thor |
|---|---|---|
| 1 | 1280 × 720, like the console | About 42 frames per second in our test ride |
| 2 | 1280 × 1440 | About 25 in the same ride |
| 4 | 2560 × 1440 | About 15 in the same ride |

**It starts at 1,** because that's the fastest. For the crisp picture, choose 2 or 4 under **Settings → Detail**. The first start after that is black for a minute or two.

Detail 2 doubles the lines and not the columns. We tried both, and the lines helped more.

### 4. Making it fast enough

A sharper picture is no use at 12 frames per second. The game kept copying its picture between the graphics chip and memory, hundreds of times a frame. A PC hardly notices, but it's slow on a handheld. In a race we counted on a PC, that went from more than 430 times to 46. On the Thor, the test ride now runs at about 33 frames per second at Detail 1.

Many of those fixes come from [ProjectShift](https://github.com/punitr2007/ProjectShift).

## Did it really get better?

We didn't want to trust our eyes alone. So we took the same view of the game on a PC, once with each setting, and scored each picture against one with nine times the console's pixels. 100 would be a perfect match.

| | Score |
|---|---|
| Just stretched, as it was | 72 |
| Cleaner edges | 73 |
| Detail 2 | **83** |
| Detail 4 | **89** |

So the smarter enlarging helps a little, and drawing more helps a lot.

The score is the average of four: how alike the pictures are, their edges, their fine detail and their colours. It's one view, standing still, and Detail was scored without Cleaner edges.

## What didn't make it

- **Extra sharpening.** It scored lower, so it's off.
- **Finer texture filtering.** It made no difference worth having.
- **The console's own edge smoothing.** It's slow and hot on a phone, so it's off. You can switch it on in the settings.
- **New textures.** The game's own are used as they are. The app can't swap them yet.

There is also a **Vivid colours** switch. It adds a little contrast and colour, which is a matter of taste.

## Where the code is

The upscaler is `guest_output_upscale.ps.hlsl` in [the engine patch](../port/patches/rexglue-v0.16.1.patch), and [Prefs.java](../android/java/com/untamed/recomp/Prefs.java) turns the settings into options. Drawing more pixels is a feature of [ReXGlue](https://github.com/rexglue/rexglue-sdk). Everyone's licences are in [THIRD_PARTY.md](../THIRD_PARTY.md).
