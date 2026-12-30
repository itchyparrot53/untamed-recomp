# How it works

## On your device

1. **Check.** The app reads the disc image and compares the game's program with the one it knows.
2. **Translate.** The recompiler, from [ReXGlue](https://github.com/rexglue/rexglue-sdk), turns that PowerPC program into C++. This takes a few seconds.
3. **Compile.** Clang, which is inside the app, compiles the C++ for your processor. This is the long part.
4. **Link.** The result is joined with our own code into one library, which stays in the app's private folder.
5. **Play.** The app loads that library. Pictures, sound and tracks come straight from your `.iso`.

Steps 1 to 4 happen once, and again when a new version of the app needs them.

## What is where

| Folder | What's in it |
|---|---|
| `android/` | The app: setup, settings, and building the game on the device |
| `port/` | The recompiler's settings for this game, our changes to the game, and the engine patch |
| `scripts/` | Setup, build and release |
| `licences/` | Licence texts that the parts don't include themselves |

The engine is ReXGlue SDK 0.16.1 with `port/patches/rexglue-v0.16.1.patch`. The patch adds another graphics driver, fewer render passes, smaller shaders and an upscaler, all as options.

## How the app is built without the game

The app carries a **build kit**: the headers, our own compiled code, and the exact commands the device needs. To make it, the build compiles our code, which calls some of the game's functions by their address, such as `sub_82301480`.

`scripts/make-standin.py` provides those. It writes the same headers as the recompiler would, from the engine's own template, with only the functions our code names. Each one is empty. So the whole app is built on GitHub from what you see here, and no part of the game is ever there.

This changes nothing in the app. The kit has a fingerprint made from everything in it, and it comes out the same with the stand-ins as with the real disc.

Two checks make sure it stays that way:

- `scripts/build-apk.ps1` looks through every library in the app and stops if one of the game's functions is in it.
- `scripts/check-public.py` looks through the repository for game files, code made from the game, and keys.

## With the disc

If you own the disc, the build can also prove that the kit works:

```powershell
.\scripts\setup.ps1 -Disc 'D:\path\to\your.iso'
.\scripts\build-all.ps1
.\scripts\shell.ps1 python scripts\make-buildkit.py --check
```

The last line acts as the device. It builds the game with nothing but the kit and your disc's program, then compares the result with the normal build. Anything made from the disc stays in folders that Git ignores. **Never share those.**
