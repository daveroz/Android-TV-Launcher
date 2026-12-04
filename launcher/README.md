# Deco Launcher

A lightweight home screen for the Chromecast with Google TV and other Android TV
devices. No ads, no sponsored rows, no accounts, and no internet: it doesn't even ask for
internet access. The APK is about 400 KB.

![Deco Launcher home screen](docs/preview-home.jpg)

*Previews rendered with made-up apps. On your TV, each card shows the app's own banner, and the
light takes each app's own colours.*

## Design

**Nova**, Worldly's visual language, as LotoLab and SAB Monitor have it: a black room, deep navy
glass that reads by its icy edges, one light, Futura 100, and a face.

- **A black room, lit in one colour.** Two soft washes of the light drift slowly in the dark, a
  stronger one high on the right behind the cover and a fainter one low on the left, and swell a
  little with the bass. No haze, no rig, no film: the glass and the light show carry the rest.
- **One colour and white, never more.** The light is the primary colour of what's in focus: the
  focused app's own colour, or the main colour of the album cover playing. Its shades follow
  Nova's rule: deeper where its glow fades into the dark (each channel to the power 1.25), hot at a
  lamp's core (the colour overexposed, with a third of white). Apps and covers with no real colour
  (black, grey, white) get a cool white; before anything has focus, the light is Nova's own: ice
  (`#8FCBFF`, deep `#2F7FE8`, hot `#E9F6FF`).
