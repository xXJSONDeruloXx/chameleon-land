#!/bin/sh
export PATH=/bin:/usr/bin:/sbin:/usr/sbin HOME=/root XDG_RUNTIME_DIR=/run
if [ -n "$A30_INPUT$MINI_INPUT" ]; then : >/etc/ld.so.preload; else echo /panel.so >/etc/ld.so.preload; fi
if [ "$CHAMELEON" = batocera ]; then
    export BAT44=1 CHAMELEON=knulli
fi
if [ -n "$A30_INPUT$MINI_INPUT" ]; then
    export LD_LIBRARY_PATH=/usr/lib32:/lib:/usr/lib MESA_SHADER_CACHE_DISABLE=true
elif [ "$CHAMELEON" = arkos ]; then
    export LD_LIBRARY_PATH=/compat:/usr/lib/aarch64-linux-gnu:/usr/lib:/usr/local/lib:/usr/lib/aarch64-linux-gnu/pulseaudio
elif [ "$CHAMELEON" = knulli ]; then
    export LD_LIBRARY_PATH=/compat:/lib:/usr/lib:/usr/lib/pulseaudio
else
    export LD_LIBRARY_PATH=/opt/muos/frontend/lib:/usr/lib:/lib
fi
export SDL_VIDEO_DRIVER=dummy SDL_AUDIO_DRIVER=dummy SDL_RENDER_DRIVER=software
export SDL_VIDEODRIVER=dummy SDL_AUDIODRIVER=dummy
export SDL_DYNAMIC_API=/sdl2.so
[ "$RESTORE" = 1 ] || rm -f /tmp/gpu.active
enable_gpu(){
    export MESA_LOADER_DRIVER_OVERRIDE=zink GALLIUM_DRIVER=zink EGL_PLATFORM=surfaceless
    if [ -n "$DD_VKSHIM_DRIVER" ]; then
        export VK_DRIVER_FILES=/gpu/snapshot.json VK_ICD_FILENAMES=/gpu/snapshot.json
    else
        export VK_DRIVER_FILES=/gpu/kgsl.json VK_ICD_FILENAMES=/gpu/kgsl.json
    fi
    export LD_LIBRARY_PATH=/gpu:$LD_LIBRARY_PATH
    unset LIBGL_ALWAYS_SOFTWARE
}
if [ "$TRY_GPU" = 1 ] && (enable_gpu; /gpu/check) >/tmp/renderer 2>/tmp/gpu.log; then
    ln -sfn libGLESv2.so.2 /gpu/libmali.so.0
    ln -sfn libGLESv1_CM.so.1 /gpu/libmali.so.1
    export CHAM_GL=1
    enable_gpu
    if [ "$CHAM_TREE" = 1 ]; then
        export DD_VKSHIM_DRIVER=/gpu/libvulkan_freedreno.so DD_VKSHIM_LOG=/tmp/vk.log
        export ZINK_DESCRIPTORS=lazy ZINK_DEBUG=nobgc,noshobj,nopc,noopt
        sed 's/libvulkan_freedreno.so/libvkshim.so/' /gpu/kgsl.json >/gpu/snapshot.json
        export VK_DRIVER_FILES=/gpu/snapshot.json VK_ICD_FILENAMES=/gpu/snapshot.json
    fi
    if [ -z "$CHAMELEON" ]; then
        export SDL_VIDEO_DRIVER=offscreen SDL_RENDER_DRIVER=opengles2
    fi
    cat /tmp/renderer
else
    echo Software >/tmp/renderer
fi
if [ "$CHAM_TREE" = 1 ]; then
    rm -f /cham-snap/freeze /tmp/vk.log
    if [ "$RESTORE" = 1 ]; then
        case "$CHAMELEON" in
            rocknix|knulli|arkos) : >/etc/ld.so.preload ;;
            h700) if [ "$CHAM_GL" = 1 ]; then echo /mixer.so; else echo /h700.so; fi >>/etc/ld.so.preload ;;
            spruce)
                # Keep both input FIFOs open for programs launched after restore.
                exec 5<>/dev/input/event0
                exec 6<>/dev/input/event2
                /bin/sh /checkpoint.sh restore
                exit $? ;;
        esac
        exec /bin/sh /checkpoint.sh restore
    fi
    rm -f /cham-snap/vk-*
