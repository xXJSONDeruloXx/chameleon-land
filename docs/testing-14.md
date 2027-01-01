# Accelerated suspend in 0.14

The Android hosts were a Retroid Pocket Nova with native ARM32 support and an AYN Thor. Both used 4 KiB pages and Adreno 740. The Miyoo names below are the targets of the imported firmware. For the ARM64 targets including muOS see the [0.13 test matrix](testing-13.md).

Each column starts a fresh Android instrumentation process. The independent test cartridge in [tests/colors.py](../tests/colors.py) latches a color when a button is pressed. The other cartridge, [Orbit](../tests/orbit.c), moves the cyan square toward a target. After saving to disk and closing the player, the first sample must match the saved position or color. The next input must change it. A static preview fails this check.

| Target | Game system | Save and exit | Cold resume | Save again and resume |
|---|---|---|---|---|
| muOS Supernova RG35XX-H | GBA | [Move](14/gpu61-RG35XX-H-gba-0.png) | [Move again, save in Pickles](14/gpu61-RG35XX-H-gba-1.png) | [Resume menu, quit to ROM list](14/gpu61-RG35XX-H-gba-2.png) |
| MinUI Miyoo A30 | NES | [Latch red](14/gpu61-my282-nes-0.png) | [Switch to cyan, open menu, quit](14/gpu61-my282-nes-1.png) | |
| MinUI Miyoo A30 | GBA | [Move](14/gpu61-my282-gba-0.png) | [Move again, open menu, quit to MinUI](14/gpu61-my282-gba-1.png) | |
| MinUI Miyoo A30 | SNES | [Latch pink](14/gpu61-my282-sfc-0.png) | [Switch to yellow, open menu, quit](14/gpu61-my282-sfc-1.png) | |
| Onion Miyoo Mini | NES | [GameSwitcher to red](14/gpu61-onion-nes-0.png) | [Switch to cyan and open RetroArch](14/gpu61-onion-nes-1.png) | |
| Onion Miyoo Mini | SNES | [Latch pink](14/gpu61-onion-sfc-0.png) | [Switch to yellow](14/gpu61-onion-sfc-1.png) | [Switch back to pink, open menu](14/gpu61-onion-sfc-2.png) |
| Allium Miyoo Mini | NES | [Games to red](14/gpu61-allium-nes-0.png) | [Switch to cyan and open RetroArch](14/gpu61-allium-nes-1.png) | |

The signed candidate (APK SHA-256 `50e78fa7cf03de1ec0b713afb53120a22df65f9ff62498e4e2a63ff0f7fef9d4`) produced the muOS GBA, A30 NES and Onion SNES captures. All five first frames on those resumes matched their last pre-save samples pixel for pixel at 240 × 180. The next input changed each picture. The muOS checkpoint included Pickles and its three shell processes, with 23 MB of GPU memory saved. Other rows show development builds. Minarch on A30 and RetroArch on Mini reported Zink over Turnip in the guest. The Vulkan shim reported zero replay failures on the pictured resumes. Audio write counters advanced after resume. The A30 game had two shell processes with it, Onion had two and Allium had one. Allium replaces its launcher process with RetroArch when starting a game. A separate Allium menu checkpoint restored the launcher and responded to input.

## Switching cards after saving

On the same signed build I kept three checkpoints on disk at once, each with its own games card. After the third save I ran `am force-stop io.github.jsonderulo.chameleonland` and checked that the Android process was gone before each restore. The first restored samples matched the last samples before exit pixel for pixel. Input changed each game, audio counters advanced and the Vulkan shim reported zero replay failures.

| Save order | Program | Processes | Before exit | After force-stop |
|---|---|---:|---|---|
| 1. Onion | RetroArch NES | 3 | [Save](14/multi-onion-nes-0.png) | [Resume](14/multi-onion-nes-1.png) |
| 2. Allium | RetroArch NES | 2 | [Save](14/multi-allium-nes-0.png) | [Resume](14/multi-allium-nes-1.png) |
| 3. Supernova | Pickles GBA | 5 | [Save](14/multi-RG35XX-H-gba-0.png) | [Resume](14/multi-RG35XX-H-gba-1.png) |

## EmulationStation and RetroArch

On the signed candidate the Nova also held separate SNES checkpoints for [ROCKNIX](14/multi-rocknix-sfc-0.png) and [Batocera](14/multi-batocera-sfc-0.png). Both checkpoints included EmulationStation and RetroArch. After a force-stop before each restore, [ROCKNIX](14/multi-rocknix-sfc-1.png) and [Batocera](14/multi-batocera-sfc-1.png) resumed the same color, changed it on B, opened the menu and moved the selection. Both reported zero Vulkan replay failures. ROCKNIX saved eight processes and Batocera saved seven.

