#!/usr/bin/env bash
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
script="$script_dir/run-client.sh"
jq() {
  if [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]]; then command jq -b "$@"; else command jq "$@"; fi
}
jq -e --slurpfile release "$script_dir/release-matrix.json" '
  ([.[].id] == [$release[0][] | select(.client != "prism") | .id]) and
  all(.[]; ([.projects[].project_id] | length) == ([.projects[].project_id] | unique | length)) and
  all(.[]; ([.compatible.versions[].project_id] | length) == ([.compatible.versions[].project_id] | unique | length)) and
  all(.[]; ([.compatible.versions[].project_id] as $locks | all(.projects[] | select(.compatible != false); .project_id as $id | $locks | index($id))))
' "$script_dir/run-client-versions.json" >/dev/null
temp="$(mktemp -d)"
bin_dir="$(mktemp -d)"
trap 'rm -rf "$temp" "$bin_dir"' EXIT
for major in 17 21 25; do
  mkdir -p "$temp/jdk $major/bin"
  printf '#!/usr/bin/env bash\nprintf "    java.version = %s.0.1\\n"\n' "$major" > "$temp/jdk $major/bin/java"
  chmod +x "$temp/jdk $major/bin/java"
  export "JAVA_HOME_$major=$temp/jdk $major"
done
sha="$(printf 'test mod' | sha512sum | awk '{print $1}')"
mod_version="$(sed -n 's/^timeVersion=//p' "$script_dir/../gradle/mod-versions.properties" | head -n 1)"
mkdir -p "$temp/gradle"
printf 'timeVersion=%s\n' "$mod_version" > "$temp/gradle/mod-versions.properties"
cat > "$temp/gradlew" <<GRADLE_EOF
#!/usr/bin/env bash
set -euo pipefail
printf '%s\n' "\$JAVA_HOME" "\$@" > "\$(dirname "\$0")/java-selection.txt"
[ -z "\${AE2CT_DRIVER_BUILD_FAIL:-}" ] || exit 9
mkdir -p "\$(dirname "\$0")/build/split-drivers/"{1.20.1-forge,1.20.1-fabric,1.21.1-neoforge,26.1.2-neoforge}
printf driver > "\$(dirname "\$0")/build/split-drivers/1.20.1-forge/ae2-crafting-time-$mod_version-forge-1.20.1-test-driver.jar"
printf driver > "\$(dirname "\$0")/build/split-drivers/1.20.1-fabric/ae2-crafting-time-$mod_version-fabric-1.20.1-test-driver.jar"
printf driver > "\$(dirname "\$0")/build/split-drivers/1.21.1-neoforge/ae2-crafting-time-$mod_version-neoforge-1.21.1-test-driver.jar"
printf driver > "\$(dirname "\$0")/build/split-drivers/26.1.2-neoforge/ae2-crafting-time-$mod_version-neoforge-26.1.2-test-driver.jar"
GRADLE_EOF
chmod +x "$temp/gradlew"

cat > "$bin_dir/curl" <<'CURL_EOF'
#!/usr/bin/env bash
set -euo pipefail
if [ "${2:-}" = "-o" ]; then
  case "$4" in
    https://mediafilez.forgecdn.net/files/10500/483/appliedenhancements-1.2.4-forge.jar) ;;
    */appliedenhancements-1.2.4-forge.jar) echo "Incorrect CurseForge path: $4" >&2; exit 8 ;;
    https://github.com/ModularMCLib/DataEnergistics/releases/download/v3.4.7-1.21/data_energistics-1.21.1-3.4.7.jar|https://repo.maven.apache.org/maven2/io/github/llamalad7/mixinextras-neoforge/0.5.5/mixinextras-neoforge-0.5.5.jar) ;;
    https://example.invalid/*.jar|https://mediafilez.forgecdn.net/files/*/[1-9][0-9][0-9]/*.jar|https://mediafilez.forgecdn.net/files/*/[1-9][0-9]/*.jar|https://mediafilez.forgecdn.net/files/*/[0-9]/*.jar) ;;
    *) echo "Unexpected download URL: $4" >&2; exit 8;;
  esac
  if [ -n "${AE2CT_BAD_DOWNLOAD:-}" ]; then printf '\x00' > "$3"; else printf 'test mod' > "$3"; fi
  exit 0
