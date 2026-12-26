#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
test_dir="$(mktemp -d)"
trap 'rm -rf "$test_dir"' EXIT

cat >"$test_dir/matrix.json" <<'JSON'
[
  {"id": "test-forge", "modName": "ae2-crafting-time", "loader": "forge", "minecraftVersion": "1.20.1", "modrinthProjectId": "MR123", "curseProjectId": "CF123"},
  {"id": "test-fabric", "modName": "ae2-crafting-time", "loader": "fabric", "minecraftVersion": "1.20.1", "modrinthProjectId": "MR123", "curseProjectId": "CF123"}
]
JSON
cat >"$test_dir/cfwidget.json" <<'JSON'
{"urls": {"curseforge": "https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time"},
 "files": [
   {"name": "ae2-crafting-time-1.1.1-forge-1.20.1.jar", "url": "https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/111"},
   {"name": "ae2-crafting-time-1.1.1-fabric-1.20.1.jar", "url": "https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/222"}
 ]}
JSON
gh() { cat "$test_dir/release.json"; }
sleep() { :; }
curl() {
  local payload='' url='' output='' attachment=''
  while (($#)); do
    case "$1" in
      --data-binary) payload="$2"; shift ;;
      --output) output="$2"; shift ;;
      -F)
        if [[ "$2" == payload_json=* ]]; then
          payload="${2#payload_json=}"
          payload="${payload%%;*}"
        elif [[ "$2" == files\[0\]=* ]]; then
          attachment="$2"
        fi
        shift
        ;;
      --form-string)
        if [[ "$2" == payload_json=* ]]; then
          payload="${2#payload_json=}"
        fi
        shift
        ;;
      https://*) url="$1" ;;
    esac
    shift
  done
  if [[ "$url" == *'api.cfwidget.com'* ]]; then
    cat "$test_dir/cfwidget.json"
    return 0
  fi
  if [[ "$url" == *'/locked-en-us.png' ]]; then
    [[ -n "$output" ]] || return 1
    printf 'fixture image' >"$output"
    printf '%s\n' "$url" >>"$test_dir/downloads.txt"
    return 0
  fi
  [[ "$url" == *'wait=true' ]] || return 1
  printf '%s\n' "$payload" >>"$test_dir/payloads.jsonl"
  [[ -z "$attachment" ]] || printf '%s\n' "$attachment" >>"$test_dir/attachments.txt"
  local count
  count="$(wc -l <"$test_dir/payloads.jsonl")"
  if [[ "$count" -eq "${fail_at:-0}" ]]; then
    echo '{"message":"test failure"}'
    return 22
  fi
  if [[ "$count" -eq "${unconfirmed_at:-0}" ]]; then
    echo '{}'
  else
    printf '{"id":"%s"}\n' "$count"
  fi
}

export DISCORD_WEBHOOK_URL=https://discord.example/webhook
export GH_TOKEN=test-token
export RELEASE_ID=1
export RELEASE_PRODUCT=time RELEASE_TAG=release-1.1.1
cd "$root"
check_route() {
  local route
  route="$(bash scripts/discord-release-route.sh "$1")"
  [[ "$route" == "product=$2"$'\n'"webhook=$3" ]]
}
check_route release-1.1.1 time DISCORD_RELEASE_WEBHOOK_URL
check_route monitor-release-1.0.0 monitor DISCORD_MONITOR_RELEASE_WEBHOOK_URL
check_route core-release-1.0.0 core DISCORD_CORE_RELEASE_WEBHOOK_URL
check_route guide-release-1.0.0 guide DISCORD_GUIDE_RELEASE_WEBHOOK_URL
check_route standalone-release-1.0.0 standalone DISCORD_RELEASE_WEBHOOK_URL
check_route debug-release-1.0.0 debug DISCORD_DEBUG_RELEASE_WEBHOOK_URL
for tag in other-release-1.0.0 core-release-x release-1.0.0-extra; do
  [[ -z "$(bash scripts/discord-release-route.sh "$tag")" ]]
done
export REPOSITORY=cTux/ae2-crafting-time
export MATRIX_PATH="$test_dir/matrix.json"

for case_name in short multiline image empty null exact skipped legacy; do
  python3 - "$test_dir" "$case_name" <<'PY'