fi
setup_sdl(){
    cat >/tmp/chameleon.cfg <<'CFG'
video_driver = "sdl2"
audio_driver = "sdl2"
input_driver = "sdl2"
input_joypad_driver = "sdl2"
input_player1_up = "up"
input_player1_down = "down"
input_player1_left = "left"
input_player1_right = "right"
input_player1_a = "z"
input_player1_b = "x"
input_player1_start = "enter"
input_player1_select = "escape"
input_menu_toggle = "f1"
input_enable_hotkey = "nul"
input_enable_hotkey_btn = "nul"
input_exit_emulator = "nul"
video_fullscreen_x = "640"
video_fullscreen_y = "480"
video_threaded = "false"
video_shader_enable = "false"
CFG
    awk 'NR==FNR{seen[$1]=1; print; next} !($1 in seen)' /tmp/chameleon.cfg "$RA_CONF" >/tmp/retro.cfg &&
        cp /tmp/retro.cfg "$RA_CONF"
}
ln -sfn /proc/self/fd /dev/fd
if [ "$CHAMELEON" = rocknix ] || [ "$CHAMELEON" = knulli ] || [ "$CHAMELEON" = arkos ]; then
    : >/etc/ld.so.preload
    export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=softpipe EGL_PLATFORM=surfaceless SDL_VIDEODRIVER=offscreen
    if [ "$CHAMELEON" = arkos ]; then
        export HOME=/home/ark XDG_CONFIG_HOME=/home/ark/.config ARK_INPUT=1
        ES=$HOME/.emulationstation
        mkdir -p "$ES" /roms/bios /roms/saves /roms/savestates
        ln -sfn /tempthemes /roms/themes
        [ -e "$ES/es_input.cfg" ] || cp /etc/emulationstation/es_input.cfg "$ES/"
        sed 's|<command>.*</command>|<command>/bin/sh /tmp/launch.sh %ROM% %SYSTEM%</command>|' /etc/emulationstation/es_systems.cfg >"$ES/es_systems.cfg"
        RA_CONF=$XDG_CONFIG_HOME/retroarch/retroarch.cfg
    elif [ "$CHAMELEON" = knulli ]; then
        export HOME=/userdata/system XDG_CONFIG_HOME=/userdata/system/configs KNULLI_INPUT=1
        ES=$XDG_CONFIG_HOME/emulationstation
        if [ "$BAT44" != 1 ] && ! command -v stat >/dev/null; then ln -sfn /usr/bin/coreutils /bin/stat; fi
        mkdir -p "$ES" /userdata/roms/bios /storage/.config/retroarch /userdata/saves /userdata/system/logs
        [ -e "$HOME/batocera.conf" ] || cp /usr/share/batocera/datainit/system/batocera.conf "$HOME/"
        if [ ! -e "$ES/es_settings.cfg" ]; then
            if [ "$BAT44" = 1 ]; then
                printf '%s\n' '<config>' '<bool name="InvertButtons" value="true" />' '<string name="ThemeSet" value="es-theme-carbon" />' '</config>' >"$ES/es_settings.cfg"
            else
                cp /usr/share/batocera/datainit/system/configs/emulationstation/es_settings.cfg "$ES/"
            fi
        fi
        [ -e "$ES/es_input.cfg" ] || cp /usr/share/emulationstation/es_input.cfg "$ES/"
        ln -sfn "$ES" "$HOME/.emulationstation"
        SYS=/usr/share/emulationstation/es_systems.cfg
        [ -e "$SYS.orig" ] || cp "$SYS" "$SYS.orig"
        sed -e 's|emulatorlauncher .*</command>|/bin/sh /tmp/launch.sh %ROM% %SYSTEM%</command>|' -e 's|batocera-launch .*</command>|/bin/sh /tmp/launch.sh %ROM% %SYSTEM%</command>|' "$SYS.orig" >"$SYS"
        RA_CONF=/storage/.config/retroarch/retroarch.cfg
        [ -e "$RA_CONF" ] || cp /etc/retroarch.cfg "$RA_CONF"
    else
    export HOME=/storage XDG_CONFIG_HOME=/storage/.config LD_LIBRARY_PATH=/usr/lib:/lib:/usr/lib/pulseaudio
    ES=$XDG_CONFIG_HOME/emulationstation
    mkdir -p "$ES" "$XDG_CONFIG_HOME/retroarch" "$XDG_CONFIG_HOME/system/configs" /storage/roms/bios
    [ -e "$XDG_CONFIG_HOME/system/configs/system.cfg" ] || touch "$XDG_CONFIG_HOME/system/configs/system.cfg"
    [ -e "$ES/es_settings.cfg" ] || cp -a /usr/config/emulationstation/. "$ES/"
    [ ! -L "$ES/themes" ] || rm "$ES/themes"
    mkdir -p "$ES/themes"
    ln -sfn /usr/share/themes/es-theme-art-book-next "$ES/themes/es-theme-art-book-next"
    grep -q ThemeSet "$ES/es_settings.cfg" || sed -i '/<config>/a\    <string name="ThemeSet" value="es-theme-art-book-next" />' "$ES/es_settings.cfg"
    ln -sfn "$ES" /storage/.emulationstation
    ln -sfn "$ES/es_systems.cfg" /etc/emulationstation/es_systems.cfg
    sed 's|/usr/bin/runemu.sh .*</command>|/bin/sh /tmp/launch.sh %ROM% %SYSTEM%</command>|' /usr/config/emulationstation/es_systems.cfg >"$ES/es_systems.cfg"
    RA_CONF=$XDG_CONFIG_HOME/retroarch/retroarch.cfg
    [ -e "$RA_CONF" ] || cp /usr/config/retroarch/retroarch.cfg "$RA_CONF"
    fi
    unset CHAMELEON
    if [ "$CHAM_GL" = 1 ]; then enable_gpu; fi
    setup_sdl
    cat >/tmp/launch.sh <<'GAME'
