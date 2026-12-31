# Helping with Untamed Recompiled

Thank you. Most of what we need isn't code.

## Without writing code

- **Try it on your device and tell us how it went.** We've only tried one. Tell us which device you have and how fast free ride runs.
- **Play what nobody has yet:** a whole race, a career, an hour without a break, split screen.
- **Tell us where you got stuck.** That's where the app isn't clear enough.

The [roadmap](ROADMAP.md) has what we're working on, and [what to send us](ROADMAP.md#how-you-can-help) from your device.

[Open an issue](../../issues/new/choose) for any of these. Issues are public, so read the game log before you share it, because it includes the name of your disc image.

## With code

1. For anything big, open an issue first, so we can agree on it before you spend your time.
2. Build it as the [README](README.md#development) describes, and read [how it works](docs/how-it-works.md).
3. Before you send a pull request, run:

   ```sh
   python scripts/check-public.py
   ```

GitHub then builds the whole app.

**How we name commits**

Use two emojis, for what happened and where, then a short instruction. Keep it under 60 characters if you can.

```text
✨ 🎨 Add a button for the game log
🐛 🧠 Fix the check of a cut-off disc
📝 📝 Explain how to unpack a zip
```

| What happened | | Where | |
| --- | --- | --- | --- |
| ✨ | Feature | 🧠 | The engine and the game's hooks |
| 🐛 | Bug fix | 🎨 | The app's screens and the website |
| ♻️ | Refactor | ⚙️ | Scripts and settings |
| 🔼 | Upgrade | 🐳 | The GitHub workflows |
| 🔥 | Remove | 📦 | Dependencies |
| ⚡ | Performance | 🗄️ | Saves |
| 🧪 | Test or work in progress | 📝 | README, guides and comments |
| 🔒 | Security | ✅ | A checkpoint, once its checks passed |
| 🏁 | Milestone | | |
| 📝 | Documentation | | |
| ⚙️ | Maintenance | | |

**What we look for**

- It works with a controller and is easy to read on a small screen.
- The text is in plain British English, and uses the same names for things as the rest of the app.
- It never puts anyone's saves at risk.

**What we can't accept**

- **Anything from the game:** its disc, its files, its program, or code made from it. That includes what the build puts in `port/generated`.
- Links to places to download the game, or requests for them.
- Code from leaked development kits.

Contributions are shared under the project's licence, MIT. Changes to the engine patch stay under the engine's licence, BSD-3-Clause.

## Be kind

Be patient and polite, especially with beginners. Anyone who is unpleasant to others will be asked to stop, and blocked if they don't.
