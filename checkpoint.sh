#!/bin/sh
export DMTCP_TMPDIR=/tmp DMTCP_CHECKPOINT_DIR=/cham-snap/state DMTCP_COORD_HOST=127.0.0.1
export SDL_HIDAPI_UDEV=0 SDL_JOYSTICK_DISABLE_UDEV=1
export PATH=/cham-snap/bin:$PATH
port=/cham-snap/port
case "$1" in
    save)
        [ -s "$port" ] || exit 1
        p=$(cat "$port")
        if [ "$CHAM_TREE" = 1 ]; then
            trap 'rm -f /cham-snap/freeze' EXIT
            dmtcp_command -p "$p" -l >/cham-snap/clients 2>&1 || exit 1
            grep -q 'WorkerState::RUNNING' /cham-snap/clients || exit 1
            set --
            for id in $(sed -n 's/.*\[\([0-9]*\):[0-9]*\]@.*/\1/p' /cham-snap/clients); do
                marker=/cham-snap/vk-$id
                if [ -f "$marker" ]; then
                    [ "$(cat "$marker")" = R ] || exit 1
                fi
                set -- "$@" "$marker"
            done
            touch /cham-snap/freeze || exit 1
            [ "$#" -gt 0 ] && /cham-snap/bin/waitgpu "$@" || exit 1
            for marker do
                if [ -f "$marker" ]; then
                    [ "$(cat "$marker")" = S ] || exit 1
                    touch "$DMTCP_CHECKPOINT_DIR/expect-${marker##*/}" || exit 1
                fi
            done
        fi
        dmtcp_command -p "$p" -bc || exit 1
        if [ "$CHAM_TREE" = 1 ]; then
            trap - EXIT
        fi
        exit 0 ;;
    restore)
        rm -f "$port"
        exec /cham-snap/bin/dmtcp_restart --new-coordinator --port-file "$port" /cham-snap/state/ckpt_*.dmtcp ;;
esac
rm -f "$port"
/cham-snap/bin/dmtcp_launch --new-coordinator --port-file "$port" --no-gzip "$@"
rc=$?
rm -f "$port"
exit "$rc"
