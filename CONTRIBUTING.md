# Helping with Untamed Recompiled

Thank you. Most of what we need isn't code.

## Without writing code

- **Try it on your device, and tell us how it went.** It has been tried on one. Say which device, and how fast free ride runs.
- **Play what nobody has yet:** a whole race, a career, an hour without a break, split screen.
- **Tell us where you hesitated.** That is where the app isn't clear enough.

[Open an issue](../../issues/new/choose) for any of these. Issues are public, so read the game log before you share it: it names your disc's file.

## With code

1. For anything big, open an issue first, so we can agree before you spend your time.
2. Build it as the [README](README.md#development) says, and read [how it works](docs/how-it-works.md).
3. Before you send a pull request:

   ```sh
   python scripts/check-public.py
   ```

GitHub then builds the whole app.

**How we name commits**

Two emojis, what happened and where, then a short instruction. Under 60 characters if you can.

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
- It uses plain words. Many people using this read English as a second language.
- It keeps people's saves.

**What we can't accept**

- **Anything from the game:** its disc, its files, its program, or code made from it. That includes what the build puts in `port/generated`.
- Links to where the game can be downloaded, or requests for them.
- Code from leaked development kits.

Contributions are shared under the project's licence, MIT. Changes to the engine patch stay under the engine's licence, BSD-3-Clause.

## Be kind

Be patient and polite, above all with beginners. People who are unpleasant to others will be asked to stop, and blocked if they don't.