import json, pathlib, sys
path, case = pathlib.Path(sys.argv[1]), sys.argv[2]
release = {
    "tag_name": "release-1.1.1", "name": "1.1.1", "html_url": "https://example/release",
    "assets": [
        {"name": "ae2-crafting-time-1.1.1-forge-1.20.1.jar", "browser_download_url": "https://example/forge.jar"},
        {"name": "ae2-crafting-time-1.1.1-fabric-1.20.1.jar", "browser_download_url": "https://example/fabric.jar"},
        {"name": "sources.zip", "browser_download_url": "https://example/sources.zip"},
    ],
}
prefix = "**AE2 Crafting Time 1.1.1**\nhttps://example/release\n\n"
forge_row = "[ae2-crafting-time-1.1.1-forge-1.20.1.jar](https://example/forge.jar) ([CF](https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/111), [MR](https://modrinth.com/mod/MR123/version/1.1.1-forge-1.20.1))"
fabric_row = "[ae2-crafting-time-1.1.1-fabric-1.20.1.jar](https://example/fabric.jar) ([CF](https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/222), [MR](https://modrinth.com/mod/MR123/version/1.1.1-fabric-1.20.1))"
suffix = "**JAR downloads**\n" + forge_row + "\n" + fabric_row
if case in ("skipped", "legacy"):
    suffix = suffix.replace(", [MR](https://modrinth.com/mod/MR123/version/1.1.1-forge-1.20.1)", "").replace(", [MR](https://modrinth.com/mod/MR123/version/1.1.1-fabric-1.20.1)", "")
exact = 2000 - len(prefix + "\n\n" + suffix)
body = {
    "short": "### FIXED\n\n- Clearer status.",
    "multiline": "### ADDED\n\n- First line.\n- @everyone <@123> <@&456>\n\n### FIXED\n\n- Last line.\n",
    "image": "### FIXED\n\n- Clearer status; controls restored. ([#308](https://github.com/cTux/ae2-crafting-time/issues/308))\n\n![Crafting status showing the LOCKED provider warning](https://github.com/cTux/ae2-crafting-time/releases/download/release-1.2.2/locked-en-us.png)",
    "empty": "", "null": None,
    "exact": "x" * exact,
    "skipped": "### FIXED\n\n- Clearer status.\n\n<!-- skip-modrinth -->",
    "legacy": "## Availability\n\nThis release is available on GitHub and CurseForge. Modrinth was skipped.",
}[case]
release["body"] = body
(path / "release.json").write_text(json.dumps(release), encoding="utf-8")
sent_body = body
if case == "skipped":
    sent_body = "### FIXED\n\n- Clearer status."
if case == "image":
    sent_body = body.split("\n\n![", 1)[0]
(path / "expected.txt").write_text(prefix + (sent_body + "\n\n" if sent_body else "") + suffix, encoding="utf-8")
PY
  : >"$test_dir/payloads.jsonl"
  : >"$test_dir/attachments.txt"
  : >"$test_dir/downloads.txt"
  (source "$root/scripts/announce-discord-release.sh") >"$test_dir/output.log"
  python3 - "$test_dir" "$case_name" <<'PY'
import json, pathlib, sys
path, case = pathlib.Path(sys.argv[1]), sys.argv[2]
payloads = [json.loads(line) for line in (path / "payloads.jsonl").read_text().splitlines()]
assert len(payloads) == 1, case
p = payloads[0]
assert 0 < len(p["content"].encode("utf-16-le")) // 2 <= 2000, case
assert p["allowed_mentions"] == {"parse": []}, case
assert p["flags"] == 4, case
attachments = (path / "attachments.txt").read_text().splitlines()
downloads = (path / "downloads.txt").read_text().splitlines()
if case == "image":
    assert len(attachments) == 1 and "filename=locked-en-us.png" in attachments[0], case
    assert downloads == ["https://github.com/cTux/ae2-crafting-time/releases/download/release-1.2.2/locked-en-us.png"], case
    assert "![Crafting status" not in p["content"], case
else:
    assert not attachments and not downloads, case
joined = p["content"]
assert joined == (path / "expected.txt").read_text(encoding="utf-8"), case
assert joined.count("https://example/forge.jar") == joined.count("https://example/fabric.jar") == 1
assert "sources.zip" not in joined
assert joined.count("https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/111") == 1
assert joined.count("https://www.curseforge.com/minecraft/mc-mods/ae2-crafting-time/files/222") == 1
if case in ("skipped", "legacy"):
    assert "modrinth.com" not in joined
