#!/bin/sh
export PATH=/bin:/usr/bin:/sbin:/usr/sbin HOME=/root XDG_RUNTIME_DIR=/run
echo /panel.so >/etc/ld.so.preload
export LD_LIBRARY_PATH=/opt/muos/frontend/lib:/usr/lib:/lib
export SDL_VIDEO_DRIVER=dummy SDL_AUDIO_DRIVER=dummy SDL_RENDER_DRIVER=software
export SDL_VIDEODRIVER=dummy SDL_AUDIODRIVER=dummy
export SDL_DYNAMIC_API=/sdl2.so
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
if [ "$CHAMELEON" = spruce ]; then
    unset CHAMELEON
    SD=/mnt/SDCARD
    export PLATFORM=Flip PLATFORM_FAMILY=tina-stock PYTHONHOME=$SD/spruce/flip
    export PYTHONUNBUFFERED=1 PYSDL2_DLL_PATH=$SD/App/PyUI/dll FILE_WATCH_EVENT_TYPE=POLLING
    export PATH=$SD/spruce/flip/bin:$SD/spruce/bin64:/usr/bin:/bin
    export LD_LIBRARY_PATH=$SD/spruce/flip/lib:/usr/lib:/lib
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
        cfg="$SD/Saves/spruce/spruce-config.json"
        jq '.menuOptions."In-Game Menu Settings".raInGameMenu.selected="False"' "$cfg" >/tmp/spruce.json &&
            cp /tmp/spruce.json "$cfg" && touch /root/.spruce-sdl
    fi
    rm -f /tmp/cmd_to_run.sh
    exec /bin/sh "$SD/spruce/scripts/principal.sh"
fi
if [ -n "$CHAMELEON" ]; then
    SD=/mnt/SDCARD
    if [ "$CHAMELEON" = rgb30 ]; then
        SD=/storage/roms
        # Both RGB30 executables list RGA but import no RGA symbols. SDL supplies video.
        ln -sfn /rgb30.so /usr/lib/librga.so.2
    fi
    if [ "$CHAMELEON" = h700 ]; then
        echo /h700.so >>/etc/ld.so.preload
        SD=/mnt/sdcard
        ln -sfn /mnt/sdcard /mnt/SDCARD
    fi
    cd "$SD/.system/$CHAMELEON/paks/MinUI.pak" || exit 2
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
exec /opt/muos/script/mux/frontend.sh launcher
