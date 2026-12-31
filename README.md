# chameleon-land

Run the ARM64 userspace from a MustardOS SD card image on an Android handheld. This independent preview supports **RG35XX-H, Supernova Full R2, 2612**.

![Supernova running on an Android handheld](docs/supernova.png)

## First boot

1. Install [the preview APK](https://github.com/xXJSONDeruloXx/chameleon-land/releases). Use an ARM64 device with at least 8.2 GB free in addition to your download.
2. Download [MustardOS_Anbernic-RG35XX-H_2612_979c89724.img.xz](https://github.com/MustardOS/release/releases/download/2612_SUPERNOVA_FULL_R2/MustardOS_Anbernic-RG35XX-H_2612_979c89724.img.xz) from [MustardOS](https://github.com/MustardOS/release/releases/tag/2612_SUPERNOVA_FULL_R2). Keep it compressed.
3. Choose **Select image**. Keep the app open while it verifies the file, extracts ROOTFS and prepares the writable card. The original stays untouched. Subsequent launches use the installed instance.
4. Allow notifications for session controls. D-pad or left stick navigates, A selects, B returns, and Android Back sends Function. Swipe to move, tap to select, tap the left edge to go back, or hold for host controls. L1 + R1 also opens host controls.

**Only install trusted software.** Ports run native code with the app's access to its files and network. PRoot provides path translation and is not a security boundary. The app does not request root. Uninstalling or clearing app data removes the installed card and saves.

## Playing something

- Hold the screen and import a Game Boy or Game Boy Color ROM. Find it under Explore. For a free test, run `python spark.py` to build the included original homebrew source, then transfer `out/Spark Garden.gb`. Move with the D-pad to collect stars.
- Open Applications → PortMaster, let the catalogue sync, open Ready to Run Ports, and choose 2048. Exit PortMaster and launch it from Explore → Ports. Press Start. Back opens the RetroArch quick menu. To return, use B at the quick menu and choose Quit. ZIP import queues a trusted package in PortMaster's autoinstall folder. The live catalogue is the tested installation path.
- Pickles quicksave and quickload use muOS's control pipe. Close the Pickles menu before using them. Live suspend stops the guest process group. Android can reclaim background processes, so save before leaving.

| Applications | PortMaster | RetroArch |
|---|---|---|
| ![Actual applications list](docs/applications.png) | ![PortMaster menu](docs/portmaster.png) | ![RetroArch menu](docs/retroarch.png) |

## What runs

Android supplies the kernel. The loader checks the compressed image SHA-256, reads its GPT and extracts partition 5 from ext4 into private storage. It provisions the bundled init and PortMaster archives and links shared directories. Android starts the card's shell and `/opt/muos/script/mux/frontend.sh` through [PRoot](https://github.com/termux/proot). ARM64 instructions run directly on the CPU. The bootloader, board kernel and privileged hardware init do not run.

The card supplies muxfrontend, Pickles, RetroArch, the cores, PortMaster and launch scripts. The host skips the board audio-ready wait, invokes muOS's own assignment and controller setup scripts, selects the image's software-capable SDL2 build and configures RetroArch's SDL drivers. A guest-only preload and SDL2 dynamic API bridge pass pixels and input between Linux and Android. The host also routes supported stereo streams to AudioTrack. No firmware, game downloads, BIOS or keys are packaged.

## Tested scope

On a Pocket FIT Elite running Android 16, the image picker completed installation, Back opened muOS help and Applications opened the native list. Spark Garden ran via the card's Gambatte core and Pickles. Moving after quicksave and quickloading reproduced the saved screenshot byte for byte. Live suspend and resume preserved the running game. PortMaster downloaded its catalogue and [installed 2048](docs/install.png). Its own shell script launched [RetroArch 1.22.2](docs/quick-menu.png) with the downloaded ARM64 core. Movement, scoring, exit and relaunch worked.

The standalone importer was compared against a separate debugfs extraction. Of 21,919 regular files, only the planned audio_ready setting changed at import. Runtime configuration and saves change on boot.

This is a single-image preview. Board telemetry, hardware brightness, Bluetooth, system updates and power operations are unsupported. Battery can show 0%. OpenGL ports, ARM32 software, other cores and hardware, ZIP autoinstall and audio fidelity are unverified. The optional OpenGL splash fails on the software backend. Use the host menu to exit. No affiliation with MustardOS, PortMaster, RetroArch or the device vendors.

## Build

Use PowerShell 7 on Windows, JDK 25, Android platform 35, build tools 36.0.0 and NDK 27.3.13750724 under ANDROID_HOME. Install WSL Ubuntu with git, curl, patch, make, build-essential, gcc-aarch64-linux-gnu and the same Linux NDK under ~/android-sdk/ndk or set NDK in WSL.

Run `./build.ps1`. First build fetches the [DroidDeck PRoot build scripts](https://github.com/Droid-Deck/DroidDeck/tree/eabcfc7b74e34b364050c6449a3e233d9eb1b774/tools/proot) and verified upstream sources. To use the release source supplement, extract it into out/sources before building. The APK is signed with your local key under %LOCALAPPDATA%/ChameleonLandSigning. Keep this private. The optional -Debuggable flag is for local run-as tests.

To test extraction on Linux after building, use a new empty output directory on a filesystem that supports symlinks.

```sh
mkdir -p out/check
javac --release 11 -cp out/xz.jar -d out/check Card.java Check.java
java -cp out/check:out/xz.jar io.github.jsonderulo.chameleonland.Check /path/to/card.img.xz out/check
```

Host source is GPL-3.0. Third-party works retain their own terms, including [XZ for Java](https://tukaani.org/xz/java.html), PRoot, talloc and DroidDeck's patches. See the release supplement for corresponding dependency sources.