else:
    assert joined.count("https://modrinth.com/mod/MR123/version/1.1.1-forge-1.20.1") == 1
    assert joined.count("https://modrinth.com/mod/MR123/version/1.1.1-fabric-1.20.1") == 1
output = (path / "output.log").read_text()
assert output.count("announcement complete: message 1") == 1
PY
done

# Over-limit and multiple-image bodies fail before any webhook request.
for case_name in over unicode long multiimage; do
  python3 - "$test_dir" "$case_name" <<'PY'
import json, pathlib, sys
path, case = pathlib.Path(sys.argv[1]), sys.argv[2]
release = {
    "tag_name": "release-1.1.1", "name": "1.1.1", "html_url": "https://example/release",
    "assets": [
        {"name": "ae2-crafting-time-1.1.1-forge-1.20.1.jar", "browser_download_url": "https://example/forge.jar"},
        {"name": "ae2-crafting-time-1.1.1-fabric-1.20.1.jar", "browser_download_url": "https://example/fabric.jar"},
    ],
}
release["body"] = {
    "over": "x" * 2001,
    "unicode": "ðŸ˜€" * 1001,
    "long": "x" * 6500,
    "multiimage": "![one](https://example/one.png)\n![two](https://example/two.png)",
}[case]
(path / "release.json").write_text(json.dumps(release), encoding="utf-8")
PY
  : >"$test_dir/payloads.jsonl"
  : >"$test_dir/downloads.txt"
  if (source "$root/scripts/announce-discord-release.sh") >"$test_dir/output.log" 2>&1; then
    echo "$case_name should fail before delivery." >&2
    exit 1
  fi
  [[ ! -s "$test_dir/payloads.jsonl" ]]
  [[ ! -s "$test_dir/downloads.txt" ]]
  ! grep -q 'announcement complete' "$test_dir/output.log"
done

# A failed or unconfirmed single webhook request never reports success.
for failure in failed unconfirmed; do
  fail_at=0; unconfirmed_at=0
  if [[ "$failure" == failed ]]; then fail_at=1; else unconfirmed_at=1; fi
  python3 - "$test_dir" <<'PY'
import json, pathlib, sys
path = pathlib.Path(sys.argv[1])
release = {
    "tag_name": "release-1.1.1", "name": "1.1.1", "html_url": "https://example/release", "body": "### FIXED\n\n- Clearer status.",
    "assets": [
        {"name": "ae2-crafting-time-1.1.1-forge-1.20.1.jar", "browser_download_url": "https://example/forge.jar"},
        {"name": "ae2-crafting-time-1.1.1-fabric-1.20.1.jar", "browser_download_url": "https://example/fabric.jar"},
    ],
}
(path / "release.json").write_text(json.dumps(release), encoding="utf-8")
PY
  : >"$test_dir/payloads.jsonl"
  if (source "$root/scripts/announce-discord-release.sh") >"$test_dir/output.log" 2>&1; then
    echo "A $failure message should not report success." >&2
    exit 1
  fi
  [[ "$(wc -l <"$test_dir/payloads.jsonl")" -eq 1 ]]
  ! grep -q 'announcement complete' "$test_dir/output.log"
done
fail_at=0; unconfirmed_at=0

jq '.assets = [.assets[0]]' "$test_dir/release.json" >"$test_dir/partial.json"
mv "$test_dir/partial.json" "$test_dir/release.json"
: >"$test_dir/payloads.jsonl"
if (source "$root/scripts/announce-discord-release.sh" >/dev/null 2>&1); then
  echo "Partial JAR set should not be announced." >&2
  exit 1
fi
[[ ! -s "$test_dir/payloads.jsonl" ]]

# Even a complete count must not allow another product or duplicate target.
cp "$test_dir/release.json" "$test_dir/partial-fixture.json"
for wrong in ae2-crafting-core-1.1.1-fabric-1.20.1.jar ae2-crafting-time-1.1.1-forge-1.20.1.jar; do
  jq --arg wrong "$wrong" '.assets += [.assets[0]] | .assets[1].name=$wrong' \
    "$test_dir/partial-fixture.json" >"$test_dir/release.json"
  if (source "$root/scripts/announce-discord-release.sh"); then exit 1; fi
  [[ ! -s "$test_dir/payloads.jsonl" ]]
