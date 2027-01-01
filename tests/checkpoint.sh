#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
mkdir "$dir/bin" "$dir/state"
cc -Wall -Werror waitgpu.c -o "$dir/bin/waitgpu"
sed "s|/cham-snap|$dir|g" checkpoint.sh >"$dir/checkpoint"
cd "$dir"
export CHAM_TREE=1
echo 37402 >port
cat >bin/dmtcp_command <<'SCRIPT'
#!/bin/sh
case "$3" in
    -l) cat clients.test >&2 ;;
    -bc) test -f freeze && touch called && test ! -f fail ;;
    *) exit 2 ;;
esac
SCRIPT
chmod +x bin/dmtcp_command
reject(){
    if sh checkpoint save; then exit 1; fi
    test ! -f freeze
}
echo 'No clients' >clients.test
reject
echo '1, bash[40000:142]@localhost, WorkerState::RUNNING,' >clients.test
echo '2, retroarch[41000:145]@localhost, WorkerState::RUNNING,' >>clients.test
printf F >vk-41000
reject
printf S >vk-41000
reject
test ! -f called
echo '3, launcher[42000:146]@localhost, WorkerState::RUNNING,' >>clients.test
printf R >vk-41000
printf R >vk-42000
(
    for n in $(seq 1 100); do
        if [ -f freeze ]; then
            printf S >vk-41000
            printf F >vk-42000
            exit 0
        fi
        sleep .02
    done
    exit 1
) &
writer=$!
reject
wait "$writer"
test ! -f called
test ! -f state/expect-vk-41000
printf R >vk-41000
printf R >vk-42000
(
    for n in $(seq 1 100); do
        if [ -f freeze ]; then
            printf S >vk-41000
            sleep .06
            printf S >vk-42000
            exit 0
        fi
        sleep .02
    done
    exit 1
) &
writer=$!
sh checkpoint save
wait "$writer"
test -f freeze && test -f called || exit 1
test -f state/expect-vk-41000
test -f state/expect-vk-42000
test ! -e state/expect-vk-40000
rm freeze called vk-41000 vk-42000
touch fail
reject
test -f called
echo 'Checkpoint control tests passed'