case "${1%/*}" in
    /roms/snes|/roms/nes) set -- "$1" "$(basename "${1%/*}")" ;;
esac
case "$2" in
    gb|gbc) core=gambatte ;;
    gba) core=mgba ;;
    nes|Nintendo) core=fceumm ;;
    snes)
        core=snes9x
        # Gladiator II checks the HiROM header at 0xffda even for one-bank LoROMs.
        if [ "$KNULLI_INPUT" = 1 ] && [ "$BAT44" != 1 ] && [ "$(stat -c %s "$1")" = 32768 ]; then
            mkdir -p /tmp/cham-snes || exit 1
            temp="/tmp/cham-snes/${1##*/}"
            (cat "$1" && dd if=/dev/zero bs=32768 count=1 2>/dev/null) >"$temp" || exit 1
            set -- "$temp" "$2"
        fi ;;
    megadrive) if [ "$KNULLI_INPUT" = 1 ]; then core=genesisplusgx; else core=genesis_plus_gx; fi ;;
    psx) if [ "$ARK_INPUT" = 1 ]; then core=swanstation; else core=pcsx_rearmed; fi ;;
    *) exit 1 ;;
esac
export SDL_VIDEODRIVER=dummy ROCK_GAME=1
cat >/tmp/extra.cfg <<'CFG'
menu_driver = "rgui"
menu_swap_ok_cancel_buttons = "false"
savefile_directory = "/storage/roms/saves"
savefiles_in_content_dir = "false"
savestates_in_content_dir = "false"
savestate_directory = "/storage/roms/savestates"
system_directory = "/storage/roms/bios"
config_save_on_exit = "false"
quick_menu_show_save_load_state = "true"
quick_menu_show_savestate_submenu = "true"
CFG
if [ "$KNULLI_INPUT" = 1 ]; then
    sed -i 's|/storage/roms/|/userdata/roms/|g' /tmp/extra.cfg
    echo 'libretro_info_path = "/usr/share/libretro/info"' >>/tmp/extra.cfg
    echo 'cheevos_hardcore_mode_enable = "false"' >>/tmp/extra.cfg
    echo 'core_info_savestate_bypass = "true"' >>/tmp/extra.cfg
fi
if [ "$ARK_INPUT" = 1 ]; then
    sed -i 's|/storage/roms/|/roms/|g' /tmp/extra.cfg
    export LD_PRELOAD=libEGL.so.1:libGLESv2.so.2:libgbm.so.1
    exec /opt/retroarch/bin/retroarch -v -c "$HOME/.config/retroarch/retroarch.cfg" --appendconfig /tmp/extra.cfg -L "$HOME/.config/retroarch/cores/${core}_libretro.so" "$1" >/tmp/game.log 2>&1
