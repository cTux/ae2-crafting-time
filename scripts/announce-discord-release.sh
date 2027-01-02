#!/usr/bin/env bash
set -euo pipefail

: "${DISCORD_WEBHOOK_URL:?DISCORD_WEBHOOK_URL is required}"
: "${GH_TOKEN:?GH_TOKEN is required}"
: "${RELEASE_ID:?RELEASE_ID is required}"
: "${REPOSITORY:?REPOSITORY is required}"

: "${RELEASE_TAG:?RELEASE_TAG is required}"
: "${RELEASE_PRODUCT:?RELEASE_PRODUCT is required}"
work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT
case "$RELEASE_PRODUCT" in
  time) matrix_path="${MATRIX_PATH:-scripts/release-matrix.json}" ;;
  monitor|core|guide|debug)
    matrix_path="$work_dir/targets"
    jq -e --arg id "$RELEASE_PRODUCT" --slurpfile split scripts/split-release.json '
      ($split[0].products[] | select(.id == $id)) as $mod |
      map(select(.products == null or (.products | index($id)))) |
      map({id, loader, loaderName, minecraftVersion, modName: $mod.stem, curseSlug: $mod.curseSlug})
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

export MATRIX_PATH="$matrix_path"

if ! announcement="$(python3 -c '
import json, os, re, sys
from urllib.parse import urlsplit

release = json.load(sys.stdin)
with open(os.environ["MATRIX_PATH"], encoding="utf-8") as fh:
    matrix = json.load(fh)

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
patch = bool(re.search(r"-patch-[0-9a-f]{12}$", release["tag_name"]))
targets = set()
downloads = {}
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
skip_marker = "<!-- skip-modrinth -->"
if skip_marker in body:
    body = body.replace(skip_marker, "").rstrip()
for asset in release["assets"]:
    asset_name = asset.get("name", "")
    if not asset_name.endswith(".jar"):
        continue
    entry, version, loader, mc = match_entry(asset_name)
    if not entry or entry["id"] in targets or (not patch and product != "time" and version != tag_version):
        raise SystemExit("Unexpected or duplicate JAR: " + asset_name + "; announcement not sent.")
    targets.add(entry["id"])
    label = entry.get("loaderName") or loader.title()
    downloads.setdefault(label, []).append((mc, version, asset["browser_download_url"]))

if targets != expected:
    raise SystemExit("Release assets do not match the approved targets")
rows = []
for loader, versions in sorted(downloads.items()):
    versions.sort(key=lambda item: tuple(map(int, item[0].split("."))), reverse=True)
    links = " · ".join(f"[{mc} · v{version}]({url})" if patch else f"[{mc}]({url})"
                       for mc, version, url in versions)
    rows.append(f"**{loader}** Â· {links}")
slug = matrix[0].get("curseSlug", matrix[0]["modName"])
rows.append(f"[CurseForge](https://www.curseforge.com/minecraft/mc-mods/{slug}/files/all)")
embed = {"title": "JAR downloads", "description": "\n".join(rows)}
if len(embed["description"].encode("utf-16-le")) // 2 > 4096:
    raise SystemExit("Discord download embed exceeds 4096 UTF-16 units; announcement not sent.")

name = release.get("name") or release["tag_name"]
label = "Issues Monitor" if product == "monitor" else product.title()
heading = "AE2 Crafting " + label + " " + ("patches" if patch else name if product == "time" else tag_version)
content = "**" + heading + "**\n<" + release["html_url"] + ">"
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
    embed["image"] = {"url": "attachment://" + image_name}
if body:
    content += "\n\n" + body
units = len(content.encode("utf-16-le")) // 2
if units > 2000:
    raise SystemExit(f"Discord announcement is {units} UTF-16 units; limit is 2000 and announcement was not sent.")
print(json.dumps({
    "payload": {"content": content, "allowed_mentions": {"parse": []}, "embeds": [embed]},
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
  image_path="$work_dir/$image_name"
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
