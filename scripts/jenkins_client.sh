#!/usr/bin/env bash
# One disposable fixture per invocation. Reject stale output rather than reusing a pass.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
cd "$root"
target=$1 mode=$2
case "$target" in
    forge-1.16.5|forge-1.20.1|neoforge-1.21.1|neoforge-26.1.2) ;;
    *) exit 2 ;;
esac
prefix=":$target:"
module="$root/$target"
if [[ "$target" == neoforge-26.1.2 ]]; then
    cd "$module"
    prefix=''
    export JAVA_HOME="${JAVA_HOME_25:?}"
fi
flags=(--no-parallel --no-daemon --no-configuration-cache)
flags+=(--init-script "$root/scripts/ci-libraries.gradle")
result="$module/build/client-integration"
client=runClientIntegrationTest
proof=(--require-cut --require-copy-gui)
if [[ "$target" == forge-1.20.1 ]]; then proof+=(--require-screenshots); fi
if [[ "$mode" == dedicated ]]; then
    if [[ "$target" == forge-1.16.5 ]]; then
        proof=(--require-legacy-cut-state)
    else
        result+=-dedicated
        client=runDedicatedClientIntegrationTest
    fi
elif [[ "$mode" != integrated || "$target" == forge-1.16.5 ]]; then
    exit 2
fi
mkdir -p "$result"
# Jenkins mounts /tmp noexec. Use private per-fixture native extraction like
# OpenUI's consumer tests. Keep the libraries out of the archived proof tree.
native_dir=$(mktemp -d "$module/build/bge-natives.XXXXXXXX")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Dorg.lwjgl.system.SharedLibraryExtractPath=$native_dir -Dio.netty.native.workdir=$native_dir -Djna.tmpdir=$native_dir"
if [[ -n "$(ls -A "$result")" ]]; then echo "Stale client evidence: $result" >&2; exit 1; fi
client_timeout=10m
if [[ "$target" == forge-1.20.1 ]]; then
    # Keep every full-size screenshot but avoid simulating a 12-chunk radius
    # behind the workshop. Only seed brand-new, disposable client directories.
    game="$module/run-client-integration"
    if [[ "$mode" == dedicated ]]; then game+=-dedicated; fi
    mkdir -p "$game"
    (set -C; printf '%s\n' version:3465 renderDistance:3 simulationDistance:5 graphicsMode:0 enableVsync:false > "$game/options.txt")
    client_timeout=15m
fi
if [[ "$mode" == integrated ]]; then
    level=$(find "$module/run" -maxdepth 4 -type f -name level.dat -print -quit)
    [[ -n "$level" ]] || { echo 'No GameTest world' >&2; exit 1; }
    dest="$module/run-client-integration/saves/bge-client-integration"
    mkdir -p "$(dirname "$dest")"
    [[ ! -e "$dest" ]]
    cp -a "$(dirname "$level")" "$dest"
    rm -f "$dest/session.lock"
else
    server="$module/run-client-integration-server"
    mkdir -p "$server"
    [[ ! -e "$server/bge-client-integration" ]]
    printf 'eula=true\n' > "$server/eula.txt"
    cat > "$server/server.properties" <<'PROPS'
server-ip=127.0.0.1
online-mode=false
server-port=25565
gamemode=creative
level-name=bge-client-integration
spawn-protection=0
level-type=flat
level-seed=320013
generate-structures=false
view-distance=2
simulation-distance=2
PROPS
    setsid bash -c 'tail -f /dev/null | ./gradlew "$@"' _ "${prefix}runClientIntegrationTestServer" "${flags[@]}" > "$result/server.log" 2>&1 &
    pid=$!
    trap 'kill -- -"$pid" 2>/dev/null || true; wait "$pid" || true' EXIT
    for _ in {1..360}; do
        kill -0 "$pid"
        if grep -Fq 'Done (' "$result/server.log"; then break; fi
        sleep 1
    done
    grep -Fq 'Done (' "$result/server.log"
fi
LIBGL_ALWAYS_SOFTWARE=1 timeout -k 30s "$client_timeout" xvfb-run -a -s '-screen 0 1920x1080x24' \
    ./gradlew "${prefix}${client}" -PuiScreenshots "${flags[@]}" > "$result/client.log" 2>&1
for _ in {1..40}; do
    if [[ -s "$result/server-pass.txt" || -e "$result/server-fail.txt" ]]; then break; fi
    sleep 0.1
done
test -s "$result/client-pass.txt"
test -s "$result/server-pass.txt"
python3 "$root/scripts/verify_client_evidence.py" --result-dir "$result" --mode "$mode" "${proof[@]}"
