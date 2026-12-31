# User guide

New here? Start with [Installing](install.md).

## Controls

| | |
|---|---|
| Right trigger | Throttle |
| Left trigger | Brake |
| Left stick | Steer |
| Start | Pause |

The game lists the other buttons under **Options**. It always shows Xbox buttons, whatever your controller has on it.

### Without a controller

Choose **Use on-screen controls** in the last step of the setup, or press **Controls** on the main screen.

- **Steer** with your left thumb. The stick appears wherever you touch on the left.
- **Hold two buttons with one thumb** by sliding from one to the other. Slide from Throttle to A and the throttle stays on. Slide from Brake to Throttle to reverse.
- **Look around** by dragging an empty part of the screen on the right.
- **Move, resize or hide** any button. In the game, open **Menu**, then **Sound and controls**, then **Arrange controls**.

The buttons hide while you're using a controller. Touch the screen to bring them back.

## The menu in the game

Press **Back**, or **Select** and **Start** together. With touch, press **Menu** in the corner. If you can't see it, touch the screen first.

The race pauses while the menu is open. You can change the picture, volume, vibration, controls and cheats there, and exit the game. Most changes show straight away. For the others, the menu tells you and offers **Restart the game**.

## Settings

Changes you make on the main screen take effect the next time you start the game. You can change many of them from the menu while you play.

| Setting | What it does |
|---|---|
| Quality | Low, Medium, High or Best. Sets the others for you, except the frame rate limit and colours. |
| Frame rate limit | 30, 40, 60 or 120. A lower limit keeps the device cooler and makes the battery last longer. |
| Detail | Draws 1, 2 or 4 times as many pixels as the console. 2 and 4 look much better but run slower. After a change, the next start takes a minute or two longer. |
| Trees and grass | How far into the distance they're drawn, as a percentage. Lower is faster. Takes effect on the next track. |
| Cleaner edges | Sharpens edges as the picture is enlarged, instead of just stretching it. It makes almost no difference to speed. |
| Vivid colours | A little more contrast and colour than on the console. |
| Smooth edges | Softens jagged lines. Runs slightly slower. |
| Console edge smoothing | Finer than Smooth edges, but it runs slow and hot on a handheld. |
| Show frame rate | A small counter at the top of the screen. |
| Save memory | Clears graphics the game hasn't used for a while. Leave it on unless you have memory to spare. |
| Fast graphics | Leave it on. Only switch it off if something in the picture looks wrong. |
| Animated main screen | Dust, lights and exhaust flames behind the menu. It stops when the game starts. |
| Menu clicks | A quiet click as you move around the app. It's silent when your device is muted. |

[From rough to crisp](picture.md) explains what Detail and Cleaner edges do.

**Too hot?** Set **Frame rate limit** to 30 or 40 first. It helps more than anything else.

### Quality

| Quality | Detail | Trees and grass | The same ride on an AYN Thor |
|---|---|---|---|
| Low | 1 | 40 | 55 frames per second |
| Medium | 1 | 70 | 49 |
| High | 2 | 100 | 28 |
| Best | 4 | 100 | 18 |

Those are with the recommended graphics driver.

### Speed test

1. Start any event or free ride. A track you've ridden before, with other riders, works best.
2. Open the menu in the game and choose **Speed test**, then **Start**.
3. Ride as you normally would for 25 seconds.

It tells you how fast the game ran, then suggests one quality for looks and one for speed. Pick one, or keep yours. The numbers for the other qualities are estimates, based on what we measured on an AYN Thor.

## Graphics driver

The driver is the software that runs your device's graphics chip. A different one can be much faster, or worse. On an AYN Thor, StevenMXZ Turnip v27.0.0-R4 ran the game about 15% faster than the built-in driver, so that's the recommended one. Other chips may need another driver, so see [which one to try](../README.md#which-graphics-driver).

The app offers the best driver once, before you first play. To choose one yourself, open **Settings** and press the button under **Graphics driver**. You can download a Turnip driver with one press, or add one from a `.zip` file. The app gets it from its maker's page. If the game doesn't start with it, go back to **Built-in driver**.

## Cheats

Press **Cheats** on the main screen, or open the menu in the game. Switch on what you want, then go to **Single Player**. The game tells you when each one has unlocked.

| Cheat | What you get | Where to find it |
|---|---|---|
| Everything in the shop | All 796 items | **Customize**, where everything is now free |
| Money | $9,999,999, topped up as you spend it | Top right in **Customize** |
| Gold vehicles | 10 gold and 2 platinum ones that the shop hides | **Customize**, on the first page, next to the normal ones |
| All series | The whole X-Cross Tournament and Event Series | **Single Player** |
| Monster truck | Born Free | Pick a monster truck first, then **Customize**, **Monster Truck**, all the way to the left |
| Fox gear | 22 pieces | **Customize Rider**, **Fox Racing** |
| Graphics kits | 58 for bikes and quads | **Vehicle Parts**, **Graphic Kits**, THQ and Rainbow |
| Handlebars | 18 for bikes and quads | **Vehicle Parts**, **Handle Bars** |

To reach **Customize**, go to **Single Player**, then **Custom Event**, pick an event and press X on the page with your vehicle.

For rider gear, the page with the brands says **Available** for everything. Open a brand to see what has a price.

**Everything except money is permanent**, because the game has no way to take it back. New players get their cheats after the game has saved for the first time.

The app copies your save to `untamed/before-cheats` in its own folder before it changes anything.

## Updates

Once a day, the app checks GitHub for a newer version and tells you if there is one. It sends nothing about you or your device, and it never installs anything by itself. You can switch this off, or press **Check now**, at the end of **Settings**.

## Support pack

Has something gone wrong? Press **Game logs** on the main screen, then **Support pack**, soon after it happens. It makes one zip file, which you can save to Downloads or share. To ask for help, press **Discord** on the main screen and post it there.

| What's in it | What's not in it |
|---|---|
| Your device, Android version, chip, memory and free space | Your disc or the built game |
| The app's settings, cheats and last speed test, and how long you've played | Your saves |
| The logs from the last five times you played, and from building the game | Your accounts or any of your other files |
| How the game ended, and what Android recorded about it | |
| The name, location and size of your disc image | |

The app never sends anything on its own. The zip is all plain text, so you can open it and read it first.

## Saves

The game saves automatically to the app's own folder: `Android/data/com.untamed.recomp/files/untamed/user`. Android hides that folder from most file apps, but you can copy it with a computer over USB.

Updating the app keeps your saves. **Uninstalling it deletes them.**

### Back up and restore

Press **Saves** on the main screen. If the game is running, exit it first.

- **Back up now** saves your progress to one small file, wherever you choose. The app reads it back to check it.
- **Restore a backup** checks the file, then replaces the saves on this device with it. It works on other devices too.
- **Undo the last restore** puts back the saves you had before it, in case you change your mind.
