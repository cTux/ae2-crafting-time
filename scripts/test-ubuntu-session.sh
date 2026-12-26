#!/usr/bin/env bash
# Integration test for the idle private distro only. Do not start Minecraft.
set -euo pipefail
[[ ${WSL_DISTRO_NAME:-} == Codex-Weaselway && $EUID == 0 ]]
desktop=weaselway-session.service
if systemctl is-active --quiet "$desktop"; then
    echo "An existing session must be left alone" >&2
    exit 1
fi
stage=$(mktemp -d)
trap 'rm -rf -- "$stage"' EXIT
chmod 755 "$stage"
cp "$(dirname "$0")/ubuntu-session.sh" "$stage/"
cat >"$stage/ubuntu-smoke.py" <<'PY'
import os, sys, signal
assert os.geteuid() != 0 and os.environ["HYPRLAND_INSTANCE_SIGNATURE"]
if sys.argv[1] == "cancel":
    os.kill(os.getpid(), signal.SIGINT)
sys.exit(int(sys.argv[1]))
PY
session() { bash "$stage/ubuntu-session.sh" "$1"; }
stopped() {
    if systemctl is-active --quiet "$desktop"; then
        echo "Desktop still running" >&2
        exit 1
    fi
}
session 0
stopped
session 23 && exit 1 || [[ $? == 23 ]]
stopped
session cancel && exit 1 || [[ $? == 130 ]]
stopped
(
    exec 7>/run/ae2ct-session.lock
    flock -n 7
    session 0 && exit 1 || [[ $? == 1 ]]
)
stopped
/usr/local/sbin/qa-start
trap 'systemctl stop "$desktop"; rm -rf -- "$stage"' EXIT
session 0
systemctl is-active --quiet "$desktop"
echo 'Private desktop lifecycle passed'