done

for target in test-fabric test-forge; do
  jq --arg target "$target" '.body=("Partial release\n<!-- release-targets: "+$target+" -->")' \
    "$test_dir/partial-fixture.json" >"$test_dir/release.json"
  if [[ "$target" == test-forge ]]; then
    (source "$root/scripts/announce-discord-release.sh")
    [[ "$(wc -l <"$test_dir/payloads.jsonl")" -eq 1 ]]
    ! grep -q 'release-targets' "$test_dir/payloads.jsonl"
  elif (source "$root/scripts/announce-discord-release.sh"); then exit 1; fi
done
: >"$test_dir/payloads.jsonl"

# Monitor releases use the same formatter with an isolated matrix and channel.
export RELEASE_PRODUCT=monitor RELEASE_TAG=monitor-release-1.0.0
unset MATRIX_PATH
jq 'map(.changelog="Monitor release")' "$root/scripts/release-matrix.json" >"$test_dir/matrix.json"
python3 - "$test_dir" <<'PY'
import json, pathlib, sys
path = pathlib.Path(sys.argv[1])
rows = json.loads((path / "matrix.json").read_text())
base = "https://github.com/cTux/ae2-crafting-time/releases/"
tag = "monitor-release-1.0.0"
release = {"name":"AE2 Crafting Issues Monitor 1.0.0", "tag_name":tag,
           "html_url":base+"tag/"+tag, "body":"## All versions\n\n"+rows[0]["changelog"], "assets":[]}
for entry in rows:
    jar = f'ae2-crafting-issues-monitor-1.0.0-{entry["loader"]}-{entry["minecraftVersion"]}.jar'
    release["assets"].append({"name":jar,"browser_download_url":base+"download/"+tag+"/"+jar})
(path/"release.json").write_text(json.dumps(release))
PY
: >"$test_dir/payloads.jsonl"
(source "$root/scripts/announce-discord-release.sh")
jq -s -e 'length == 1 and (.[0].content | startswith("**AE2 Crafting Issues Monitor 1.0.0**") and
  (contains("[MR]") | not) and (split("[CF]") | length == 5))' "$test_dir/payloads.jsonl"
: >"$test_dir/payloads.jsonl"
if (export RELEASE_PRODUCT=time RELEASE_TAG=release-1.0.0; source "$root/scripts/announce-discord-release.sh"); then
  echo "Monitor announcement crossed into the TTC route" >&2
  exit 1
fi
[[ ! -s "$test_dir/payloads.jsonl" ]]
unset MATRIX_PATH
for product in core guide debug standalone; do
  export RELEASE_PRODUCT="$product" RELEASE_TAG="$product-release-1.0.0"
  jq --arg id "$product" --arg tag "$RELEASE_TAG" --slurpfile split scripts/split-release.json '
    (($split[0].products[], $split[0].standalone) | select(.id == $id)) as $mod |
    ("https://github.com/cTux/ae2-crafting-time/releases/") as $base |
    {tag_name:$tag, html_url:($base+"tag/"+$tag), body:$split[0].changelogs[$id],
     assets:map(($mod.stem+"-1.0.0-"+.loader+"-"+.minecraftVersion+".jar") as $jar |
       {name:$jar, browser_download_url:($base+"download/"+$tag+"/"+$jar)})}
  ' scripts/release-matrix.json >"$test_dir/release.json"
  echo '{}' >"$test_dir/cfwidget.json"
  : >"$test_dir/payloads.jsonl"
  (source "$root/scripts/announce-discord-release.sh")
  title="${product^}"
  slug="$product"
  if [[ "$product" == standalone ]]; then title="Time [Standalone]"; slug=time-standalone; fi
  jq -se --arg mod "$slug" --arg title "$title" --slurpfile release "$test_dir/release.json" '
    length == 1 and (.[0].content |
      startswith("**AE2 Crafting "+$title+" 1.0.0**") and contains($release[0].body) and
      (split("/download/") | length == 5) and
      (split("/mc-mods/ae2-crafting-"+$mod+"/files/all") | length == 5) and
      (contains("[MR]") | not))' "$test_dir/payloads.jsonl"
done
echo "Discord release announcement tests passed."