KNULLI Gladiator II initially crashed in Snes9x when it checked offset 0xffda of the 32 KiB test game. The adapter now supplies a temporary zero-extended 64 KiB copy for this particular size on KNULLI. The original file stays intact. A direct exec also lets EmulationStation’s log reader finish before suspend. On the updated APK [the game launched and saved](14/gpu61-knulli-sfc-0.png) with three checkpointed processes, including RetroArch and EmulationStation. [Cold restore](14/gpu61-knulli-sfc-1.png) matched the saved sample, advanced the audio counter from 280,576 to 338,944, accepted B and opened the quick menu. The Vulkan replay reported zero failures.

## PortMaster on Supernova

The Nova started with an empty Ports directory. The test copied PortMaster's 2048 ZIP (SHA-256 `58969ea01d7ef225444e7420cc634b7218a2a3c549ba59214c70a816d5031af0`) into the system card's PortMaster autoinstall directory. Opening Applications → PortMaster [completed installation](14/port-install.png). The ZIP was consumed and both `2048.sh` and `2048/2048_libretro.so` appeared.

The [game in Explore → Ports](14/port-save.png) ran in the image's RetroArch with Zink and Turnip. The checkpoint saved RetroArch and five shells, including 23 MB of Vulkan memory. After an Android force-stop the [restored board](14/port-resume.png) matched the last sample exactly. Two moves changed the board, Back opened the quick menu, and B reached the main RetroArch menu. The shim logged zero restore failures. Its recording log also warned about uncopied chain structures 47 and 48. This test covers the specific libretro port.

## Repeated cold restores

In an intermediate ARM32 build the third of ten restores of a single A30 checkpoint failed. The helper was revisiting its own Linux startup data outside the stack mapping copied by PRoot. The corrected helper lets the restored process use its saved startup data.

On the signed APK with SHA-256 `b30859ddccecb8462d45a68d3e67ffa8b6ce842db1578f191a0c4c0a01c4485a`, the Nova restored the [same A30 SNES checkpoint](14/repeat-my282-0.png) [15 times](14/repeat-my282-15.png) and the [same Allium NES checkpoint](14/repeat-allium-0.png) [eight times](14/repeat-allium-8.png). Each run used a fresh Android process. All 23 restored first samples matched the saved PNG bytes. All 23 changed after B, advanced the audio write counter and reported zero failures in Vulkan replay. This measures repeated loads of two slots, not 23 independent saves.

On that APK the Nova also [launched NES through Onion GameSwitcher](14/final-onion-0.png) and [restored RetroArch with both shells](14/final-onion-1.png). The saved red frame matched, B turned it cyan and the audio counter advanced. The guest reported Zink over Turnip and zero replay failures.

## ARM64 regression tests

The same signed APK on the Nova [saved a GBA game in Pickles](14/final-gba-0.png) with four other processes and [resumed it](14/final-gba-1.png). The first sample matched, Right moved the square, the audio counter advanced from 204,800 to 245,248 and Back opened Pickles. The guest reported Zink over Turnip and zero replay failures. Two further checkpoints exercised the 2048 title screen and RetroArch quick menu in succession. Both restored all six processes and the menu accepted input.

The GBA regression also covered these three system cards on the same APK. Each checkpoint included EmulationStation and RetroArch. Each first sample matched its saved sample exactly. Right moved the square, Back opened the menu and replay reported zero failures.

| Firmware | Processes | Audio writes before and after Right | Captures |
|---|---:|---|---|
| ROCKNIX | 8 | 264,448 → 305,152 | [Save](14/final-rocknix-0.png) · [Restore](14/final-rocknix-1.png) |
| Batocera | 7 | 260,096 → 300,032 | [Save](14/final-batocera-0.png) · [Restore](14/final-batocera-1.png) |
| KNULLI | 3 | 260,096 → 300,032 | [Save](14/final-knulli-0.png) · [Restore](14/final-knulli-1.png) |

## Detecting incomplete restores

An intermediate Allium build once showed a saved image without moving the audio or video counters. Three longer repeats passed. The cause of that intermittent stall remains uncertain. New tree checkpoints record which GPU clients reached the suspended state. Resume waits for each of those clients to report successful Vulkan reconstruction before showing the saved panel. A failure or 20 foreground seconds with no acknowledgement closes the session and leaves the slot for retry.

On Nova the test harness added a nonexistent GPU client to a disposable [Allium NES checkpoint](14/multi-allium-nes-2.png). The player closed without displaying a frame. The original checkpoint was still compatible. Removing the extra test requirement and [retrying the same slot](14/multi-allium-nes-3.png) restored the red frame, switched it to cyan and opened the RetroArch menu. This check detects incomplete GPU replay. It cannot detect every possible hang after the renderer is ready.

## spruceOS on Miyoo Flip

