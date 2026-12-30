# Open300

An open source scientific calculator for Android, modelled on the Casio fx-300SA: the same key
layout and way of working, without the statistics modes.

<img src="docs/screenshot.png" width="280" alt="Open300 showing 2×√(2×ln 2) and its answer, 2.354820045">

Open300 is an independent project. It is not affiliated with or endorsed by Casio, and uses no
Casio code, artwork or branding.

## Installing it

Download the APK from the [latest release](https://github.com/bungernut/open300_calc/releases/latest)
on your phone and open it. Android will ask you to allow installs from your browser the first time.
Needs Android 8 or later. Open300 has no ads and asks for no permissions, not even internet access.

## Using it

Functions go in the order you would write them: `sin 30 =`, `√ 16 =`, `2 xʸ 10 =`. Keys that act
on the number already there come after it: `5 x²`, `4 1/x`, `5 SHIFT x!`.

If a number is already showing, a function acts on it at once: `30 sin` shows 0.5, and so does
`30 = sin`. That finishes the function, so a number keyed in next is a new one. Press `AC` first to start
a new `sin 30` after an answer.

| Keys | What they do |
| --- | --- |
| `HIST` | Look back at past calculations. Tap one to reuse its answer |
| `SHIFT` `RND` | Round the number itself to what is shown under FIX or SCI |
| `STO` / `RCL` then A–F or M | Store / recall a memory |
| `SHIFT` `AC` | Clear all memories |
| `a b/c` after `=` | Switch between fraction and decimal |
| `° ’ ”` after `=` | Switch between decimal and degrees, minutes, seconds |
| `►` | Delete the last digit |

### Left out on purpose

- Statistics and regression, and with them the COMP / SD / LR page that `MODE` started with
- The solar panel
- Rectangular/polar conversion (`R→P`, `P→R`) and `X↔Y`

### Added

- A second line on the LCD, as on the TI-30X IIS, shows the calculation as you key it in and keeps
  it there after `=`. Swipe a long one to see its start
- `HIST`, in place of `MODE`, opens a history of calculations
- The ☰ menu, which has what `MODE` did (DEG, RAD, GRA and NORM, FIX, SCI), and options to keep the
  screen on and lock rotation
- `STO` and `RCL` list the memories on the LCD
- Memories, settings and history are kept when the app closes

## Building

Open the folder in Android Studio, or with the Android SDK (platform 37) and a JDK installed:

    ./gradlew :app:testDebugUnitTest    # tests
    ./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk

To make a release, build it and then sign it with your own key. The script asks for the password:

    ./gradlew :app:assembleRelease      # shrunk, but not signed yet
    tools/sign-release.ps1              # dist/open300-<version>.apk

On Windows, keep the project in a folder with a short path; Android builds fail on very long ones.

## Finding your way around

- `engine/`: the calculator, in plain Kotlin with no Android code. `Calculator.press(key)` takes a
  key and `Calculator.display()` says what to show.
- `ui/`: the face, in Jetpack Compose. `Keys.kt` holds every key's position, labels and colours.

If something differs from a real fx-300SA, please open an issue with the exact keys pressed and what
each one shows. `CalculatorTest` takes key sequences in nearly that form.

## License

[MIT](LICENSE)
