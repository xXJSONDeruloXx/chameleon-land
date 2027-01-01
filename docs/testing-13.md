# Accelerated disk suspend in 0.13

These are virtual target profiles. The physical Android hosts were an AYN Thor and Retroid Pocket Nova. Both used 4 KiB pages and reported Turnip Adreno 740 via Zink inside the guest game renderer. The linked frames come from development builds during this release cycle. Each column starts a new Android instrumentation run. The number of processes counts the checkpoint files at the first save.

| Firmware target | Host | Test | Processes | Before exit | Cold resume | Second resume |
|---|---|---|---:|---|---|---|
| Supernova RG35XX-H | Nova | GBA | 5 | [Game](13/gpu61-RG35XX-H-gba-0.png) | [Input](13/gpu61-RG35XX-H-gba-1.png) | [Menu](13/gpu61-RG35XX-H-gba-2.png) |
| ROCKNIX RK3566 | Nova | GBA | 8 | [Game](13/gpu61-rocknix-gba-0.png) | [Input](13/gpu61-rocknix-gba-1.png) | — |
| ROCKNIX RK3566 | Nova | SNES | 8 | [Game](13/gpu61-rocknix-sfc-0.png) | [Input](13/gpu61-rocknix-sfc-1.png) | — |
| ArkOS RGB30 | Thor | GBA | 3 | [Game](13/gpu8-arkos-gba-0.png) | [Input](13/gpu8-arkos-gba-1.png) | — |
| Batocera RG35XX-H | Nova | GBA | 7 | [Game](13/gpu61-batocera-gba-0.png) | [Input](13/gpu61-batocera-gba-1.png) | [Menu](13/gpu61-batocera-gba-2.png) |
| KNULLI RG35XX-H | Nova | GBA | 3 | [Game](13/gpu61-knulli-gba-0.png) | [Input](13/gpu61-knulli-gba-1.png) | [Menu](13/gpu61-knulli-gba-2.png) |
| MinUI Miyoo Flip | Thor | NES | 3 | [Game](13/gpu8-my355-nes-0.png) | [Input](13/gpu8-my355-nes-1.png) | — |
| MinUI Smart Pro | Thor | NES | 4 | [Game](13/gpu8-tg5040-nes-0.png) | [Input](13/gpu8-tg5040-nes-1.png) | — |
| MinUI Smart Pro | Thor | SNES | 4 | [Game](13/gpu8-tg5040-sfc-0.png) | [Input](13/gpu8-tg5040-sfc-1.png) | — |
| MinUI RGB30 | Thor | NES | 4 | [Game](13/gpu8-rgb30-nes-0.png) | [Input](13/gpu8-rgb30-nes-1.png) | — |
| NextUI RG35XX-H | Thor | NES | 5 | [Game](13/gpu8-h700-nes-0.png) | [Input](13/gpu8-h700-nes-1.png) | — |

## How to reproduce

1. Use the firmware versions in the [import guide](../README.md). Set Adreno acceleration to Auto and enable Disk suspend. Put one of the [test cartridges](../tests) on a separate games card.
2. Open the game through the firmware. Move right in Orbit or latch the second color with A in the NES or SNES probe. Check the active renderer in the controls panel.
3. Use **Suspend to disk and exit**. Wait for the player to close. Leave the games card, save sharing and graphics settings unchanged. Start the system card again and choose **Resume**.
4. Check the saved position or color, then move farther right or press B to change the color. Open the in-game menu with Back. For a second cycle save inside the menu, restore and move the selection.

The harness used the Player action behind the controls, injected Android keys and sampled the displayed bitmap. The EmulationStation games had both the frontend and RetroArch in their checkpoints. Supernova saved Pickles and the running launch scripts. MinUI and NextUI saved Minarch and its parent scripts, plus keymon and batmon where running. The Smart Pro SNES test restored the latched color, changed it and navigated the menu.

The release APK was tested on Nova with Supernova GBA and ROCKNIX SNES. The earlier Supernova second-resume sheet shows the black screen after Quit that prompted the glibc thread fix. In a [fresh Nova run with the fix](13/muos-quit.png), the game accepted movement, Pickles quit to the ROM list and Back returned to the parent folder. The checkpoint saved 23 MB of Vulkan memory. The rebuilt renderer reported zero replay failures. The audio ring advanced from 84,480 to 126,464 frames during play after restore. The Smart Pro SNES sheet also predates the thread fix. Treat return to the firmware after Quit as unverified outside Supernova.

The combined feature remains unavailable on spruceOS, MinUI A30, Onion and Allium. These profiles keep in-memory pause. The ARM32 checkpoint runtime is still in development and is excluded from this build.

Run `sh tests/checkpoint.sh` on Linux to check the coordination script's handling of missing clients, stale GPU state, driver failure, delayed GPU readiness and a failed checkpoint command.

The tests cover selected programs and inputs. They do not establish device reboot survival, physical controller behavior, sound quality, GPU speed, network reconnection, all PortMaster games or all launch paths. The checkpoint excludes Android and the SD filesystem. DMTCP may report process group and inotify warnings on these hosts. Keep normal in-game saves.
