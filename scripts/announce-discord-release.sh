#!/usr/bin/env bash
set -euo pipefail

: "${DISCORD_WEBHOOK_URL:?DISCORD_WEBHOOK_URL is required}"
: "${GH_TOKEN:?GH_TOKEN is required}"
: "${RELEASE_ID:?RELEASE_ID is required}"
: "${REPOSITORY:?REPOSITORY is required}"

: "${RELEASE_TAG:?RELEASE_TAG is required}"
: "${RELEASE_PRODUCT:?RELEASE_PRODUCT is required}"
cf_dir="$(mktemp -d)"
trap 'rm -rf "$cf_dir"' EXIT
case "$RELEASE_PRODUCT" in
  time) matrix_path="${MATRIX_PATH:-scripts/release-matrix.json}" ;;
  monitor|core|guide|debug|standalone)
    matrix_path="$cf_dir/targets"
    jq -e --arg id "$RELEASE_PRODUCT" --slurpfile split scripts/split-release.json '
      (($split[0].products[], $split[0].standalone) | select(.id == $id)) as $mod |
      map({id, loader, minecraftVersion, modName: $mod.stem,
           curseProjectId: $mod.curseProjectId, curseSlug: $mod.curseSlug,
           modrinthProjectId: $mod.modrinthProjectId})
    ' scripts/release-matrix.json >"$matrix_path" || exit 1 ;;
  *) exit 1 ;;
esac
expected_jars="$(jq length "$matrix_path")"
release_json=
jar_count=0

for attempt in {1..12}; do
  release_json="$(gh api "repos/$REPOSITORY/releases/$RELEASE_ID")"
  # Older releases have no marker and must still supply the full matrix.
  marker="$(jq -r '.body // ""' <<<"$release_json" | grep -oE '<!-- release-targets: [a-z0-9.,-]+ -->' || true)"
  if [[ -n "$marker" ]]; then
    expected_jars="$(awk -F, '{print NF}' <<<"$marker")"
  fi
  jar_count="$(jq '[.assets[] | select(.name | endswith(".jar"))] | length' <<<"$release_json")"
  if ((jar_count == expected_jars)); then
    break
  fi
  sleep 5
done

if ((jar_count != expected_jars)); then
  echo "Expected $expected_jars JARs, found $jar_count; announcement not sent." >&2
  exit 1
fi

if [[ "$(jq -r '.tag_name' <<<"$release_json")" != "$RELEASE_TAG" ]]; then
  echo "Release tag changed; announcement not sent." >&2
  exit 1
fi

while IFS= read -r pid; do
  [[ -z "$pid" ]] && continue
  if ! cf_resp="$(curl --silent --show-error --fail-with-body "https://api.cfwidget.com/minecraft/mc-mods/$pid")"; then
    echo "CurseForge lookup failed for project $pid; continuing without exact CF links." >&2
    continue
  fi
  printf '%s' "$cf_resp" >"$cf_dir/$pid.json"
done < <(jq -r '.[].curseProjectId // empty' "$matrix_path" | sort -u)

export MATRIX_PATH="$matrix_path"
export CF_DIR="$cf_dir"

if ! announcement="$(python3 -c '
import json, os, re, sys
from urllib.parse import urlsplit

release = json.load(sys.stdin)
matrix_path = os.environ.get("MATRIX_PATH", "scripts/release-matrix.json")
cf_dir = os.environ.get("CF_DIR", "")
try:
    with open(matrix_path, encoding="utf-8") as fh:
        matrix = json.load(fh)
except (OSError, ValueError):
    matrix = []
if not isinstance(matrix, list):
    matrix = []

cf_files, cf_projects = {}, {}
if cf_dir and os.path.isdir(cf_dir):
    for fn in os.listdir(cf_dir):
        if not fn.endswith(".json"):
            continue
        try:
            with open(os.path.join(cf_dir, fn), encoding="utf-8") as fh:
                data = json.load(fh)
        except (OSError, ValueError):
            continue
        for item in data.get("files", []) or []:
            file_name, url = item.get("name"), item.get("url")
            if file_name and url:
                cf_files[file_name] = url
        proj = (data.get("urls") or {}).get("curseforge")
        pid, _ = os.path.splitext(fn)
        if proj and pid:
            cf_projects[pid] = proj.rstrip("/") + "/files/all"

def match_entry(asset_name):
    for entry in matrix:
        if not isinstance(entry, dict):
            continue
        mod = entry.get("modName")
        loader = entry.get("loader")
        mc = entry.get("minecraftVersion")
        if not (mod and loader and mc):
            continue
        prefix, suffix = mod + "-", "-" + loader + "-" + mc + ".jar"
        if asset_name.startswith(prefix) and asset_name.endswith(suffix):
            version = asset_name[len(prefix):-len(suffix)]
            parts = version.split(".")
            if len(parts) == 3 and all(part.isdigit() for part in parts):
                return entry, version, loader, mc
    return None, None, None, None

