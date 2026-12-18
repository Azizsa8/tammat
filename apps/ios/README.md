# Tammat iPhone app

Native SwiftUI. Built and installed with [xtool](https://github.com/xtool-org/xtool).

## Layout
- `Sources/TammatCore` — domain rules (case lifecycle, truth levels, evidence manifest). No UI.
- `Sources/Tammat` — the SwiftUI app.
- `Tests/TammatCoreTests` — tests for the domain rules.

## Run on your iPhone from Windows (one-time setup)
1. In WSL Ubuntu: install the Swift 6.4 toolchain from swift.org and `sudo apt-get install usbmuxd`.
2. Install `usbipd-win` on Windows to pass the iPhone's USB through to WSL.
3. Download `Xcode.xip` from developer.apple.com/download (needs your Apple ID in a browser).
4. Download the xtool AppImage from its GitHub releases, rename it `xtool`, put it on PATH.
5. Run `xtool setup`, choose API Key (needs a paid Apple Developer account), point it at `Xcode.xip`.
6. Plug in the iPhone, tap Trust, then in this folder run `xtool dev`.
7. On the iPhone: Settings > General > VPN & Device Management > trust the developer.

## Tests
`swift test` (macOS or Linux). CI runs this on every push.

## App Store
xtool covers development installs. Release builds and TestFlight upload run on the macOS CI runner.
