# Roadmap

What we want to improve in Untamed Recompiled, with the most important first. The AYN Thor comes first, because it's the only device we have. [Other devices](#other-devices) are at the end, and that's where we need your help.

There are no dates. We make this in our spare time, and some of these ideas may turn out not to work. What's already done is in the [changes](CHANGELOG.md).

## At a glance

On an AYN Thor, with the recommended graphics driver:

| | Now | What we're aiming for |
|---|---|---|
| Free ride, Low | 55 frames per second | A steady 60 |
| Race with a full field, Medium | About 40 | 50 or more |
| Free ride, High | 28 | A steady 30 or more |
| Heat | Not measured properly yet | A comfortable hour of play |

## 1. More speed

- **Take over what worked in Shift 2.** In [Shift 2 Recompiled](https://github.com/itchyparrot53/shift2-recomp), two changes stopped the game reading the same pictures from memory again and again. That work fell by more than three quarters. This game doesn't have them yet, and we don't know how much they'll help here.
- **Make each drawing cheaper.** The main picture is made of about 1,400 separate drawings. Our tests suggest that each one costs time, however small it is. We want to find out why.
- **Higher quality for less.** High and Best draw 2 and 4 times as many pixels. The copying between drawings gets slower too, and that's the part we can cut.
- **Fewer reflections.** Drawing them every other frame may save time. It has to look right in motion, or it stays out.

## 2. Less heat

- **Measure it properly.** We'll play the same half hour at 30, 40 and 60 frames per second and publish the temperatures and battery use. Our only figure is 80 °C on the graphics chip, from an early version that was much slower.
- **Fewer pixels, if the game allows it.** Drawing below the console's resolution would keep the device cooler and help slower ones.
- **Temperature on the screen.** The frame rate counter could show the temperature and battery as well.
- **A limit that looks after itself.** When the device gets hot, the app could lower the frame rate a little before Android slows everything down.

## 3. A better picture

- **Sharper textures.** The app can only use the game's own at the moment. The engine needs a way to swap them first.
- **No scenery filling in.** The first time you ride on a track, some of it takes about half a minute to appear. We'd like to prepare it while the track loads.
- **Test Detail and Cleaner edges together.** We've only scored them [one at a time](docs/picture.md#did-it-really-get-better).

## 4. More to do in the game

- **Finish Widescreen.** On a long screen, the first pages are stretched, and the strip at the bottom of the menus ends just before the edges.
- **Use the Thor's second screen.** The menu, the frame rate and the temperature could go there, so they don't cover the game. We haven't started on this.
- **Tilt to steer,** for playing without a controller.
- **Split screen with two controllers.** At the moment, every controller counts as player one.
- **More cheats.** All the professional riders, gravity and the difficulty are the ones we'd like to look into.

## 5. Still to be tested

Nobody has played these on a device yet, as far as we know. If you do, [tell us how it went](../../issues/new/choose).

- **Widescreen on a real phone** with a screen longer than 16:9. We'd love a screenshot
- A whole career
- An hour without a break
- System link
- Restoring a backup

## Other devices

We'd like this to run on more than a Thor. **We can't do that alone, because we don't have the devices.** A report that it doesn't work is just as useful as one that it does.

| Device | What we expect |
|---|---|
| **AYN Thor** (Snapdragon 8 Gen 2) | It works. This is the one we test on, with 16 GB of memory. |
| **The same chip,** such as the AYN Odin 2 or Retroid Pocket 6 | It should run much the same. A player told us Shift 2 works well on a Retroid Pocket 6. |
| **Another Adreno 7xx** | It has a good chance. The speed will be different, and so may the best driver. |
| **Adreno 8xx,** such as the AYN Odin 3 | Not supported yet. A player got one of our games running on a OnePlus Pad 3, with some glitches. [Which driver to try](README.md#which-graphics-driver) |
| **Adreno 6xx or older,** such as the AYN Thor Lite | Not supported yet. We need to know what goes wrong first. [Which driver to try](README.md#which-graphics-driver) |
| **Mali, Xclipse and other graphics** | Not supported. The Turnip drivers are only for Adreno, so the game would have to work with the built-in one. |
| **8 GB of memory or less** | We don't know. We've only tried 16 GB. |
| **Android 12 or older** | The app can't be installed. |

### How you can help

You don't need to write any code. You do need your own disc.

1. **Try it.** Follow the [quick start](README.md#quick-start), and use the driver the app recommends, if it does. Start on **Low**.
2. **If it works,** run the **Speed test** from the menu in the game. Then play for ten minutes or more and see whether it slows down or gets hot.
3. **If it doesn't,** try one other graphics driver, in case that's the cause.
4. **Make a support pack straight away.** On the main screen, press **Game logs**, then **Support pack**. It has the logs we need, and [the guide](docs/guide.md#support-pack) lists what's in it.
5. **Send it to us.** [Open an issue](../../issues/new/choose) and choose **I tried it on my device**, or post in #device-results on [Discord](https://discord.gg/64KWWEbAGR). Drag the zip into your message.

Please tell us:

- **Your device,** with its chip, memory and Android version
- **The graphics driver and quality** you used
- **How far you got.** Did the game build? Did the menu show? Did a race start?
- **What went wrong,** and what you did just before. "Black screen after the loading picture, but I could still hear the engine" tells us far more than "it crashed"
- **Whether it happens every time**
- **A photo or a screenshot,** if the picture looks wrong

**Check the pack before you post it.** Issues are public, and it includes the name and location of your disc image. Never send the disc, the built game or any other game files.

### What happens then

We look for the first thing that failed, and compare it with a log from a Thor. If we can fix it, we'll ask you to try a test version, because we can't check it ourselves. Once somebody has played properly on a device, we'll add it to the list above.

Do you write code? [CONTRIBUTING.md](CONTRIBUTING.md) explains how to build the app and send a change.

## What we won't do

- **Include the game,** or help anyone find it. You'll always need your own disc.
- **Add accounts, adverts or tracking.**
- **Say something works before we've measured it.**

Is something missing? [Tell us your idea](../../issues/new/choose).