The AYN Thor imported the official 4.7.0 archive. The initial EGL probe succeeded but the Flip scripts replaced the library path and both programs fell back to software. The updated build maps the GPU libraries into the Flip library directory on this profile only. Relative to the signed APK in the repeated restore test, only classes.dex and the signing metadata changed. This candidate’s SHA-256 was `40a87872ce5e3b7c817b9eee0244dbd1c9309f8f2b0e574a0a54ad6820f7148c`.

On this build [RetroArch and four shells](14/spruce-0.png) saved to disk. [After cold restore](14/spruce-1.png) the red sample matched, B switched it to cyan, the audio counter advanced from 271,360 to 354,304 and Back opened the quick menu. The guest reported Zink over Turnip in ra64.universal with zero replay failures.

## MinUI and NextUI regression tests

These tests used the same NES color cartridge on the Thor and SNES on the Nova. All restored the saved color, accepted B and opened the menu. Audio counters advanced and the accelerated Minarch renderer reported zero Vulkan replay failures.

| Target | Save | Cold restore |
|---|---|---|
| NextUI RG35XX-H | [NES](14/8-h700-nes-0.png) | [Menu](14/8-h700-nes-1.png) |
| MinUI Flip | [NES](14/8-my355-nes-0.png) | [Menu](14/8-my355-nes-1.png) |
| MinUI RGB30 | [NES](14/8-rgb30-nes-0.png) | [Menu](14/8-rgb30-nes-1.png) |
| MinUI A30 | [SNES](14/61-my282-sfc-0.png) | [Menu](14/61-my282-sfc-1.png) |
| MinUI Smart Pro | [NES](14/8-tg5040-nes-0.png) | [Menu](14/8-tg5040-nes-1.png) |

The first three tests used the Flip library fix above. Smart Pro initially had a stationary audio counter even before saving. On the next candidate (`fde251a1fdf43b3c1392c392e590fc202ca7abcac023f75d64c9dca363fce386`) it used the legacy SDL audio callback and the counter advanced from 190,464 to 232,960 after restore. The hardware mixer still logged errors. The same build also passed the A30 test and repeated Onion NES and the four GBA tests above.

## Final spruceOS fix

Both hosts had the signed APK with SHA-256 `9a9f62076a374e0dca0c3eda92b46f78fcb03d53662605f67a76ebae086e08b9`. Only the boot script and signing metadata changed since the Smart Pro fix.

On the Thor, starting a game from a restored spruceOS menu had blocked RetroArch waiting for an input pipe. The boot script now keeps both input pipes open during restore. [PyUI and two shells](14/pyui-0.png) resumed on the Games screen. The first sample differed only in a 5 × 7 rectangle on the clock as the minute changed. [The restored launcher opened the ROM](14/pyui-1.png), A and B changed its color and Back opened the quick menu. Both MainUI and ra64.universal reported Zink over Turnip.

For these in-game tests on this candidate the first samples matched exactly, audio counters advanced, controls worked and the Vulkan logs showed zero replay failures.

| Host | Target | Processes | Before exit | After restart |
|---|---|---:|---|---|
| Thor | spruceOS Flip | 5 | [NES](14/8-spruce-nes-0.png) | [Input and menu](14/8-spruce-nes-1.png) |
| Thor | ArkOS RGB30 | 3 | [GBA](14/8-arkos-gba-0.png) | [Movement and menu](14/8-arkos-gba-1.png) |
| Nova | Allium Mini | 2 | [NES](14/61-allium-nes-0.png) | [Input and menu](14/61-allium-nes-1.png) |

## Release APK

The release (`3671973677b878fddac146a71395a3f453e2819e3c1bc298430c8dfd4985c930`) also restores owner access to directories during removal. The Thor hit an unreadable guest directory while deleting test cards on the previous build. Retrying with this APK removed the test cards successfully. The previous build and release differed only in classes.dex and signing metadata.

Both installed APK hashes matched the release. Fresh [ArkOS GBA](14/ship-8-arkos-gba-0.png) and [Allium NES](14/ship-61-allium-nes-0.png) saves on this APK passed the same [Thor](14/ship-8-arkos-gba-1.png) and [Nova](14/ship-61-allium-nes-1.png) restore checks. Other rows document the specific candidates above.

## Limits

The Mini bridge uses GLES for supported MI_GFX blits and Onion GameSwitcher flips. The Allium launcher can write directly to the framebuffer. CPU paths remain for unsupported blits, the final display transfer, and software emulator cores. The Mini adapter test compares 32 rotation, mirror and color format combinations with the CPU implementation using a cropped, padded texture. That comparison ran on Linux Mesa software rendering.

The saved unit is the DMTCP-tracked guest process tree. Android and its kernel, external services and SD file contents are outside the checkpoint. Tests used the same host and system card across each pair of runs. Device reboot, migration to another device and other ports remain unverified. DMTCP logged process group warnings on restore. Game input and the menu transitions above were tested despite those warnings.
