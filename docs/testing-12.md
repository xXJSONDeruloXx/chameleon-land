# 0.12 handheld tests

These are firmware targets on two Android hosts. The physical hosts were an AYN Thor and Retroid Pocket Nova. None of the target SBCs was used as the host. The linked contact sheets are samples of the guest display during development, including tests before the final build. They omit Android overlays. Some shots predate the red/blue channel fix.

## Console input

The tests use original, redistributable inputs. Build [Orbit](../tests/orbit.c) with `bash tests/orbit.sh` and the two button probes with `python tests/colors.py`. Insert a games card with a single test file for the system of interest. Navigate to it from the firmware, launch it and check input. For GBA, move the cyan player toward the gold target. For NES and SNES, A latches the second color and B switches back. Press Android Back for the in-game menu. The Android instrumentation sent key events through Player and sampled its displayed bitmap. These checks cover core startup and button handling. They do not establish general game compatibility, physical controller behavior, audio quality or frame rate.

| Firmware target | Android host | GBA | NES | SNES |
|---|---|---|---|---|
| Supernova RG35XX-H | Nova | [frames](12/RG35XX-H-gba.png) | [frames](12/RG35XX-H-nes.png) | [frames](12/RG35XX-H-sfc.png) |
| MinUI Smart Pro | Thor | [frames](12/tg5040-gba.png) | [frames](12/tg5040-nes.png) | [frames](12/tg5040-sfc.png) |
| MinUI Flip | Thor | [frames](12/my355-gba.png) | [frames](12/my355-nes.png) | [frames](12/my355-sfc.png) |
| MinUI RGB30 | Thor | [frames](12/rgb30-gba.png) | [frames](12/rgb30-nes.png) | [frames](12/rgb30-sfc.png) |
| MinUI A30 | Nova | [frames](12/my282-gba.png) | [frames](12/my282-nes.png) | [frames](12/my282-sfc.png) |
| NextUI H700 | Thor | [frames](12/h700-gba.png) | [frames](12/h700-nes.png) | [frames](12/h700-sfc.png) |
| spruceOS Flip | Thor | [frames](12/spruce-gba.png) | [frames](12/spruce-nes.png) | [frames](12/spruce-sfc.png) |
| Onion GameSwitcher Mini | Nova | [frames](12/onion-gba.png) | [frames](12/onion-nes.png) | [frames](12/onion-sfc.png) |
| Allium Mini | Nova | [frames](12/allium-gba.png) | [frames](12/allium-nes.png) | [frames](12/allium-sfc.png) |
| ArkOS RGB30 | Thor | [frames](12/arkos-gba.png) | [frames](12/arkos-nes.png) | [frames](12/arkos-sfc.png) |
| ROCKNIX RK3566 | Nova | [frames](12/rocknix-gba.png) | [frames](12/rocknix-nes.png) | [frames](12/rocknix-sfc.png) |
| KNULLI H700 | Nova | [frames](12/knulli-gba.png) | [frames](12/knulli-nes.png) | [frames](12/knulli-sfc.png) |
| Batocera H700 | Nova | [frames](12/batocera-gba.png) | [frames](12/batocera-nes.png) | [frames](12/batocera-sfc.png) |

## Additional Supernova images

Each of these eight [Full R2 downloads](../profiles.txt) passed GBA launch, movement and menu input on Thor. The RG34XX SP needed a retry to reach the ROM. RG28XX-H went through the Android image installer. For the other seven, the same Java installer ran on the host. The test harness reconstructed each installation in a separate Android test package from its own path, mode, link and SHA-256 manifest. Identical files reused locally staged bytes after digest checks. This exercises those installations without repeating seven full Android picker imports.

[RG28XX-H](12/RG28XX-H-gba.png) · [RG34XX-H](12/RG34XX-H-gba.png) · [RG34XX-SP](12/RG34XX-SP-gba.png) · [RG35XX-2024](12/RG35XX-2024-gba.png) · [RG35XX-PLUS](12/RG35XX-PLUS-gba.png) · [RG40XX-H](12/RG40XX-H-gba.png) · [RG40XX-V](12/RG40XX-V-gba.png) · [RGCUBEXX](12/RGCUBEXX-gba.png)

## Disk suspend

Each step used a new Android instrumentation invocation. The test retained the same disposable SD2 until the last step. It requested a checkpoint with the same Player method as Save & exit, waited for activity shutdown and started a new Player with restore enabled. A saved framebuffer alone is insufficient. Subsequent input had to change the running program.

| Program | Save | Cold restore and input | Second cold restore |
|---|---|---|---|
| Nova · Supernova Pickles GBA | [save](12/check-RG35XX-H-gba-0.png) | [resume](12/check-RG35XX-H-gba-1.png) | [menu input](12/check-RG35XX-H-gba-2.png) |
| Nova · Supernova muxfrontend | [save](12/check-RG35XX-H-nes-0.png) | [resume](12/check-RG35XX-H-nes-1.png) | — |
| Thor · MinUI Smart Pro GBA | [save](12/check-tg5040-gba-0.png) | [resume](12/check-tg5040-gba-1.png) | [menu input](12/check-tg5040-gba-2.png) |
| Thor · MinUI Flip NES | [save](12/check-my355-nes-0.png) | [resume](12/check-my355-nes-1.png) | — |
| Thor · NextUI SNES | [save](12/check-h700-sfc-0.png) | [resume](12/check-h700-sfc-1.png) | — |

The Nova restored a moved GBA player, moved again, opened the Pickles menu, saved and resumed inside that menu. A separate test restored the Collection selection and moved to History and back. The Smart Pro test moved after the first restore and navigated the Minarch menu after the second. The Flip and NextUI tests restored the latched color and changed it before opening the menu. RGB30 failed the checkpoint input test and remains on live pause. No handset reboot was tested. Inotify and board services are incomplete. File-backed resources can change between saves.

## Hardware rendering

Both EmulationStation and RetroArch reported `zink Vulkan 1.4(Turnip Adreno (TM) 740 (MESA_TURNIP))` inside KNULLI, Batocera and ROCKNIX on Nova and ArkOS on Thor. The separate muOS RetroArch test started the image binary directly with mGBA, the SDL2 bridge and a temporary config on Nova. It also reported that renderer. Supernova's ordinary GBA launches in this matrix used Pickles, which uses software graphics. The spruceOS probe found the GPU, but the running game did not confirm a hardware renderer. Treat all other paths as software unless verified. The GLES probe and the game tests are separate checks. There is no GPU state migration or performance benchmark.
