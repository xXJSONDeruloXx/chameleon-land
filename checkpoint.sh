#!/bin/sh
export DMTCP_TMPDIR=/tmp DMTCP_CHECKPOINT_DIR=/cham-snap/state DMTCP_COORD_HOST=127.0.0.1
export SDL_HIDAPI_UDEV=0 SDL_JOYSTICK_DISABLE_UDEV=1
export PATH=/cham-snap/bin:$PATH
port=/cham-snap/port
case "$1" in
    save)
        [ -s "$port" ] || exit 1
        exec /cham-snap/bin/dmtcp_command -p "$(cat "$port")" -bc ;;
    restore)
        rm -f "$port"
        exec /cham-snap/bin/dmtcp_restart --new-coordinator --port-file "$port" /cham-snap/state/ckpt_*.dmtcp ;;
esac
rm -f "$port"
/cham-snap/bin/dmtcp_launch --new-coordinator --port-file "$port" --no-gzip "$@"
rc=$?
rm -f "$port"
exit "$rc"
