#!/bin/sh
export PATH=/bin:/usr/bin:/sbin:/usr/sbin HOME=/root XDG_RUNTIME_DIR=/run
echo /panel.so >/etc/ld.so.preload
export LD_LIBRARY_PATH=/opt/muos/frontend/lib:/usr/lib:/lib
export SDL_VIDEO_DRIVER=dummy SDL_AUDIO_DRIVER=dummy SDL_RENDER_DRIVER=software
export SDL_VIDEODRIVER=dummy SDL_AUDIODRIVER=dummy
export SDL_DYNAMIC_API=/sdl2.so
ln -sfn /proc/self/fd /dev/fd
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
input_exit_emulator = "nul"
video_fullscreen_x = "640"
video_fullscreen_y = "480"
video_threaded = "false"
video_shader_enable = "false"
CFG
    awk 'NR==FNR{seen[$1]=1; print; next} !($1 in seen)' /tmp/chameleon.cfg "$RA_CONF" >/tmp/retro.cfg &&
        cp /tmp/retro.cfg "$RA_CONF" && touch /root/.chameleon-sdl
fi
cd /
exec /opt/muos/script/mux/frontend.sh launcher
