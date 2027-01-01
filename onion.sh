#!/bin/sh
SD=/mnt/SDCARD
while true; do
    rm -f cmd_to_run.sh /tmp/playing
    ONION_SWITCH=1 LD_PRELOAD=/miyoo.so gameSwitcher || exit 1
    [ -s cmd_to_run.sh ] || exit 0
    script=$(cut -d '"' -f2 cmd_to_run.sh)
    rom=$(cut -d '"' -f4 cmd_to_run.sh)
    case "$script" in "$SD"/Emu/*/launch.sh) ;; *) exit 2 ;; esac
    case "$rom" in "$SD"/Roms/*/*) ;; *) exit 2 ;; esac
    key=$(basename "$(dirname "$script")")
    printf '%s-%s\n' "$key" "$(basename "$rom")" >/tmp/playing
    (export LD_PRELOAD=/miyoo.so; /bin/sh "$script" "$rom") >/tmp/game.log 2>&1
    rm -f /tmp/playing
    sleep .3
done
