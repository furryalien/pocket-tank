# w3tank: pocket-tank full screen on a Linux touch tablet

The PC simulator (`sim/`) built for the **Acer Iconia W3-810**: an 8.1" Windows 8 tablet from 2013 with an
Atom Z2760 (32-bit x86, 1.8 GHz, 2 GB), running Debian 12 i386 and Xfce on X11
([acer-iconia-w3-linux](https://github.com/furryalien/acer-iconia-w3-linux)). It uses the same code as
apktank: `sim/` and `common/` unchanged, the 14M model as the brain from the start, and the phone's touch layer
(`apktank/platform/android_ui.inc`).

Tested on the tablet: it runs full screen with the model on, and touch, the menu and saves work.

## The build

`make W3TANK=1` in `sim/` builds `./fishsim-w3tank` with:

| | |
|---|---|
| `-DTANK_P4 -DTANK_TAB5 -DTANK_W=1152` | the home tank's 720-row world as wide as a 16:10 screen: 1152 x 720 fills 1280 x 800 exactly. `W3TANK_W=...` sets another width (a multiple of 32) |
| `-DPT_TABLET` | turns on `PT_TOUCH_UI`, the switch the Android build now uses too: the model on at start, the glass filling the screen (PIXELART scaling, which SDL's software renderer does as nearest), quick taps kept, the MENU button and HOW TO PLAY |
| `-malign-double` (32-bit x86 only) | i386 puts `int64_t` and `double` at 4 inside structs; the saves have them at 8, as on the boards. Without it the SAVE / SHELF LAYOUT LOCK asserts fail. The SDL event fields and libc structs the sim shares keep their offsets |
| `-D_DEFAULT_SOURCE` | glibc's `CLOCK_MONOTONIC` under `-std=c11` (`vicon_bench.c`) |

Under `PT_TABLET` the menu also has **Quit** (saves and closes, as Q does), and a battery Linux cannot read
shows as plugged in instead of the sim's draining pretend cell.

The battery is read from `/sys/class/power_supply` on a thread of its own every 10 s, never on the frame loop.
`SDL_GetPowerInfo` asks UPower, and on the W3-810 UPower does not start (its D-Bus activation times out after
25 s), so the tank stood still for a moment every few seconds. Reading `/sys` takes 7 - 20 ms; with it the tablet
ran 50 minutes with no slow frame. Any frame of 250 ms or more is logged ("slow frame") to
`~/.cache/pocket-tank/pocket-tank.log`, so a stall shows.

## Building for the tablet

The W3-810's own scripts do it on an x86-64 Linux PC
([update-w3-pocket-tank.sh](https://github.com/furryalien/acer-iconia-w3-linux/blob/main/scripts/update-w3-pocket-tank.sh)):

1. a Debian 12 i386 chroot (debootstrap), with the X11, PulseAudio and ALSA headers;
2. SDL3 3.4.22 from `apktank/scripts/fetch_sdl3.sh`, built static with X11, PulseAudio and ALSA;
3. `make W3TANK=1 ARCH="-march=bonnell -mtune=bonnell -mfpmath=sse"` (the Atom Z2760 is a Saltwell core,
   Bonnell's instruction set) with `SDL_LIBS="$(pkg-config --static --libs sdl3)"`. The program needs only
   libc and libm; SDL loads X11 and the sound libraries itself;
4. `--selftest-llm`, `--selftest-touch`, `--selftest-home`, `--selftest-ten` and `--selftest-autokeep` in the chroot;
5. `/opt/pocket-tank/{sim/pocket-tank, model/out, assets/sounds}` on the tablet, the launcher
   `/usr/local/bin/pocket-tank` and the menu entry under Games (below).

It builds this repository's `main` at a pinned commit, checked out detached in its clone
(`~/w3build/pocket-tank`), with `git checkout -f`: commit or stash any work in that clone before running it.

## The launcher and the menu entry

[`pocket-tank`](pocket-tank) and [`pocket-tank.desktop`](pocket-tank.desktop), the copies the W3-810's
installer puts at `/usr/local/bin/pocket-tank` and `/usr/share/applications/` (its icon is
`apktank/android`'s `mipmap-xxxhdpi/ic_launcher.png`, as `pocket-tank` in the hicolor theme):

- X11 (`SDL_VIDEO_DRIVER=x11`) and SDL's software renderer (`SDL_RENDER_DRIVER=software`): the W3-810 has no
  GPU driver under Linux. Either can be set before starting it to compare;
- one tank at a time: the launcher holds `flock` on `~/.cache/pocket-tank/running.lock` (fd 9, which the game
  keeps) and a second start, a double tap on the menu entry, exits. Two copies halved the Atom's speed for both,
  saved over the same tank and emptied the running one's log;
- `--fullscreen` from `/opt/pocket-tank/sim`, the sim's output to `~/.cache/pocket-tank/pocket-tank.log`.

The saves are in `~/.cache/pocket-tank/`, as on the PC.
