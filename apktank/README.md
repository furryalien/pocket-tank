# apktank: pocket-tank on Android

The PC simulator (`sim/`) built as an Android app, the same way
[esp32flight's apkflight](https://github.com/theqkash/esp32flight/tree/main/apkflight)
wraps its firmware: one source of truth, `sim/` and `common/` compiled
unchanged into an SDL app. The 14M model is the brain from the start.

The tank is the default board's (the 1.8 rectangle, 448 x 368), drawn as big as
the screen allows in landscape. A finger is the mouse: tap, hold, drag and wipe
as on the sim.

## Layout

| | |
|---|---|
| `platform/android_main.c` | `SDL_main`: copies the model and sound bank out of the APK, sets `HOME` and the working directory, then runs the sim's `main()` (compiled as `pt_sim_main`) |
| `android/` | the Gradle project (AGP 8.7, Gradle 8.9, NDK r27, CMake 3.31) |
| `android/app/CMakeLists.txt` | builds SDL3 from source and every file in `sim/Makefile`'s `APP_SRCS` |
| `android/app/src/main/java/org/libsdl/app/` | SDL3 3.4.22's Java glue (must match the SDL3 source) |
| `scripts/fetch_sdl3.sh` | fetches the SDL3 source into `third_party/SDL3` |

`sim/main.c` has five small `#ifdef __ANDROID__` changes: the model on at start,
a scale that fills the screen, a save when the app goes to the background, no
long frame after a pause, and quick taps kept (a finger down and up again between
two of the loop's looks at the mouse is held for one look, so the tap still counts).
`android_main.c` starts the sim with `--fullscreen`, which is what makes SDL hide
the status and navigation bars.

For an emulator or a Chromebook, build x86_64 too: `./gradlew assembleRelease -PptAbis=arm64-v8a,armeabi-v7a,x86_64`.
(Tested on an Android 14 x86_64 emulator running the arm64 build through its ARM translation:
setup, taps, drags, feeding, and the save across a background and a force stop.)

On the phone the app keeps everything in its private storage:
`files/.cache/pocket-tank/` holds the saves, and `files/pocket-tank.log` holds
what the sim prints.

## Build

Needs JDK 17 and an Android SDK with NDK 27.3.13750724 and CMake 3.31.6.

```sh
apktank/scripts/fetch_sdl3.sh
cd apktank/android
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleRelease
# -> app/build/outputs/apk/release/app-release.apk
```

With no `android/keystore.properties` the release APK is signed with the debug
key, so it installs as is. To sign with your own key, add a `keystore.properties` file with
`storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