fi
exec /usr/bin/retroarch -v -c /storage/.config/retroarch/retroarch.cfg --appendconfig /tmp/extra.cfg -L "/usr/lib/libretro/${core}_libretro.so" "$1" >/tmp/game.log 2>&1
GAME
    if [ "$CHAM_TREE" = 1 ]; then
        if [ "$ARK_INPUT" = 1 ]; then
            cd /usr/bin/emulationstation || exit 2
            export LD_PRELOAD=/arkpath.so
            exec /bin/sh /checkpoint.sh ./emulationstation --windowed --resolution 640 480 --no-splash
        fi
        exec /bin/sh /checkpoint.sh /usr/bin/emulationstation --windowed --resolution 640 480 --no-splash
    fi
    if [ "$ARK_INPUT" = 1 ]; then
        cd /usr/bin/emulationstation || exit 2
        export LD_PRELOAD=/arkpath.so
        exec ./emulationstation --windowed --resolution 640 480 --no-splash
    fi
    exec /usr/bin/emulationstation --windowed --resolution 640 480 --no-splash
fi
if [ "$CHAMELEON" = onion ] || [ "$CHAMELEON" = allium ]; then
        profile=$CHAMELEON
        SD=/mnt/SDCARD
        unset CHAMELEON SDL_DYNAMIC_API SDL_VIDEODRIVER SDL_AUDIODRIVER
        : >/etc/ld.so.preload
        export ROOT=$SD MODEL=283 HOME=$SD RUST_LOG=info
        export PATH="$SD/.tmp_update/bin:$PATH"
        export LD_LIBRARY_PATH=$SD/.tmp_update/lib:/usr/lib32:/lib:/usr/lib
        for lib in mi_sys mi_gfx mi_ao mi_common cam_os_wrapper padsp; do
            ln -sf /miyoo.so "/usr/lib32/lib$lib.so"
        done
        mkdir -p /sys/class/gpio/gpio59
        touch /sys/class/gpio/export /sys/class/gpio/gpio59/direction /dev/sar
        mkdir -p /sys/class/pwm/pwmchip0/pwm0
        echo 6 >/sys/class/pwm/pwmchip0/pwm0/duty_cycle
        [ -p /dev/input/event0 ] || mkfifo /dev/input/event0
        cd "$SD" || exit 2
        if [ "$CHAM_GL" = 1 ]; then enable_gpu; fi
        if [ "$profile" = onion ]; then
            export DEVICE_ID=283 SDL_AUDIODRIVER=dummy
            export LD_LIBRARY_PATH=$SD/miyoo/lib:$SD/miyoo/app/.tmp_update/lib:/usr/lib32:/lib:/usr/lib
            if [ "$CHAM_GL" = 1 ]; then enable_gpu; fi
            for lib in mi_disp mi_panel mi_divp; do ln -sf /miyoo.so "/usr/lib32/lib$lib.so"; done
            mkdir -p /appconfigs /userdata /var/tmp BIOS Saves/CurrentProfile/saves Saves/CurrentProfile/states Saves/CurrentProfile/lists Saves/CurrentProfile/config
            ln -sfn "$SD/miyoo" /customer
            [ -f system.json ] || cp .tmp_update/res/miyoo283_system.json system.json
            ln -sf "$SD/system.json" /appconfigs/system.json
            echo 283 >/tmp/deviceModel
            cfg=RetroArch/.retroarch/retroarch.cfg
            sed -i 's/^audio_driver = .*/audio_driver = "audioio"/
                s/^input_enable_hotkey_btn = .*/input_enable_hotkey_btn = "14"/
                s/^input_menu_toggle_btn = .*/input_menu_toggle_btn = "nul"/
                s/^input_menu_toggle_gamepad_combo = .*/input_menu_toggle_gamepad_combo = "4"/
                s/^core_info_savestate_bypass = .*/core_info_savestate_bypass = "true"/
                s/^network_cmd_enable = .*/network_cmd_enable = "false"/' "$cfg"
            cd .tmp_update || exit 2
            if [ "$CHAM_TREE" = 1 ]; then exec /bin/sh /checkpoint.sh /cham-snap/bin/dash /onion.sh; fi
            exec /bin/sh /onion.sh
        fi
        for migration in .allium/migrations/0000-* .allium/migrations/0001-*; do
            if [ -e "$migration/run.sh" ] && [ ! -e "$migration/.done" ]; then
                "$migration/run.sh" >"$migration/run.log" 2>&1 && touch "$migration/.done"
            fi
        done
        cfg=RetroArch/.retroarch/retroarch.cfg
        grep -q '^audio_driver =' "$cfg" || echo 'audio_driver = "audioio"' >>"$cfg"
        grep -q '^input_menu_toggle_gamepad_combo =' "$cfg" || echo 'input_menu_toggle_gamepad_combo = "4"' >>"$cfg"
        grep -q '^network_cmd_enable =' "$cfg" || echo 'network_cmd_enable = "false"' >>"$cfg"
        if [ "$CHAM_TREE" = 1 ]; then
            exec /bin/sh /checkpoint.sh /cham-snap/bin/dash -c 'while LD_PRELOAD=/miyoo.so .allium/bin/allium-launcher; do sleep .3; done'
        fi
        while LD_PRELOAD=/miyoo.so .allium/bin/allium-launcher; do sleep .3; done
        exit 1
