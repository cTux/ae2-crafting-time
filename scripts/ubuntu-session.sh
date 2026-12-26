#!/usr/bin/env bash
# Run as root only in the private distro. Keep the client unprivileged.
set -euo pipefail
[[ ${WSL_DISTRO_NAME:-} == Codex-Weaselway ]] || exit 1
runner=$(dirname "$0")/ubuntu-smoke.py
home=/home/codex/.local/share/ae2ct
desktop=weaselway-session.service
qa=(runuser -u codex -- /usr/local/bin/qa run)

# Serialize startup and shutdown as well as the client, across worktrees.
exec 9>/run/ae2ct-session.lock
flock -n 9 || { echo 'Another smoke session is running' >&2; exit 1; }

cleanup() {
    local status=$?
    trap - EXIT
    if systemctl is-active --quiet "$desktop"; then
        # Manual clients use this lock too. Hold it until stop completes.
        exec 8<"$home/client.lock"
        if flock -n 8 && clients=$("${qa[@]}" hyprctl -j clients) &&
            [[ ${clients//[[:space:]]/} == '[]' ]]; then
            systemctl stop "$desktop"
        else
            echo 'Cannot confirm the desktop is idle. Leaving it running.' >&2
            exit 1
        fi
    fi
    exit "$status"
}

if ! systemctl is-active --quiet "$desktop"; then
    runuser -u codex -- touch "$home/client.lock"
    trap cleanup EXIT
    trap 'exit 130' INT
    trap 'exit 143' TERM
    trap 'exit 129' HUP
fi
/usr/local/sbin/qa-start
"${qa[@]}" "$home/py/bin/python" "$runner" "$@"