fi
url="${2:-}"
case "$url" in
  *minecraftforge*) printf '<metadata><versioning><versions><version>1.20.1-1</version><version>1.20.1-99</version></versions></versioning></metadata>'; exit 0;;
  *fabric-loader*) printf '<metadata><versioning><versions><version>0.1.0</version><version>0.99.0</version></versions></versioning></metadata>'; exit 0;;
  *neoforged*) printf '<metadata><versioning><versions><version>21.1.1</version><version>21.1.99</version><version>26.1.2.1</version><version>26.1.2.100</version></versions></versioning></metadata>'; exit 0;;
esac
id="$(printf '%s' "$url" | sed -E 's#.*/version/([^/?]+).*#\1#')"
project="$(printf '%s' "$url" | sed -E 's#.*/project/([^/]+)/version.*#\1#')"
version="latest"
if [[ "$url" == */version/* ]]; then
  project="$id"
  case "$id" in
    QRpVsqDI) project="XxWD5pD3"; version="15.4.12";;
    hRMIJ07u) project="XxWD5pD3"; version="15.4.12";;
    7Ac6mXbf) project="XxWD5pD3"; version="19.2.20";;
    7Si4j5q4) project="XxWD5pD3"; version="26.1.16-beta";;
    yrEIcolH) project="P7dR8mSH"; version="0.92.13+1.20.1";;
    *) version="$id";;
  esac
fi
if [ "$project" = "XxWD5pD3" ] && [ "$version" = "latest" ]; then
  case "$url" in *26.1.2*) version="26.99.0-beta";; *1.21.1*) version="19.99.0";; *) version="15.99.0";; esac
elif [ "$project" = "P7dR8mSH" ] && [ "$version" = "latest" ]; then version="0.99.0+1.20.1"; fi
json="{\"id\":\"$id\",\"version_number\":\"$version\",\"dependencies\":[{\"project_id\":\"XxWD5pD3\",\"version_id\":\"old-pin\",\"dependency_type\":\"required\"}],\"files\":[{\"filename\":\"$project.jar\",\"hashes\":{\"sha512\":\"${AE2CT_TEST_SHA512}\"},\"url\":\"https://example.invalid/$project.jar\",\"primary\":true}]}"
if [[ "$url" == */project/* ]]; then printf '[%s]' "$json"; else printf '%s' "$json"; fi
CURL_EOF
chmod +x "$bin_dir/curl"
export AE2CT_REAL_JQ="$(type -P jq)"
cat > "$bin_dir/jq" <<'JQ_EOF'
#!/usr/bin/env bash
set -euo pipefail
if [ -n "${AE2CT_JQ_FAIL_VERSION:-}" ] && [[ " $* " == *' .version_number '* ]]; then exit 27; fi
if [ "${1:-}" = -b ]; then
  [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]] || { echo 'Linux jq fixture rejects -b' >&2; exit 2; }
  exec "$AE2CT_REAL_JQ" "$@"
fi
if [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]]; then
  "$AE2CT_REAL_JQ" -b "$@" | sed 's/$/\r/'
else
  exec "$AE2CT_REAL_JQ" "$@"
fi
JQ_EOF
chmod +x "$bin_dir/jq"
export AE2CT_TEST_SHA512="$sha" PATH="$bin_dir:$PATH"
test_matrix="$temp/run-client-versions.json"
jq --arg hash "$sha" 'walk(if type == "object" and has("sha512") then .sha512 = $hash else . end) |
  map(if .id == "1.20.1-forge" then
    .curseforge |= map(if .project_id == 1665696 then .compatible.file_id = 10500483 | .latest.file_id = 10500483 else . end) |
    .projects |= map(if .project_id == "E6BFl96N" then .modrinth_dependencies = ["matrix-extra", "matrix-extra", "XxWD5pD3"] else . end) |
    .projects += [{project_id: "matrix-extra", compatible: false, modrinth_dependencies: ["E6BFl96N"]}] |
    .compatible.versions += [{project_id: "matrix-extra", version_id: "matrix-extra", version: "test"}]
  else . end)' "$script_dir/run-client-versions.json" > "$test_matrix"

assert_line() { printf '%s\n' "$1" | grep -qxF -- "$2" || { echo "Missing '$2'" >&2; exit 1; }; }

while IFS= read -r target; do
  if [ "$target" = "1.20.1-forge" ]; then
    mkdir -p "$temp/versions/$target/run/resolved-mods"
    printf stale > "$temp/versions/$target/run/resolved-mods/ae2-crafting-time-old-forge-1.20.1-test-driver.jar"
  fi
  output="$("$script" -Target "$target" -Root "$temp" -VersionMatrix "$test_matrix" -ResolveOnly 2>&1)"
  assert_line "$output" "profile compatible"
  case "$target" in
    1.20.1-forge) ae2_version=15.4.12;;
    1.20.1-fabric) ae2_version=15.4.12;;
    1.21.1-neoforge) ae2_version=19.2.20;;
    26.1.2-neoforge) ae2_version=26.1.16-beta
      assert_line "$(cat "$temp/java-selection.txt")" '-PruntimeAe2NeoForge2612Version=26.1.15-beta';;
  esac
  assert_line "$output" "runtime ae2 $ae2_version"
  case "$target" in 1.20.1-*) major=17; bootstrap="$JAVA_HOME_17";; 1.21.1-neoforge) major=21; bootstrap="$JAVA_HOME_21";; *) major=25; bootstrap="$JAVA_HOME_21";; esac
  assert_line "$output" "runtime java $major"
  assert_line "$(cat "$temp/java-selection.txt")" "$bootstrap"
  assert_line "$(cat "$temp/java-selection.txt")" '-Porg.gradle.java.installations.fromEnv=JAVA_HOME_17,JAVA_HOME_21,JAVA_HOME_25'
  assert_line "$(cat "$temp/java-selection.txt")" '-Porg.gradle.java.installations.auto-detect=false'
  assert_line "$(cat "$temp/java-selection.txt")" '-Porg.gradle.java.installations.auto-download=false'
  if [ "$target" = "1.20.1-forge" ]; then
    assert_line "$output" 'mod applied-botanics-forge-1.5.2.jar'
    assert_line "$output" 'mod ExtendedAE-1.20-1.4.22-forge.jar'
    if grep -qxF 'mod JiOqfoFM.jar' <<<"$output"; then echo 'Duplicate ExtendedAE' >&2; exit 1; fi
    assert_line "$output" 'mod LzFW92ei.jar'
    assert_line "$output" 'mod matrix-extra.jar'
    [ "$(printf '%s\n' "$output" | grep -xcF 'mod matrix-extra.jar')" -eq 1 ]
    if printf '%s\n' "$output" | grep -qxF 'mod ByiqRpj3.jar'; then echo 'Original and fork loaded together' >&2; exit 1; fi
  fi
  if [ "$target" = "1.21.1-neoforge" ]; then
    if printf '%s\n' "$output" | grep -qxF 'mod data_energistics-1.21.1-3.4.7.jar'; then
      echo 'Data Energistics leaked into the incompatible full NeoForge graph' >&2; exit 1
    fi
    if printf '%s\n' "$output" | grep -qxF 'mod omnisequence-transfinite-21.3.1.3.jar'; then
      echo 'OmniSequence leaked into the incompatible full NeoForge graph' >&2; exit 1
    fi
  fi
  output="$("$script" -Target "$target" -Root "$temp" -VersionMatrix "$test_matrix" -Latest -ResolveOnly 2>&1)"
  assert_line "$output" "profile latest"
  case "$target" in 1.20.1-*) ae2_version=15.99.0;; 1.21.1-neoforge) ae2_version=19.99.0;; *) ae2_version=26.99.0-beta;; esac
  assert_line "$output" "runtime ae2 $ae2_version"
  if [ "$target" = "26.1.2-neoforge" ]; then assert_line "$output" 'mod M5jhzZXH.jar'; fi
  if [ "$target" = "1.21.1-neoforge" ]; then
    assert_line "$output" 'mod ExtendedAE-1.21-2.2.44-neoforge.jar'
    assert_line "$output" 'mod data_energistics-1.21.1-3.4.7.jar'
    assert_line "$output" 'mod mixinextras-neoforge-0.5.5.jar'
    assert_line "$output" 'mod omnisequence-transfinite-21.3.1.3.jar'
  fi
  if [ "$target" = "1.20.1-forge" ]; then
    assert_line "$output" 'mod applied-botanics-forge-1.5.2.jar'
    assert_line "$output" 'mod pfjLUfGv.jar'
    if printf '%s\n' "$output" | grep -qxF 'mod 545hUrw9.jar'; then echo 'Original and fork loaded together' >&2; exit 1; fi
  fi
  if [ "$target" = "1.20.1-forge" ]; then leaf="resolved-mods"; else leaf="mods"; fi
  [ -f "$temp/versions/$target/run/$leaf/.ae2-crafting-time-run-mods.json" ]
  [ -f "$temp/versions/$target/run-latest/$leaf/.ae2-crafting-time-run-mods.json" ]
  loader="${target#*-}"
  game="${target%%-*}"
  driver="ae2-crafting-time-$mod_version-$loader-$game-test-driver.jar"
  [ -f "$temp/versions/$target/run/$leaf/$driver" ]
  [ -f "$temp/versions/$target/run-latest/$leaf/$driver" ]
  [ ! -f "$temp/versions/$target/run/$leaf/ae2-crafting-time-old-forge-1.20.1-test-driver.jar" ]
done < <(jq -r '.[].id' "$script_dir/run-client-versions.json")

custom_runtime="$temp/custom-runtime"
for invalid in missing invalid wrong failed; do
  case "$invalid" in
    missing) bad_home=''; expected='Set JAVA_HOME_17';;
    invalid) bad_home="$temp/absent"; expected='has no executable';;
    wrong) bad_home="$JAVA_HOME_21"; expected='requires JDK 17';;
    failed) bad_home="$temp/failed"; mkdir -p "$bad_home/bin"; printf '#!/usr/bin/env bash\nexit 3\n' > "$bad_home/bin/java"; chmod +x "$bad_home/bin/java"; expected='';;
  esac
  if out="$(JAVA_HOME_17="$bad_home" "$script" -Target 1.20.1-forge -Root "$temp" -ResolveOnly 2>&1)"; then
    echo "Accepted $invalid Java setting" >&2; exit 1
  fi
  [[ "$out" == *"$expected"* ]] || { echo "$out" >&2; exit 1; }
done
"$script" -Target 1.20.1-forge -Root "$temp" -VersionMatrix "$test_matrix" -RuntimeDirectory "$custom_runtime" -ResolveOnly >/dev/null
[ -f "$custom_runtime/resolved-mods/ae2-crafting-time-$mod_version-forge-1.20.1-test-driver.jar" ]

export AE2CT_DRIVER_BUILD_FAIL=1
if out="$("$script" -Target 1.20.1-forge -Root "$temp" -VersionMatrix "$test_matrix" -ResolveOnly 2>&1)"; then
  echo "Expected test-driver build failure" >&2
  exit 1
fi
unset AE2CT_DRIVER_BUILD_FAIL

export AE2CT_JQ_FAIL_VERSION=1
status=0
out="$("$script" -Target 1.20.1-forge -Root "$temp" -VersionMatrix "$test_matrix" -ResolveOnly 2>&1)" || status=$?
[ "$status" -eq 27 ] || { echo "Expected jq failure status 27, got $status: $out" >&2; exit 1; }
unset AE2CT_JQ_FAIL_VERSION

export AE2CT_BAD_DOWNLOAD=1
if out="$("$script" -Target 1.20.1-forge -Root "$temp" -VersionMatrix "$test_matrix" -RuntimeDirectory "$temp/bad-download" -ResolveOnly 2>&1)"; then echo "Expected hash mismatch" >&2; exit 1; fi
printf '%s\n' "$out" | grep -q 'Hash mismatch for' || { echo "$out" >&2; exit 1; }
echo "run-client checks passed"
