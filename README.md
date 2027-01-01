# chameleon-land

Build a shelf of virtual handhelds on ARM64 Android. Choose a supported firmware image or archive, add a games card and run the firmware's own programs. Switch between system cards from the workbench. Android provides the kernel. The app runs selected ARM programs natively and adapts the hardware interfaces they use.

| Workbench | Model picker |
|---|---|
| ![RG35XX-H with Batocera and SD2](docs/photo-handheld.png) | ![Anbernic and Miyoo presets](docs/photo-catalogue.png) |

Start with **Choose a model** or open **Firmware → Choose a handheld → All models**. Anbernic and Miyoo appear first. **Custom build** lets you make several handhelds with the same board. Name each one, choose a shell and finish, then set the display bounds and controls. The chip and compatible firmware come from the selected board. Display bounds change the guest viewport and custom shell preview. They do not change the resolution the image renders internally.

On taller screens, select a handheld or system card directly from the workbench. Green marks the active device and cards. Compare the [phone layout](docs/photo-phone.png) and [tablet layout](docs/photo-tablet.png). Compact handhelds keep the original tabs.

The workbench downloads model photos over HTTPS from [Retrosizer](https://retrosizer.com/) and [Retro Catalog](https://retrocatalog.com/) and caches them locally. The photo hosts receive requests for public model images. These requests include no custom names, ROM paths or card data. The RG35XX 2024 uses the RG35XX family photo. A card icon stands in for generic RK3566 hardware or an unavailable photo. The finish colors the backdrop for photos and the shell for custom shapes. Photos remain the property of their respective owners.

Tap the handheld name to switch builds. Tap its picture to edit it. Each build remembers the last SD1 you inserted, including across app restarts. **Swap system** filters by compatible hardware. If another handheld has the card, confirm the move to eject it there. You can also flash a new system from that menu. Removing a handheld clears its settings and leaves its cards under **Cards**.

Insert SD2 before flashing to give new cards a default library. A system card with its own SD2 choice keeps that choice. When upgrading from earlier previews, standalone system cards get their own handheld with their previous control and display settings.

| Firmware | Source to select | Tested on Pocket FIT Elite unless marked Nova or Thor |
|---|---|---|
| muOS | [Supernova 2612 Full R2](https://github.com/MustardOS/release/releases/tag/2612_SUPERNOVA_FULL_R2) compressed SD image | RG35XX-H and RG35XX-SP. Thor · GBA input and menu checked on the [other eight H700 images](docs/testing-12.md). |
| MinUI | [20251127-1 base ZIP](https://github.com/shauninman/MinUI/releases/tag/v20251127-1) | TrimUI Smart Pro, Miyoo Flip (my355) and Powkiddy RGB30. ARM64 menus, Minarch and Gambatte |
| NextUI | [6.15.0 base ZIP](https://github.com/LoveRetro/NextUI/releases/tag/v6.15.0) | H700 RG35XX-H menu, Minarch and Gambatte with raw core video |
| spruceOS | [4.7.0 full 7z](https://github.com/spruceUI/spruceOS/releases/tag/v4.7.0) | Miyoo Flip PyUI, launcher, RetroArch and Gambatte |
| ROCKNIX | [RK3566 Generic 20261201 .img.gz](https://github.com/ROCKNIX/distribution/releases/tag/20261202) | EmulationStation, Art Book Next theme, RetroArch and Gambatte |
| MinUI | [20251127-1 base ZIP](https://github.com/shauninman/MinUI/releases/tag/v20251127-1) | Nova · Miyoo A30 (my282), ARM32 MinUI, Minarch and Gambatte |
| Allium | [1.0.2 ARMv7 ZIP](https://github.com/goweiwen/Allium/releases/tag/v1.0.2) | Nova · Miyoo Mini, Allium launcher, RetroArch and Gambatte |
| Onion | [4.3.1-1 release ZIP](https://github.com/OnionUI/Onion/releases/tag/v4.3.1-1) | Nova · Miyoo Mini, GameSwitcher, RetroArch and Gambatte. MainUI unavailable |
| KNULLI | [Gladiator II RG35XX-H](https://github.com/knulli-cfw/distribution/releases/tag/20250813) | Nova · EmulationStation, RetroArch and Gambatte |
| ArkOS | [RGB30 v2.0 02092025](https://github.com/christianhaitian/arkos/wiki) | Thor · EmulationStation, RetroArch and Gambatte |
| Batocera | [44 RG35XX-H 20261116](https://batocera.org/download) | Nova · EmulationStation, RetroArch and Gambatte |

**Start with any supported firmware.** Choose its target and flash it straight onto an empty shelf. The app can reuse compatible Linux files already present. If any are missing, a prompt lists the extra downloads before you start, including when importing a local file.

* The installer can extract the Linux tools from the official Supernova image (883 MB download, about 381 MiB retained).
* ARM32 targets, ArkOS, Batocera and KNULLI can also extract Linux libraries from the official ROCKNIX image (1.46 GB download).
* These are verified upstream downloads. The installer creates only the requested system card. Use **Cards → Linux runtime cache** to remove the cached files after flashing. Each newly flashed card keeps its own files. A later import may need the downloads again.

The ZIP releases are SD file sets. Each uses the selected platform's original launch script and executables on the Android kernel. Allow 1.3 GB free per ZIP installation. Only the listed release files pass verification. **Firmware** also links to upstream projects and setup guides. Those listings include devices with no runtime support here.

![Supernova running on an Android handheld](docs/supernova.png)

## First boot

1. Install [the preview APK](https://github.com/xXJSONDeruloXx/chameleon-land/releases). Use an ARM64 device with at least 8.2 GB free in addition to your download.
2. Choose **Firmware → Choose firmware → muOS → RG35XX-H → Flash online**. If you have the [original compressed image](https://github.com/MustardOS/release/releases/tag/2612_SUPERNOVA_FULL_R2), use **Choose file** instead.
3. Keep the app open while it verifies the image, extracts ROOTFS and prepares the writable card. The original stays untouched. Select **Power on**. A v0.1 installation becomes the first card automatically.
4. Allow notifications for session controls. D-pad or left stick navigates, A selects, B returns, and Android Back sends Function. Swipe to move, tap to select, tap the left edge to go back, or hold for host controls. L1 + R1 also opens host controls.

**Only install trusted software.** Ports run native code with the app's access to its files and network. PRoot provides path translation and is not a security boundary. The app does not request root. Uninstalling or clearing app data removes the installed card and saves.

Online flashing streams the release directly into the installer. Cancel discards the new card when the installer reaches a cancellation point. Interrupted downloads start over. The upstream links in **Firmware** follow new releases, while the installer verifies a specific compressed file for each device. If a host changes or removes a file, use a local copy of the listed version. KNULLI needs manual multipart extraction.

## Miyoo A30 and Mini

Use an ARM64 Android device with native 32-bit ARM support. Choose **Cards → Flash image** and select **MinUI → Miyoo A30** or **Allium**. Allow 1.3 GB free for A30 or 2.2 GB for Allium. Attach a games card with a Game Boy ROM and turn the device on.

| A30 Minarch | Allium launcher | Allium RetroArch |
|---|---|---|
| ![Minarch save menu](docs/a30-menu.png) | ![Original Allium launcher](docs/allium.png) | ![Allium save menu](docs/allium-menu.png) |

On a Retroid Pocket Nova running Android 13, both profiles loaded Spark Garden from the same SD2. In each program, Back opened the menu. Saving, moving and loading restored a byte-identical frame. Each program uses its own state format and folders. Allium uses its original launcher and core script. The host supplies a rotated framebuffer, software blits, audio and Linux input events. Back sends the Start + Select shortcut inside this RetroArch build. The stock power daemon, overclock controls and board services are outside this profile.

### Onion GameSwitcher

With the same prerequisites as Allium, choose **Cards → Flash image → Onion** and allow 2.2 GB free. Insert a games card or add a ROM when prompted. The app extracts GameSwitcher, Silky by DiMo, emulator scripts, RetroArch and selected cores from Onion’s ZIP and its nested installer packages. Onion supports [starting in GameSwitcher](https://github.com/OnionUI/Onion/blob/v4.3.1-1/static/build/.tmp_update/runtime.sh#L130). Stock MainUI and board services are unavailable.

| GameSwitcher on Nova | Onion RetroArch |
|---|---|
| ![GameSwitcher with a gameplay preview](docs/onion.png) | ![Onion quick menu](docs/onion-menu.png) |

The host builds GameSwitcher’s recent list from up to 100 compatible files on the mounted card. Previous selections come first. Power on again after importing. Left and Right change games, A launches the selected game and B returns to the workbench. Removing a history entry leaves the ROM on disk and it can appear again at the next start.

In a game, Back captures a preview and opens RetroArch. Use **Save States** for manual slots. B then **Quit RetroArch** returns to GameSwitcher and lets RetroArch auto-save. Exiting directly to the workbench stops the session immediately. Shared data lives in `States/Onion/CurrentProfile`. The ARM32 display and input adapter also connects Android battery status and audio. Menu audio is disabled.

On Nova, GameSwitcher, the GB launch script, RetroArch and Gambatte matched the original archive by SHA-256. Two differently named copies of Spark Garden kept independent previews and automatic saves. Moving after a manual save changed the screen and reloading restored the original PNG byte for byte. Deleting the first test system card preserved the shared data. A backup and restore matched the SHA-256 manifest of all 149 files on the games card. Additional console checks appear in the [test matrix](docs/testing-12.md).

## ArkOS on Powkiddy RGB30

Choose **Cards → Flash a system card → ArkOS**. Use `ArkOS_RGB30_v2.0_02092025.img.xz` and allow 1.6 GB free. Insert SD2 with a Game Boy ROM before powering on. Press A to open Game Boy, A to launch and Back to open RetroArch. Shared states live under `States/ArkOS`.

On AYN Thor, the original EmulationStation showed the Sagabox theme and found the same Spark Garden ROM used on Supernova. The image’s RetroArch loaded Gambatte. A move changed the screen and loading slot 0 restored a byte-identical screenshot. The host supplies ROCKNIX software graphics and a launch script. A compatibility library selects EmulationStation’s own executable path fallback under PRoot. Board settings, system updates, other launch scripts and the full emulator selection are unavailable.

## Batocera 44 on RG35XX-H

Choose **Cards → Flash a system card → Batocera** and allow 4 GB free. Use **Flash online** or select `batocera-h700-anbernic-rg35xx-h-44-20261116.img.gz`. Insert a games card with a Game Boy ROM and power on. The host connects the original Carbon menu to the image's RetroArch and six cores. Shared states live under `States/Batocera`. The same graphics and hardware limits as KNULLI apply.

| ArkOS on AYN Thor | Batocera on Retroid Pocket Nova |
|---|---|
| ![ArkOS game list](docs/arkos.png) | ![Batocera Carbon](docs/batocera.png) |

The Nova flashed Batocera online. The Thor imported ArkOS from local storage twice. On both devices, the signed 0.9.0 APK loaded an earlier SD2 state from the respective firmware through Back → Save States → Load State. The screenshots matched the saved frames byte for byte, including after switching to a fresh ArkOS card on the Thor.

## KNULLI on RG35XX-H

Download all three RG35XX-H Gladiator II archive parts to one folder and extract the first part with 7-Zip. Select the resulting `.img.gz` in **Cards → Flash image → KNULLI** with 4 GB free. Attach a games card before powering on.

![KNULLI EmulationStation on Pocket Nova](docs/knulli.png)

The host extracts the image's EmulationStation, theme, RetroArch and selected cores. It uses the ROCKNIX loader and either the Adreno renderer or Mesa software rendering in place of the board’s Mali stack. A launch script connects EmulationStation to the included RetroArch. The full Batocera configuration generator and hardware services are unavailable. The software renderer can make transitions slow.

## Trying ROCKNIX

1. Choose **Cards → Flash a system card → ROCKNIX** and download the original RK3566 Generic image. Allow 3.2 GB free after downloading.
2. Choose the compressed image. The importer verifies the release checksum, reads the FAT partition and extracts selected programs, libraries, cores and theme files from SYSTEM. The installed card took about 700 MB on Pocket FIT Elite.
3. Attach a games card or power on and add a Game Boy ROM. Press A to open Game Boy and A again to play. Back opens the RetroArch quick menu. Shared saves and states live in `States/ROCKNIX`.

![ROCKNIX EmulationStation rendering Art Book Next on Pocket FIT Elite](docs/rocknix.png)

This profile runs the image’s ARM64 EmulationStation at 640 × 480 with optional Adreno acceleration and a Mesa software fallback. A launch script bridges EmulationStation to the image's RetroArch and selected cores in place of the systemd-dependent runemu.sh path. Hardware settings, board services, updates, other emulators and custom core choices are unsupported. See the [console tests](docs/testing-12.md).

## Trying spruceOS

1. Open **Firmware → Choose a handheld → Miyoo Flip → Flash a system card → spruceOS**. Download the full `spruceV4.7.0.7z` archive. Keep 4.1 GB free after downloading it.
2. Choose the 7z file. The importer checks its SHA-256 and uses the installed Linux 7-Zip tool to extract the Flip runtime, PyUI, themes, scripts, RetroArch and a selection of emulator folders and ARM64 cores. Installation uses about 1.1 GB after removing the temporary copy.
3. Insert your games card with **Games + saves**. Open **Games → GB** in PyUI. Android Back opens RetroArch's RGUI Quick Menu in Game Boy gameplay. Use **Save State** or **Load State**, or press B and choose **Quit RetroArch** to return to PyUI.

| PyUI | Shared library | RetroArch |
|---|---|---|
| ![spruceOS home](docs/spruce.png) | ![Game list and recent frame](docs/spruce-rom.png) | ![Quick Menu](docs/spruce-quick.png) |

The adapter starts `spruce/scripts/principal.sh` with the Flip profile. Its own launcher runs Python 3.10 and PyUI. PyUI reads a virtual Linux input device. Its standard launch script runs `ra64.universal`. The host selects SDL and RGUI and disables the stock in-game overlay at setup. On compatible Adreno hosts, PyUI and RetroArch can both use [accelerated disk suspend](docs/testing-14.md#spruceos-on-miyoo-flip). Game saves and states go under `States/spruceOS` when shared. Settings stay on SD1. This is a selective installation. Other apps, firmware flashing, board services, updates, and the complete core catalogue are outside this profile. [GB](docs/spruce-game.png), GBA, SNES and NES have been exercised. Reflash to a new card to install the expanded core selection and PortMaster files. Back up your existing saves first. PortMaster on spruceOS remains unverified.

## On the workbench

| Choose a handheld | Miyoo Flip | Loading a Flip state on RGB30 |
|---|---|---|
| ![Device presets](docs/handhelds.png) | ![Flip setup](docs/flip.png) | ![State preview](docs/rgb30-load.png) |

- Select the handheld name to change its shell, finish, name, display bounds and orientation. The target image fixes the chipset and guest resolution. The display bounds fit the original picture inside a custom aspect ratio. A locked landscape handheld can show a narrow portrait layout.
- Choose **Controls** to show a multi-touch pad, resize it, set opacity or swap A and B. Tap **⋯** for session actions. **F** sends Function.
- Open **Controls → Arrange buttons**, drag any button, then tap empty space and select **Save and show controls**. Overlapping drops snap back. Portrait and landscape have independent positions. Reset the current orientation inside the editor or reset both from Controls. Button size is capped to keep customized layouts on screen and avoid overlaps.
- Open **Cards** to flash a new system or create a reusable games card. SD1 holds a private system and library. Inserting SD2 redirects game imports. Eject it to see the original library again. Each system remembers its selection. PortMaster installations stay with muOS on SD1.
- Choose **Games only** or **Games + saves** when inserting SD2. Only share saves between compatible cores. The muOS and MinUI-style trees use different save formats and locations. A shared game file does not convert states.
- Choose **Cards → your games card → Add ROMs** to select multiple files. Existing filenames are skipped. Import routes GB, GBC, GBA, NES, SFC, SMC, MD, GEN and PlayStation CHD or PBP files to system folders. See [test coverage](docs/testing-12.md) for each system. Supply any required BIOS separately. ZIP files selected inside muOS are treated as trusted PortMaster packages.
- Select a card to measure, rename, eject, back up or delete it. Back up both cards separately. ZIPs can include personal settings, ROMs and saves. Keep them private. **Restore games and saves from ZIP** creates a new games card. It restores recognized game and save directories only. Reflash the firmware separately. The ZIP is not a snapshot of running processes.

| MinUI | NextUI | Touch controls |
|---|---|---|
| ![Minarch on TrimUI](docs/minui-menu.png) | ![H700 NextUI](docs/nextui-menu.png) | ![Spark Garden on NextUI](docs/touch.png) |

## Playing something

- Hold the screen and import a Game Boy or Game Boy Color ROM. Find it under Explore. For a free test, run `python spark.py` to build the included original homebrew source, then transfer `out/Spark Garden.gb`. Move with the D-pad to collect stars.
- Open Applications → PortMaster, let the catalogue sync, open Ready to Run Ports, and choose 2048. Exit PortMaster and launch it from Explore → Ports. Press Start. Back opens the RetroArch quick menu. To return, use B at the quick menu and choose Quit. ZIP import queues a trusted package in PortMaster's autoinstall folder. Both the live catalogue and [ZIP autoinstall with disk resume](docs/testing-14.md#portmaster-on-supernova) have been exercised with 2048. [Cave Story and Dinothawr](docs/testing-15.md#portmaster-on-muos) also passed ZIP autoinstall, gameplay input and accelerated disk resume.
- Pickles quicksave and quickload use muOS's control pipe. Close the Pickles menu before using them. Live suspend stops the guest process group. Android can reclaim background processes, so save before leaving.

| Applications | PortMaster | RetroArch |
|---|---|---|
| ![Actual applications list](docs/applications.png) | ![PortMaster menu](docs/portmaster.png) | ![RetroArch menu](docs/retroarch.png) |

## What runs

Android supplies the kernel. The loader checks the compressed image SHA-256, reads its GPT and extracts partition 5 from ext4 into private storage. It provisions the bundled init and PortMaster archives and links shared directories. Android starts the card's shell and `/opt/muos/script/mux/frontend.sh` through [PRoot](https://github.com/termux/proot). ARM64 instructions run directly on the CPU. The bootloader, board kernel and privileged hardware init do not run.

The card supplies muxfrontend, Pickles, RetroArch, the cores, PortMaster and launch scripts. The host skips the board audio-ready wait, invokes muOS's own assignment and controller setup scripts, selects the image's software-capable SDL2 build and configures RetroArch's SDL drivers. A guest-only preload and SDL2 dynamic API bridge pass pixels and input between Linux and Android. The host also routes supported stereo streams to AudioTrack. No firmware, game downloads, BIOS or keys are packaged.

## Graphics and suspend

Tap the handheld picture to change **Adreno acceleration**. Auto probes a real offscreen EGL context using [DroidDeck's Mesa sources](https://github.com/Droid-Deck/Drivers-CI/releases/tag/DD-Turnip-v1.8.0), Turnip and Zink on compatible Qualcomm devices. The probe requires a successful draw and pixel check. Turn acceleration off for software rendering if an image fails after the probe. See [ARM32 accelerated checkpoints](docs/testing-14.md), [ARM64 accelerated checkpoints](docs/testing-13.md) and [earlier renderer and input results](docs/testing-12.md). Guest SDL and GLES frames still pass through CPU readback. A hardware renderer does not change a software emulator core into a GPU core.

**Pause in memory** stops the running process group. Android may reclaim it. For a disk checkpoint, enable **Disk suspend (beta)** on the handheld before powering on. Check the [ARM32](docs/testing-14.md) and [ARM64](docs/testing-13.md) results before enabling it. Hold the screen or press L1 + R1 and choose **Suspend to disk and exit**. There is also a **Save & exit** notification action. Power on that card and choose **Resume** with the same SD2, save settings and acceleration setting. Resume keeps the slot until you replace it or choose **Discard and boot**. New accelerated checkpoints wait for GPU reconstruction before showing the saved image. If graphics fail to resume, the checkpoint stays available for another attempt.

[Reboot tests across ten firmware families](docs/testing-15.md) cover in-game checkpoints with Adreno acceleration. Make a fresh checkpoint after upgrading to 0.15 for the timer fixes.

Disk mode selects a matching 4 KiB or 16 KiB ARM64 checkpoint runtime. The 16 KiB path is experimental and has only passed build and alignment checks. Imported binaries must support the host page size. ARM32 disk mode requires 4 KiB pages. On supported Adreno devices, leave acceleration on **Auto**. The controls panel reports the guest renderer. A successful probe alone does not guarantee a GPU renderer in every program.

New sessions wrap the firmware launcher and its tracked descendants. [DMTCP](https://github.com/dmtcp/dmtcp/tree/5163a3d15e75b63341eba2e613434f455364ce8a) saves their memory and threads together. A patched [DroidDeck Vulkan shim](https://github.com/Droid-Deck/DroidDeck/tree/6f77218de3b4ce67a74b8811eddc90b915aa0500/tools/snapshot/vkshim) records Vulkan resources, releases the driver before checkpointing and rebuilds GPU objects on resume. The host uses an offscreen build of SDL 3.4.22 for accelerated Supernova programs.

This is a userspace checkpoint. Android, the kernel, external connections, untracked helpers and SD contents remain outside it. Arbitrary ports and background services are unverified. Loading an old session can overwrite newer game saves. Save normally too. Keep 512 MB or more free. Checkpoints may contain personal data, stay in private app storage and are excluded from games-card backups. Treat them as specific to this app build and device. Removing SD1 deletes its checkpoint.

## Tested scope

The Retroid Pocket Nova retained separate [portrait](docs/arrange-portrait.png) and [landscape](docs/arrange-landscape.png) controls when rotating the workbench. Switching between Miyoo Flip and RG35XX-H preserved the moved buttons. The Retroid Pocket Duo opened the device picker and selected RG35XX-SP with injected D-pad key events. On Pocket FIT Elite a relocated A button opened the ROCKNIX game list.

The [Flip](docs/my355.png) and [RGB30](docs/rgb30.png) versions of MinUI loaded a shared Gambatte slot in both directions, including the preview. A second games-card backup and restore verified that the slot, metadata and screenshot survived. The Flip uses SDL keyboard events. The RGB30 reads Linux input events from an app-local adapter. Its binaries declare a Rockchip RGA dependency without importing RGA functions. The adapter occupies that library slot and SDL performs the drawing. Both use a timed callback to deliver legacy SDL stereo samples. No Rockchip CPU or graphics chip is emulated.

The ARM64-only Pocket FIT Elite cannot run the A30, Allium or Onion profiles. The Flip profile is for the RK3566 model. MinUI on Miyoo Mini remains unverified. In an isolated Nova test, Onion 4.3.1-1’s MainUI exited after repeated I²C errors.

On a Pocket FIT Elite running Android 16, the image picker completed installation, Back opened muOS help and Applications opened the native list. Spark Garden ran via the card's Gambatte core and Pickles. Moving after quicksave and quickloading reproduced the saved screenshot byte for byte. Live suspend and resume preserved the running game. PortMaster downloaded its catalogue and [installed 2048](docs/install.png). Its own shell script launched [RetroArch 1.22.2](docs/quick-menu.png) with the downloaded ARM64 core. Movement, scoring, exit and relaunch worked.

The standalone importer was compared against a separate debugfs extraction. Of 21,919 regular files, only the planned audio_ready setting changed at import. Runtime configuration and saves change on boot.

The same SD2 carried Spark Garden and a Pickles quicksave from the SP to the H. A ZIP round trip preserved the complete games card's sorted SHA-256 manifest. Deleting the restored copy left the original manifest unchanged. MinUI and NextUI opened the shared ROM in their own Minarch with Gambatte. Directional input, the native menu and Quit worked. The portrait fallback and touch buttons were exercised on a landscape handheld.

On the Nova, all 15 cached photos matched separate downloads by SHA-256. The 0.11.0 release ran on Android virtual displays at 1080 × 2340, 1600 × 2560 and 2560 × 1600. Selecting the Miyoo Mini from the tablet shelf restored its Onion and games cards. The game then launched on the physical handheld. Physical phone and tablet testing remains open.

NextUI uses guest GLES on the accelerated path. With software graphics the H700 adapter displays Minarch’s uploaded RGBA frames directly and skips shader passes. Hardware mixer controls are unavailable. Handheld programs run as native ARM binaries. ROMs use the firmware’s emulators.

muOS reads Android battery status. Other board telemetry, hardware brightness, Bluetooth, system updates and power operations are unsupported. OpenGL ports, other cores and hardware, ZIP autoinstall and audio fidelity are unverified. The optional OpenGL splash fails on the software backend. Use the host menu to exit. No affiliation with the projects or device vendors.

## Build

For a Linux host check of the Mini adapter, run `gcc -O2 tests/mini.c -ldl -o /tmp/chameleon-mini-test && /tmp/chameleon-mini-test`. It covers framebuffer rotation and scaling, memory bounds, Back and stereo sample conversion. The Android build runs `armhf.sh` with the Linux NDK and checksum-pinned Ubuntu cross headers. The 32-bit PRoot loader uses the same source revision as the 64-bit loader.

For the Mini GLES comparison on a Linux host with Mesa, EGL and GLES3 development headers, run

```sh
gcc -O2 tests/mini_gl.c mini_gl.c -ldl -lEGL -lGLESv2 -o /tmp/mini-gl-test
EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=1 /tmp/mini-gl-test
```

### ROCKNIX disk reader host test

The Android importer's disk reader can also extract the SquashFS SYSTEM payload on the host. Use a fresh output path.

```sh
mkdir -p out/rocktest
javac --release 11 -d out/rocktest RockDisk.java CheckRock.java
java -cp out/rocktest io.github.jsonderulo.chameleonland.CheckRock /path/to/ROCKNIX-RK3566.aarch64-20261201-Generic.img.gz out/rocktest/SYSTEM
unsquashfs -s out/rocktest/SYSTEM
```

### KNULLI disk reader host test

Download all three RG35XX-H 7z volumes from [Gladiator II](https://github.com/knulli-cfw/distribution/releases/tag/20250813). Extract the first volume with 7-Zip alongside the others to get the compressed SD image. After compiling CheckRock as above, run

```sh
java -cp out/rocktest io.github.jsonderulo.chameleonland.CheckRock knulli-h700-rg35xx-h-gladiator-ii-20250813.img.gz out/rocktest/BATOCERA knulli
unsquashfs -s out/rocktest/BATOCERA
```

The reader verifies the original image hash, selects GPT partition 3 and follows the FAT directory to `boot/batocera`. The extracted SquashFS payload measured 2,111,131,648 bytes with SHA-256 `a9e059e06bdf37dbc6b364bfc8ac5489092b2fd86dc85a832d25ef626dc17873`. Its EmulationStation and RetroArch binaries are ARM64.

The reader checks the GPT, FAT32 geometry, contiguous file chain, SquashFS magic and release SHA-256. The test extraction was 1,443,495,936 bytes. Its MD5 matched the card's SYSTEM.MD5 (`eafac6ded2784ce9f6c4152d7d28e577`). A truncated download left no partial payload and a pre-existing output was refused.

### Batocera and ArkOS image checks

After building, run these commands from the repository root on Linux. Use fresh output paths. The negative tests exercise truncated data, a wrong profile and a modified gzip timestamp that leaves the decompressed data intact.

```sh
mkdir -p out/check
javac --release 11 -cp out/xz.jar -d out/check Card.java RockDisk.java ArkDisk.java CheckArk.java CheckRock.java CheckImages.java
check() { java -cp out/check:out/xz.jar io.github.jsonderulo.chameleonland."$@"; }
check CheckImages /path/to/batocera.img.gz
check CheckRock /path/to/batocera.img.gz out/check/BATOCERA batocera
check CheckArk install /path/to/ark.img.xz out/check/ark
xz -dc /path/to/ark.img.xz | dd bs=1M iflag=fullblock skip=116 count=7424 of=out/check/ark.ext4
check CheckArk index out/check/ark.ext4 out/check/ark.idx
cmp ark.idx out/check/ark.idx
check CheckArk extract out/check/ark.ext4 out/check/plain
diff -qr --no-dereference out/check/plain out/check/ark/root
```

Batocera 44 stores the system and cores in separate SquashFS files. The extracted SHA-256 values were `961301bffe8e78917099cbfb199cce2630b99b6a00354558d5161b6af5306b38` and `c296cdd9fe4ab25291870486cf126577a79e19ae1cc08056f56ab3451623a92a`. ArkOS uses a 64-byte ext4 group descriptor. The included `ark.idx` marks the required 32 KiB chunks of partition 4. Sparse extraction retained 588,185,600 bytes of partition data during installation and produced the same selected files as extraction from the full partition.

### Android app

Use PowerShell 7 on Windows, JDK 25, Android platform 35, build tools 36.0.0 and NDK 27.3.13750724 under ANDROID_HOME. Install WSL Ubuntu with git, curl, patch, make, build-essential, gcc-aarch64-linux-gnu and the same Linux NDK under ~/android-sdk/ndk or set NDK in WSL.

The offscreen SDL3 build uses CMake and Ninja. The Vulkan shim build uses Git, Python 3 and the pinned Vulkan headers. The GPU build additionally uses GitHub CLI on Windows and Meson, Ninja, pkg-config, wayland-scanner, g++-aarch64-linux-gnu, Python Mako, PyYAML, packaging, bison and flex in WSL Ubuntu. Use a recent Meson on the WSL PATH. Install `g++-arm-linux-gnueabihf` as well for the ARM32 build. `gpu.sh` prepares Ubuntu Noble arm64 and armhf sysroots or accepts `CHAM_SYSROOT` and `CHAM_SYSROOT32` respectively in WSL. `suspend.sh` cross-compiles the pinned DMTCP sources for 4 KiB and 16 KiB pages. Run `python tests/pages.py out/chameleon-land.apk` to check the packaged ELF segments. Rebuild the sparse tools index with `Check uncompressed-RG35XX-H.img tools.idx index` using the pinned Supernova image and the classes Card, ToolsDisk and Check on the XZ classpath. Delete the generated GPU check or mtcp_restart binary to force its dependency build.

Run `./build.ps1`. First build fetches the [DroidDeck PRoot build scripts](https://github.com/Droid-Deck/DroidDeck/tree/eabcfc7b74e34b364050c6449a3e233d9eb1b774/tools/proot) and verified upstream sources. To use the release source supplement, extract it into out/sources before building. The APK is signed with your local key under %LOCALAPPDATA%/ChameleonLandSigning. Keep this private. The optional -Debuggable flag is for local run-as tests.

To test Onion list generation after building, use PowerShell 7.

```powershell
$cp="out/imageclasses;out/xz.jar;$env:ANDROID_HOME/platforms/android-35/android.jar"
javac --release 11 -cp $cp -d out/checkonion CheckOnion.java
java -cp "out/checkonion;$cp" io.github.jsonderulo.chameleonland.CheckOnion
```

To test extraction on Linux after building, use a new empty output directory on a filesystem that supports symlinks.

```sh
mkdir -p out/check
javac --release 11 -cp out/xz.jar -d out/check Card.java Check.java
java -cp out/check:out/xz.jar io.github.jsonderulo.chameleonland.Check /path/to/card.img.xz out/check
```

Host source is GPL-3.0. Third-party works retain their own terms, including [XZ for Java](https://tukaani.org/xz/java.html), PRoot, talloc and DroidDeck's patches. See the release supplement for corresponding dependency sources.
