# Reboot and first-install tests

## How to verify a reboot

Start a native firmware session with Disk suspend enabled and Adreno acceleration on Auto. Open a test ROM, move in [Orbit](../tests/orbit.c) or change the [color latch](../tests/colors.py). Save the instance to disk and exit. Reboot Android, check that the Linux boot ID changed, then reinsert the same cards and resume.

The tests sample 240 × 180 frames and compare the last sample before suspend to the first sample after restart. Input must change the picture and advance the video and audio counters. The renderer must report Zink over Turnip, and the Vulkan shim must finish replay with zero failures. Audio counters measure writes, not speaker output.

### Retroid Pocket Nova, Adreno 740

Seven instances were stored at once on the public 0.14.0 APK. After one Android reboot, the following three passed every check.

| Firmware | Saved processes | Before reboot | After reboot |
|---|---:|---|---|
| ROCKNIX | 8 | [GBA](15/R61-rocknix-gba-0.png) | [Movement and menu](15/R61-rocknix-gba-1.png) |
| KNULLI | 3 | [GBA](15/R61-knulli-gba-0.png) | [Movement and menu](15/R61-knulli-gba-1.png) |
| Batocera | 7 | [GBA](15/R61-batocera-gba-0.png) | [Movement and menu](15/R61-batocera-gba-1.png) |

On this same reboot muOS GBA, MinUI A30 SNES, Allium NES and Onion NES all reported successful GPU replay but stopped presenting frames. The ARM32 audio adapters could wait on deadlines from the previous boot. Pickles could see a performance counter going backwards. Version 0.15 resets stale audio deadlines and maintains a continuous SDL3 performance counter across a large clock rollback. Make new checkpoints after updating.

### Retroid Pocket Nova, second reboot

The signed timer-fix build (`72bf4c51d6437ec3c9a8b67f2eafd77ee92601213b7b16d5b7378bebe5276b5b`) saved all four affected sessions together. After the next boot ID change all four restored, matched the saved image, accepted input, advanced audio and logged zero Vulkan replay failures.

| Firmware | Saved processes | Before reboot | After reboot |
|---|---:|---|---|
| muOS RG35XX-H | 5 | [GBA](15/B61-RG35XX-H-gba-0.png) | [Movement and menu](15/B61-RG35XX-H-gba-1.png) |
| MinUI A30 | 3 | [SNES](15/B61-my282-sfc-0.png) | [Input and menu](15/B61-my282-sfc-1.png) |
| Onion Mini | 3 | [NES](15/B61-onion-nes-0.png) | [Input and menu](15/B61-onion-nes-1.png) |
| Allium Mini | 2 | [NES](15/B61-allium-nes-0.png) | [Input and menu](15/B61-allium-nes-1.png) |

One muOS muwait subprocess faulted before the save. This is a launch warning in the test log. Pickles continued, saved its process tree and accepted movement and Back after reboot.

### Odin3 Portal, Adreno 830

The signed build with automatic dependency extraction (`7838d3640b8abeeb50340511be58ac49fecdf4b1647e4103d8af201b7fe2bd23`) started with zero cards. NextUI downloaded tools, spruceOS reused them, then ArkOS downloaded additional libraries. There was no Supernova or ROCKNIX card. After saving NextUI, the test removed the runtime cache, then started and saved spruceOS and ArkOS. Android rebooted with all three checkpoints. All three passed the in-game checks on the next boot.

| Firmware | Saved processes | Before reboot | After reboot |
|---|---:|---|---|
| NextUI RG35XX-H | 5 | [NES](15/R237-h700-nes-0.png) | [Input and menu](15/R237-h700-nes-1.png) |
| spruceOS Flip | 4 | [NES](15/R237-spruce-nes-0.png) | [Input and menu](15/R237-spruce-nes-1.png) |
| ArkOS RGB30 | 3 | [GBA](15/R237-arkos-gba-0.png) | [Movement and menu](15/R237-arkos-gba-1.png) |

A separate NextUI launcher test saved four processes at the system list. After restarting the app, it returned to the same selection and launched Minarch. The NES color test responded to input.

## PortMaster on muOS

On the Nova with the timer-fix build, the test queued two ZIPs from the [PortMaster catalogue release](https://github.com/PortsMaster/PortMaster-New/releases/tag/2025-10-04_1030) through the autoinstall folder. Applications → PortMaster consumed both packages. Explore → Ports launched each installed shell script with the card's RetroArch. Both tests used an app restart on the same Android boot. The games and their data are separate downloads.

| Package | SHA-256 |
|---|---|
| cave.story.zip | `9eaecdd2d15f1c6371ebf4fc82feaf88844fd700bcade5d1f3074dbbce1a7a64` |
| dinothawr.zip | `d0b6c33584a0532fb6828de7fb9767a0a057022dedb923e60c1355efb806fb27` |

Dinothawr resumed at level selection 1-2. Moving left and selecting 1-1 entered gameplay. Direction input changed the sprite and Back opened the quick menu.

Cave Story resumed on the Start Point inventory screen. Closing it returned to the cave. Jump and Back worked, including the RetroArch quick menu.

Both games restored seven processes each, including RetroArch and gptokeyb. The first 240 × 180 PNG sample matched the last pre-save sample byte for byte. RetroArch reported Zink over Turnip, Vulkan replay logged zero failures and frame and audio counters advanced. This covers two libretro-based ports. A separate attempt to open the built-in 2048 Plus application logged a LÖVE window creation error. That application is distinct from the PortMaster version of 2048.

## Linux tools

On Linux the sparse tool extractor read the original compressed RG35XX-H image, checked its SHA-256 and retained 381 MiB. A recursive comparison with the corresponding directories of a full extraction found no differences, including symlinks. The new index is specific to the pinned image.

## Page sizes

The APK includes ARM64 DMTCP builds configured for 4096 and 16384 bytes. Checkpoint identities distinguish those page sizes. ARM32 disk suspend requires 4096 bytes. `python tests/pages.py out/chameleon-land.apk` checks the Android entry points and ARM64 guest ELF load segments, plus the presence of the second runtime. The release also uses Android's `zipalign -c -P 16 4` check. All connected hosts reported 4096 bytes. These static checks leave execution, GPU support and disk resume on a 16384-byte kernel unverified.