- **Layout after the Apple TV app.** A light show runs right across the hero for every app, with
  the focused app's name on the left; music players also show the album cover as an LP on the right
  (videos don't show a picture, just the light show). A pill of glass with the tabs sits at the
  top, Nova's face and the DECO mark on the left and the clock in polished silver on the right.
  Rows of cards run along the bottom, and the next row peeks in.
- **Navy glass.** The tab pill, the menus and the message pill are Nova's cards: deep navy
  (`#090B12`, nearly opaque) with a fine frost, an icy rim brightest at the top left, a bevel just
  inside it, a single glint at that corner, and a hint of the light toward the right. The current
  tab is raised off the glass, as on Nova's segmented control, in white; the others are a quiet
  slate. The remote's keys (OK, HOLD OK) and the version are small key caps of glass.
- **Focus is lit.** In the top bar and the menus, what the remote is on is solid in the ice light
  with a paler glass rim and near-black text, as Nova's lit buttons. It fills its bounds exactly,
  so the focused tab is never bigger than the others.
- **The face.** Nova's robot eyes sit in a disc of dark glass with a crystal ring, top left. They
  blink and glance about, wink when you switch tabs, smile when something starts playing, nod off
  when left alone and wake up surprised when you pick up the remote. They hold still while the
  launcher isn't on screen. **They nod along to the music** (see [Audio visualizer](#audio-visualizer)):
  once Deco has found the song's beat, the eyes dip a little on every beat, squash slightly at the
  bottom, step to one side and back on alternate beats and blink on the beat.
- **Every app gets a light show**, Worldly's Sound wall on the TV, right across the screen from
  margin to margin, as tall as an album cover, in its own colour: a wall of square lamps like the
  LED panels on Justice's stage, in strips three wide in an upper and a lower panel, starting and
  ending on a whole strip at each margin. **While something plays** (in any app), it
  follows the sound: each lamp column is a part of the music, bass on the left and treble on the
  right, filling up from the bottom with it. Music players also get the LP, and their light show
  takes the album cover's colour, its music ending where the record starts. **When it's paused,
  or nothing plays,** an airstream crosses the wall, the same as Worldly's Sound widget (tuned in
  its Sound Wall Simulator): air comes in on the left on a wind that gusts slowly, and turbulence
  bends and rolls it as it crosses, spreading it out towards the right. Each bit of air leaves
  light in the lamps it passes, fading over two seconds, and a lamp lights once enough air has
  passed through it. The two blend into each other. The light is Worldly's, by Nova's one rule:
  hot cores, deep blooms. Each lit lamp has a core from the colour's deep shade (dim) to its hot
  one (bright, the colour overexposed), white-hot only at full strength, with a soft, diffused
  edge; its light blooms into the gaps between lamps (blurred by the lamp's size, as far as
  Worldly's) and in a wider glow around them, scatters in a haze over each lit strip and in a fog
  lit from below, and lit panels throw soft beams down into it. Through Nova's lens: as much bloom
  and haze as the look has, a red-orange halation round the lit lamps, and the colour fringe of a
  lens when the look has one. Dark lamps keep a faint ember. Behind the words on the left the
  lamps are dimmer, so they stay easy to read in any colour.
- **Cards are crystal buttons in the app's colour:** Nova's rounded squares (12 dp corners), the
  colour a touch lighter toward the top left and deeper toward the bottom right, with a glass rim
  paler than it, and the app's logo in white (or dark, on a light colour), from
  [Simple Icons](https://simpleicons.org) (CC0; each brand belongs to its owner) for about 40 TV
  apps: Netflix, YouTube, Spotify, Max, Apple TV, Plex, Kodi, VLC, Twitch, Crunchyroll, Paramount+,
  the Play Store and more. Other apps get their own primary colour and the one-colour icon
  Android 13+ apps ship for themed icons, or their own icon.
- **Focus is the brightest thing on screen.** The focused card lifts a little, whole, with a ring
  of ice-white light just inside its edge (and the glass's bevel faintly inside that) and a glow of
  the colour around it; the other cards step back a little.
- **Spaced capitals act, sentences read.** Small labels say what the hero shows, in spaced-out
  bold capitals with a hairline: NOW PLAYING — SPOTIFY, RECENTLY PLAYED — SPOTIFY, or TV APP above
  an app's name. Row titles have a hairline that fades out to the right, and take the light while
  one of their cards has focus. Everything you read is in sentence case.
- **Icons are thin lines** (1.6 on a 24 grid, rounded joins); only the play controls are filled.
- **Type is Futura 100**, Nova's: Text Medium for what you read, Bold for titles, labels and the
  clock. Colours: the room `#000000`, glass `#090B12` with an ice rim `#E2EEFF`, text `#EEF4F8` /
  `#C9D4DD` / `#8FA0B3`, chosen `#F4F7FA` and not `#7D8899`, ink on lit things `#0B0D12`. Amber
  `#EB9438` would mean "needs a look" and green `#34D399` "fine"; nothing else is coloured.

| An app in focus | Apps page | Settings |
|---|---|---|
| ![Light show](docs/preview-app.jpg) | ![Apps page](docs/preview-apps.jpg) | ![Settings menu](docs/preview-menu.jpg) |

### Icon

<img src="docs/icon.png" width="128" alt="Deco Launcher icon">

Nova's crystal icon, as Worldly's globe, LotoLab's ball and SAB Monitor's radar: a ball of clear
crystal on deep space, its bevel lit icy toward the top left and warm toward the bottom right,
with an icy glint and an anamorphic streak at its top left and a warm one with halation at its
bottom right. Inside, a TV: its screen cut in clear glass, on it a wall of lamps in the ice light
(Deco's light show, its tallest lamps white-hot), standing on a foot of polished silver.

- It's an adaptive icon, so it works in any shape the system uses (circle, rounded square), and it
  has a one-colour layer for Android's themed icons (the ball, the screen, its lit lamps and the
  stand).
- The TV banner (what Google TV shows in its apps row) has the ball on the left and DECO in
  polished silver Futura, with LAUNCHER in ice under it.
- Everything is drawn by [`assets/make_icon.py`](assets/make_icon.py) (needs numpy and Pillow):
  run `python3 assets/make_icon.py` from the launcher folder to redraw the layers, the themed
  icon, the banner and `docs/icon.png`.

## What it does

- **Home tab:** two rows of cards, **TV apps** and **Other apps** (phone apps), with nothing
  written under them. The Apps tab names each app.
- **Mini player** in the top bar while something plays (see [Now playing](#now-playing))
- **Apps tab:** every app in a 5-column grid. The order you set here is used everywhere.
- **Hold OK on a card** (or press Menu on remotes that have one):
  - **Move** (Apps tab): use the arrows to slide the card, then press OK
  - **Hide**, **App info**, **Uninstall**
- **Play Store** (the bag icon) opens Google Play; it only shows when the Play Store is
  installed. **⚙ Settings** has the TV's own settings first, then hidden apps, Now playing setup,
  the audio visualizer on/off, and Home button setup.
- **Up** from the top row, or **Back** from anywhere, goes to the tabs. Back on the Apps tab goes
  to Home. Focus coming up from the cards always lands on the current tab.
- **Home** while already home jumps back to the top.
- **Play/pause** on the remote controls what's playing.
- **Updates by itself** when apps are installed, removed, updated or disabled.
- **English and Spanish:** it follows the TV's language (Settings → System → Language) and
  switches by itself when you change it.

## Now playing

While Spotify, YouTube (or any app with standard media controls) is playing or paused, a small
player appears in the top bar, after Home / Apps / Play Store / ⚙: the cover, "title · artist", play/pause
and next. OK on the cover opens the player. On the player, and on the playing app's own card, the
hero shows what's playing: Spotify's cover as an LP lit in its own colours, with how far through the song it is;
a YouTube video just gets the light show, in YouTube's colour.

**Recently played.** When nothing is playing, Spotify's (and any music app's) card shows what you
last played in it, taking turns every 8 seconds: the cover as an LP in its sleeve, title, artist
and when. Video thumbnails aren't shown, so video apps keep their light show. The launcher notes each track or video as it plays, even while you're in another app, and
keeps the last 8 per app with their covers on the TV only (nothing is sent anywhere). It needs the
same notification access as the mini player, and fills up as you play things.

Android only shows other apps' media to apps with notification access, and Android TV has no
screen to turn that on, so do it once from Termux:

```bash
adb shell cmd notification allow_listener com.camdeco.launcher/com.camdeco.launcher.MediaListenerService
```

Go back to Home and start some music. **⚙ Settings → Now playing** shows whether access is on. To turn it
off, run the same command with `disallow_listener`.

### The record

The album cover is shown as an LP: the cover is the sleeve. When the song plays, the record slides
out to the left and spins at 33⅓ rpm; on pause it slows to a stop. When the song changes, the
record stops, slides back into the sleeve, the sleeve changes to the new cover, and the new record
slides out and spins. The record is pressed in the light's colour, with grooves and the cover art
on its label, and only changes colour while it's back in the sleeve: the old record goes back in its
own colour and the new one comes out in the new song's, like a different disc. Recently played songs
show their LP with the record in the sleeve.

It's lit as on Worldly's Sound widget. The record is luminous coloured vinyl, with warm light
caught in its grooves in two soft wedges that stay put while it turns, and a soft halo of light
round its edge. The light comes from inside the sleeve rather than from behind it: a dark cover's
bright parts shine as if lit from within, taking on a little of the light's colour (the art keeps
its own colours), with a thin halo hugging them (a bright cover is left as it is), on the sleeve and
on the record's label alike; a line of light runs along the sleeve's mouth and falls on the record
and its label as it comes out, brightest nearest the sleeve; and around the square sleeve there's
only a soft glow and a faint rim.

Players often resend the song they're playing, sometimes with a new copy of the cover or for a
moment without one, some drop out for a split second between songs, and many send the next song's
title a moment before its cover. Skipping to another part of a song, Spotify sends it again for a
moment without its cover, or with its logo while the cover loads. Deco goes by the song itself (app,
title, artist and album, allowing for one of those missing for a moment), not the picture, waits 1.5
seconds before deciding something has stopped, keeps a song's cover through a moment without it and
only takes up a different picture for the same song once it has stayed 1.5 seconds, and waits up to
1.5 seconds for a new song's cover (keeping the LP and its light as they are until it comes). A
player pausing for an instant doesn't let another app's paused media take the LP away either. So
none of that sends the record back into its sleeve, flashes the app's icon, logo or colour, or
flickers the mini player.

### Audio visualizer

While something plays, in any app, the light show at the top of Home follows the sound (see
[Design](#design)): each lamp column is a part of the music, from the bass on the left (40 Hz)
through voices in the middle to the treble on the right (16 kHz), and fills up from the bottom with
it, rising quickly and settling back gently; its top lamp fades in and out, so the heights change
smoothly. It's in the focused app's colour, or the album cover's when the music app's card or the
mini player has focus, where the music's columns end at the LP's record and the ones behind it
echo the treble. Paused, or when nothing plays, it goes back to the airstream.

All the music shares one volume scale, so a bassy song lights mostly the left and a sung part mostly
the middle. Higher parts get lifted to make up for music naturally carrying far more energy in
the bass.

To follow the real song, Deco listens to what the TV plays through Android's audio visualizer.
Android files that under the microphone permission ("record audio"), but Deco only reads the TV's
own sound, at low detail, and never opens a microphone. Allow it from **⚙ Settings → Audio visualizer** (the
TV asks once), or from Termux:

```bash
adb shell pm grant com.camdeco.launcher android.permission.RECORD_AUDIO
```

**⚙ Settings → Audio visualizer** says what the lamps are doing on your TV:

- **it follows the music**: Deco hears the TV's sound.
- **it moves on its own**: Deco isn't allowed to listen, or the TV keeps its sound private (some
  TVs give apps only silence). The lamps still move while music plays and go dark on pause, but
  they don't follow the song.

The same menu turns the visualizer off. It only runs while it's on screen, so it costs nothing
otherwise.

### Nodding along

The visualizer also gives Nova's face the beat. Android hands the visualizer every few
milliseconds of the TV's sound scaled up or down to fill its range, so how loud a moment is says
nothing about the music; what still shows is the sound's shape, how much of it is in each band from
bass to treble. A drum hit, a strum or a new chord changes that shape. From the same frames of
sound, 20 a second, Deco keeps how much the bands rose against the rest, over the last 12 seconds.
Hi-hats and snares count as much as a kick: in many songs they carry the beat, and a TV's speakers
hardly play bass. Twice a second it looks for the tempo where those rises repeat best (60 to 180
BPM), pins it down to a tenth of a BPM by lining them up against it, and finds where its beats fall.
A beat clock runs at that tempo and is nudged towards each finding, so the nod stays smooth. A
tempo and its half or double are the same beat to nod to: the clock runs from 68 to 136 BPM, so a
song at 150 is nodded to at 75. When the hi-hats tick on every half beat as loud as the beats, it
tells which is the beat slowly, by where the rises keep coming louder, and moves half a beat if it
was on the "and".

It nods only to a steady beat: once the tempo has held for three seconds and the clock has kept the
beat for two and a half more (seven when the beat only just stands out from other tempos), about
eight seconds into a song. Then it keeps nodding while the rises keep falling on the clock's beats,
and through a break or a quiet verse for four more seconds, at the same tempo. A new song straight
after the last is taken up once its tempo has held for three seconds; after a pause, the next song
is heard afresh. Talk doesn't keep a beat, so the face doesn't nod to the news, and it stops within
a second or so of the music stopping. Classical music, with its tempo always moving, is mostly left
alone. Music keeps the face awake. It needs the visualizer on and allowed, as above.

**⚙ Settings → Audio visualizer** also says what Nova makes of what's playing: nodding along at
so many beats a minute, still listening for the beat, or that it can't nod because Deco doesn't hear
the TV's sound.

## Install

One APK works on the Chromecast with Google TV **HD** and **4K**, and on any Android TV running
Android 8.0 or later. Install the same file on each TV. It has no native code, and its layout is
measured in screen-independent units, so it looks the same on a 1080p and a 4K screen.

From Termux on your phone (see the main README for setting up `adb`):

```bash
curl -LO https://github.com/daveroz/Cam-deco/releases/download/launcher-latest/DecoLauncher.apk
adb connect 192.168.x.x:5555
adb install -r DecoLauncher.apk
```

That link always points to the latest build from GitHub Actions (see [Building](#building)).

Then open **Deco Launcher** from the Google TV apps list to try it out.

## Make the Home button open it

On a Chromecast, Google TV keeps the Home button for itself. There are two ways
around that. Try the launcher for a while before using either.

### Option 1: Home button override (keeps Google TV installed)

On the TV, go to **Settings → System → Accessibility → Deco Launcher Home button**
and turn it on. If the switch is greyed out, run this instead:

```bash
adb shell settings put secure enabled_accessibility_services com.camdeco.launcher/com.camdeco.launcher.HomeButtonService
adb shell settings put secure accessibility_enabled 1
```

The first command replaces the list of enabled accessibility services. Any other
accessibility service you had on, such as TalkBack, gets turned off.

Each time Google TV's home screen appears, Deco Launcher opens on top of it, so
Google TV may flash for a moment. Panels that Google TV itself opens (from its
home screen app) will also bounce back to Deco Launcher. The service only
watches Google TV's windows and doesn't read anything on screen.

### Option 2: Turn off Google TV (frees the most memory)

The HD model only has 1.5 GB of RAM (the 4K has 2 GB), and Google TV's home screen is the biggest
thing running on it.
The safest way to turn it off is the script in this repo, which makes Deco Launcher Home first,
turns off only the Google TV home screen, checks Home, WiFi, Settings, casting and the rest, and
puts Google TV back by itself if anything goes wrong:

```bash
curl -LO https://raw.githubusercontent.com/daveroz/Cam-deco/ccr-beaea807-gbu79w/scripts/disable-google-tv.sh
bash disable-google-tv.sh 192.168.x.x
```

By hand, in the TV's own command line (or with `adb shell "..."` in front), this one line does
the same and was confirmed on a Chromecast HD. The 4K runs the same Google TV, so use the same line
there. It stops if Deco Launcher isn't installed, and puts Google TV back if Home doesn't open
Deco Launcher:

```
[ -n "$(pm path com.camdeco.launcher)" ] && { cmd package set-home-activity --user 0 com.camdeco.launcher/com.camdeco.launcher.HomeActivity; pm disable-user --user 0 com.google.android.apps.tv.launcherx; pm disable-user --user 0 com.google.android.tungsten.setupwraith; input keyevent KEYCODE_HOME; sleep 5; if dumpsys window | grep mCurrentFocus | grep -q com.camdeco.launcher; then echo "OK: Home opens Deco Launcher"; else echo "Home opened: $(dumpsys window | grep mCurrentFocus)"; pm enable com.google.android.apps.tv.launcherx; pm enable com.google.android.tungsten.setupwraith; echo "Google TV is back on"; fi; } || echo "STOP: Deco Launcher is not installed, nothing was changed"
```

Why the setup app goes too: on a Chromecast with Google TV, four apps can be Home, in this order:
Google TV's home screen (priority 2), Google TV setup's **recovery screen** (`setupwraith`,
priority 1), Deco Launcher (0) and Android's fallback (−1000). With only the home screen off, the
Home button lands on the recovery screen instead of Deco Launcher. (Android doesn't let the
command line turn off just that one screen, only the whole setup app.) To see the list:
`cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME`

To undo:

```bash
bash disable-google-tv.sh 192.168.x.x --undo
# or in the TV's command line:
#   pm enable com.google.android.apps.tv.launcherx; pm enable com.google.android.tungsten.setupwraith
```

**Keep the undo command.** If Deco Launcher is ever uninstalled while Google TV is off, the Home
button does nothing until you run it. With Google TV off, its own features (profiles, the For You
tab, recommendations) are gone. Casting, voice search, Settings and the Play Store are separate
apps and keep working; the script checks them.

## Updating

Download the latest APK again and install it over the old one with `adb install -r DecoLauncher.apk`.
Hidden apps and the order are kept.

Android only installs an update that is signed with the same key as the version already on the TV.
Every build on the `launcher-latest` release is signed with the same key, so they install over each
other. Only install from that link: the **DecoLauncher.apk** artifacts of early GitHub runs (before
the signing key was set up) used a different key.

If the TV says **"package conflicts with an existing package"** (or adb says
`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), the copy on the TV has a different key. Replace it once,
making sure the TV keeps a home screen meanwhile (this resets hidden apps and the order):

```bash
adb shell pm enable com.google.android.apps.tv.launcherx   # a home screen while Deco is away
adb uninstall com.camdeco.launcher
adb install DecoLauncher.apk
bash disable-google-tv.sh 192.168.x.x                      # Deco Launcher as Home again
```

## Building

### On GitHub

[`.github/workflows/build.yml`](../.github/workflows/build.yml) runs on every push that changes
`launcher/`, and from **Actions → Build APK → Run workflow**. It runs the tests, builds the release
APK, uploads it as the **DecoLauncher.apk** artifact and, on the default branch, publishes it to the
[`launcher-latest`](https://github.com/daveroz/Cam-deco/releases/tag/launcher-latest) release. The
run's summary shows the version and the signing key's SHA-256 fingerprint.

The signing key lives in one repository secret: **Settings → Secrets and variables → Actions →
New repository secret**, named `DECO_KEYSTORE_BASE64`, holding the keystore file encoded with
`base64 -w0`. It's a standard debug-style keystore (password `android`, alias `androiddebugkey`);
for a different keystore, also add `DECO_KEYSTORE_PASSWORD`, `DECO_KEY_ALIAS` and
`DECO_KEY_PASSWORD`. Without the secret, builds still run but are signed with a throwaway key and
aren't published to the release.

### On your own computer

Needs JDK 21 and the Android SDK with platform 36.

```bash
./gradlew testReleaseUnitTest    # Robolectric tests that drive the launcher with remote key presses
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

To sign with the fixed key, point `DECO_KEYSTORE_FILE` at the keystore file first; otherwise the
build uses your computer's debug key.
