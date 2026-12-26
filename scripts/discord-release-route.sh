#!/usr/bin/env bash
set -euo pipefail

# Only fixed secret names may reach the workflow's secrets lookup.
case "$1" in
  release-*)         product=time;    webhook=DISCORD_RELEASE_WEBHOOK_URL ;;
  standalone-release-*) product=standalone; webhook=DISCORD_RELEASE_WEBHOOK_URL ;;
  monitor-release-*) product=monitor; webhook=DISCORD_MONITOR_RELEASE_WEBHOOK_URL ;;
  core-release-*)    product=core;    webhook=DISCORD_CORE_RELEASE_WEBHOOK_URL ;;
  guide-release-*)   product=guide;   webhook=DISCORD_GUIDE_RELEASE_WEBHOOK_URL ;;
  debug-release-*)   product=debug;   webhook=DISCORD_DEBUG_RELEASE_WEBHOOK_URL ;;
  *) exit 0 ;;
esac
[[ "$1" =~ ^([a-z]+-)?release-[0-9]+\.[0-9]+\.[0-9]+$ ]] || exit 0
printf 'product=%s\nwebhook=%s\n' "$product" "$webhook"