fi
if [ "$CHAMELEON" = spruce ]; then
    unset CHAMELEON
    SD=/mnt/SDCARD
    export PLATFORM=Flip PLATFORM_FAMILY=tina-stock PYTHONHOME=$SD/spruce/flip
    export PYTHONUNBUFFERED=1 PYSDL2_DLL_PATH=$SD/App/PyUI/dll FILE_WATCH_EVENT_TYPE=POLLING
    export PATH=$SD/spruce/flip/bin:$SD/spruce/bin64:/usr/bin:/bin
    export LD_LIBRARY_PATH=$SD/spruce/flip/lib:/usr/lib:/lib
    if [ "$CHAM_GL" = 1 ]; then enable_gpu; fi
    mkdir -p /usr/miyoo/bin /userdata/cfg /appconfigs /config "$SD/Saves/spruce" /sys/class/backlight/backlight /sys/class/gpio
    ln -sfn python3.10 "$PYTHONHOME/bin/MainUI"
    for i in 0 2 5; do [ -p /dev/input/event$i ] || mkfifo /dev/input/event$i; done
    exec 5<>/dev/input/event0
    exec 6<>/dev/input/event2
    cd /usr/miyoo/bin || exit 2
    mkdir -p /sys/class/drm/card0-HDMI-A-1 /tmp/miyoo_inputd
    echo disconnected >/sys/class/drm/card0-HDMI-A-1/status
    RA_CONF="$SD/Saves/ra-configs/retroarch-Flip.cfg"
    [ -s "$RA_CONF" ] || cp "$SD/RetroArch/platform/retroarch-Flip.cfg.bak" "$RA_CONF"
    setup_sdl
    sed -i 's/^menu_driver = .*/menu_driver = "rgui"/' "$RA_CONF"
    if [ ! -f /root/.spruce-sdl ]; then
        if [ -f "$SD/App/PortMaster/portmaster.7z" ] && [ ! -d "$SD/Persistent/portmaster" ]; then
            mkdir -p "$SD/Persistent" "$SD/Roms/PORTS"
            /usr/bin/7zz x -y -o"$SD/Persistent" "$SD/App/PortMaster/portmaster.7z" >/tmp/portmaster-install.log &&
                chmod -R +x "$SD/Persistent/portmaster"
        fi
        cfg="$SD/Saves/spruce/spruce-config.json"
        jq '.menuOptions."In-Game Menu Settings".raInGameMenu.selected="False"' "$cfg" >/tmp/spruce.json &&
            cp /tmp/spruce.json "$cfg" && touch /root/.spruce-sdl
    fi
    rm -f /tmp/cmd_to_run.sh
    if [ "$CHAM_TREE" = 1 ]; then exec /bin/sh /checkpoint.sh /usr/bin/bash "$SD/spruce/scripts/principal.sh"; fi
    exec /bin/sh "$SD/spruce/scripts/principal.sh"