product = os.environ["RELEASE_PRODUCT"]
tag_version = release["tag_name"].rsplit("-", 1)[-1]
targets = set()
rows = []
body = release.get("body") or ""
expected = {entry["id"] for entry in matrix}
if "<!-- release-targets:" in body:
    markers = re.findall(r"<!-- release-targets: ([a-z0-9.,-]+) -->", body)
    if len(markers) != 1 or body.count("<!-- release-targets:") != 1:
        raise SystemExit("Invalid release target marker")
    selected = markers[0].split(",")
    if len(set(selected)) != len(selected) or not set(selected) <= expected:
        raise SystemExit("Unexpected release targets")
    expected = set(selected)
    body = body.replace("<!-- release-targets: " + markers[0] + " -->", "").rstrip()
# Older releases used a visible paragraph to signal the same choice.
skip_marker = "<!-- skip-modrinth -->"
modrinth_skipped = skip_marker in body or "## Availability\n\nThis release is available on GitHub and CurseForge. Modrinth was skipped." in body
if skip_marker in body:
    body = body.replace(skip_marker, "").rstrip()
for asset in release["assets"]:
    asset_name = asset.get("name", "")
    if not asset_name.endswith(".jar"):
        continue
    row = "[" + asset_name + "](" + asset.get("browser_download_url", "") + ")"
    entry, version, loader, mc = match_entry(asset_name)
    if not entry or entry["id"] in targets or (product != "time" and version != tag_version):
        raise SystemExit("Unexpected or duplicate JAR: " + asset_name + "; announcement not sent.")
    targets.add(entry["id"])
    cf_url, mr_url = None, None
    mr_id = entry.get("modrinthProjectId")
    if not modrinth_skipped and mr_id:
        mr_url = "https://modrinth.com/mod/" + str(mr_id) + "/version/" + version + "-" + loader + "-" + mc
    cf_url = cf_files.get(asset_name) or cf_projects.get(str(entry.get("curseProjectId")))
    if not cf_url:
        cf_url = "https://www.curseforge.com/minecraft/mc-mods/" + entry.get("curseSlug", entry["modName"]) + "/files/all"
    links = []
    if cf_url:
        links.append("[CF](" + cf_url + ")")
    if mr_url:
        links.append("[MR](" + mr_url + ")")
    if links:
        row += " (" + ", ".join(links) + ")"
    rows.append(row)

if targets != expected:
    raise SystemExit("Release assets do not match the approved targets")
name = release.get("name") or release["tag_name"]
label = "Issues Monitor" if product == "monitor" else "Time [Standalone]" if product == "standalone" else product.title()
heading = "AE2 Crafting " + label + " " + (name if product == "time" else tag_version)
content = "**" + heading + "**\n" + release["html_url"] + "\n\n"
image_line = re.compile(r"(?m)^!\[[^\]\r\n]*\]\((https?://[^\s)\r\n]+)\)[ \t]*(?:\r?\n|$)")
images = image_line.findall(body)
if len(images) > 1:
    raise SystemExit("Discord announcement has more than one image; announcement not sent.")
image_url = images[0] if images else None
image_name = None
if image_url:
    image_name = os.path.basename(urlsplit(image_url).path)
    if not re.fullmatch(r"[A-Za-z0-9._-]+\.(?:png|jpe?g|gif|webp)", image_name, re.IGNORECASE):
        raise SystemExit("Discord release image needs a safe PNG, JPEG, GIF, or WebP filename; announcement not sent.")
    body = image_line.sub("", body).rstrip()
if body:
    content += body + "\n\n"
content += "**JAR downloads**\n" + "\n".join(rows)
units = len(content.encode("utf-16-le")) // 2
if units > 2000:
    raise SystemExit(f"Discord announcement is {units} UTF-16 units; limit is 2000 and announcement was not sent.")
print(json.dumps({
    "payload": {"content": content, "allowed_mentions": {"parse": []}, "flags": 4},
    "image_url": image_url,
    "image_name": image_name,
}))
' <<<"$release_json")"; then
  exit 1
fi

separator='?'
[[ "$DISCORD_WEBHOOK_URL" == *\?* ]] && separator='&'
payload="$(jq -c '.payload' <<<"$announcement")"
image_url="$(jq -r '.image_url // empty' <<<"$announcement")"
image_name="$(jq -r '.image_name // empty' <<<"$announcement")"

if [[ -n "$image_url" ]]; then
  image_path="$cf_dir/$image_name"
  if ! curl --location --silent --show-error --fail-with-body --output "$image_path" "$image_url"; then
    echo "Discord release image download failed; announcement not sent." >&2
    exit 1
  fi
  if ! response="$(curl --silent --show-error --fail-with-body \
    --form-string "payload_json=$payload" \
    -F "files[0]=@$image_path;filename=$image_name" \
    "${DISCORD_WEBHOOK_URL}${separator}wait=true")"; then
    printf '%s\n' "$response" >&2
    echo "Discord message failed; inspect delivery before retrying." >&2
    exit 1
  fi
else
  if ! response="$(curl --silent --show-error --fail-with-body \
    -H "Content-Type: application/json" \
    --data-binary "$payload" \
    "${DISCORD_WEBHOOK_URL}${separator}wait=true")"; then
    printf '%s\n' "$response" >&2
    echo "Discord message failed; inspect delivery before retrying." >&2
    exit 1
  fi
fi
if ! message_id="$(jq -er '.id | strings | select(test("^[0-9]+$"))' <<<"$response")"; then
  echo "Discord message has no confirmed message ID; inspect delivery before retrying." >&2
  exit 1
fi
echo "Discord announcement complete: message $message_id"