fi
if [ -n "$CHAMELEON" ]; then
    SD=/mnt/SDCARD
    if [ "$CHAMELEON" = my282 ]; then
        : >/etc/ld.so.preload
        export SDL_DYNAMIC_API=/sdl32.so
        mkdir -p /sys/class/power_supply/usb
        ln -sfn /sys/class/power_supply/axp2202-usb/online /sys/class/power_supply/usb/online
        for i in 0 3; do [ -p /dev/input/event$i ] || mkfifo /dev/input/event$i; done
        cd "$SD/.system/my282/paks/MinUI.pak" || exit 2
        # Keep the image launch loop and omit the board clock, network and power commands.
        sed '/^reclock()/,/^keymon[.]elf/d; /^[[:space:]]*reclock$/d; /^shutdown$/d' ./launch.sh >./android.sh || exit 2
        if [ "$CHAM_TREE" = 1 ]; then exec /bin/sh /checkpoint.sh /cham-snap/bin/dash ./android.sh; fi
        exec /bin/sh ./android.sh
    fi
    if [ "$CHAMELEON" = rgb30 ]; then
        SD=/storage/roms
        if [ "$CHAM_TREE" = 1 ]; then export DMTCP_PLUGIN=/rgb30.so; fi
        # Both RGB30 executables list RGA but import no RGA symbols. SDL supplies video.
        ln -sfn /rgb30.so /usr/lib/librga.so.2
    fi
    if [ "$CHAMELEON" = h700 ]; then
        if [ "$CHAM_GL" = 1 ]; then echo /mixer.so; else echo /h700.so; fi >>/etc/ld.so.preload
        SD=/mnt/sdcard
        ln -sfn /mnt/sdcard /mnt/SDCARD
    fi
    cd "$SD/.system/$CHAMELEON/paks/MinUI.pak" || exit 2
    if [ "$CHAMELEON" = h700 ] && [ "$CHAM_GL" = 1 ]; then
        sed 's|^export LD_LIBRARY_PATH="|export LD_LIBRARY_PATH="/gpu:|' ./launch.sh >./android.sh || exit 1
        if [ "$CHAM_TREE" = 1 ]; then
            exec /bin/sh /checkpoint.sh /usr/bin/bash ./android.sh
        fi
        exec /bin/sh ./android.sh
    fi
    if [ "$CHAM_TREE" = 1 ]; then
        exec /bin/sh /checkpoint.sh /usr/bin/bash ./launch.sh
    fi
    if [ -n "$CHAM_SESSION" ]; then
        sed '/^EXEC_PATH=/i export PATH=/cham-snap/bin:$PATH' ./launch.sh >./session.sh || exit 1
        if [ "$RESTORE" = 1 ]; then
            rm -f /tmp/next
            /bin/sh /checkpoint.sh restore || exit 1
        fi
        exec /bin/sh ./session.sh
    fi
    exec /bin/sh ./launch.sh
fi
mkdir -p /dev/shm/portmaster
rm -f /dev/shm/portmaster/pm_input /dev/shm/portmaster/pm_done
mkdir -p /mnt/mmc/ROMS/Ports
if [ ! -x /usr/bin/retroarch ]; then
    . /opt/muos/script/var/emulator.sh
    RA=/opt/muos/share/emulator/retroarch/retroarch-rg
    INSTALL_BIN "$RA" "$RA.md5" /usr/bin/retroarch
fi
mkdir -p /mnt/mmc/MUOS/log /mnt/mmc/MUOS/pickles /mnt/mmc/MUOS/save /mnt/mmc/MUOS/state
if [ ! -s /run/muos/storage/info/manifest/assign.json ]; then
    /opt/muos/script/system/assign.sh -p
    /opt/muos/script/device/control.sh
fi
mkdir -p /root/.config
mkdir -p /run/muos/storage/save/file /run/muos/storage/save/state /run/muos/storage/screenshot
ln -sfn /opt/muos/share/emulator/retroarch /root/.config/retroarch
ln -sfn /opt/muos/share/info/config/retroarch.cfg /opt/muos/share/emulator/retroarch/retroarch.cfg
RA_CONF=/opt/muos/share/info/config/retroarch.cfg
if [ -f "$RA_CONF" ] && [ ! -f /root/.chameleon-sdl ]; then
    setup_sdl && touch /root/.chameleon-sdl
fi
cd /
if [ "$CHAM_TREE" = 1 ]; then
    sed 's|/opt/muos/script/mux/launch.sh|/usr/bin/bash /cham-snap/launch.sh|' /opt/muos/script/mux/frontend.sh >/cham-snap/frontend.sh || exit 1
    sed 's|RUN_CONTENT env PICKLES_SYSTEM="$ASSIGN" "$LAUNCH_EXEC"|PICKLES_SYSTEM="$ASSIGN" RUN_CONTENT /usr/bin/bash "$LAUNCH_EXEC"|' /opt/muos/script/mux/launch.sh >/cham-snap/launch.sh || exit 1
    exec /bin/sh /checkpoint.sh /usr/bin/bash /cham-snap/frontend.sh launcher
fi
if [ -n "$CHAM_SESSION" ]; then
    export PATH=/cham-snap/bin:$PATH
    if [ "$RESTORE" = 1 ]; then
        /bin/sh /checkpoint.sh restore || exit 1
    fi
fi
exec /opt/muos/script/mux/frontend.sh launcher
