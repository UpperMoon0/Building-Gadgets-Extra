#!/usr/bin/env bash
# For a fresh, isolated Linux executor only. Never publish from a build worker.
set -euo pipefail
cd "$(dirname "$0")/.."
targets=(forge-1.16.5 forge-1.20.1 neoforge-1.21.1 neoforge-26.1.2)
flags=(--no-parallel --no-daemon --no-configuration-cache)
flags+=(--init-script "$PWD/scripts/ci-libraries.gradle")
# On a two-CPU worker the default common pool has parallelism 1. Java 21
# then uses a thread per CompletableFuture, exhausting the process limit
# during NeoForm's applyDevTransforms. Include the forked installer JVMs.
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.util.concurrent.ForkJoinPool.common.parallelism=2"
export LIBGL_ALWAYS_SOFTWARE=1
export JAVA_HOME="${JAVA_HOME_21:?}" JAVA_HOME_21_X64="$JAVA_HOME_21" JAVA_HOME_25_X64="${JAVA_HOME_25:?}"
export PATH="$JAVA_HOME/bin:$PATH"
chmod +x gradlew neoforge-26.1.2/gradlew
git submodule update --init --recursive
python3 -m unittest discover -s scripts -p 'test_*.py'
python3 scripts/verify_bg2_dependency_contract.py
for target in "${targets[@]}"; do
    python3 scripts/prepare_dependencies.py --target "$target"
done
# Run each Gradle generation once. A nested wrapper keeps the outer JVM,
# compiler workers and daemon alive while the second suite forks its JVMs.
# Every Java subproject's build includes check/test and packaging.
./gradlew :common:build :packetweave-api:build :forge-1.16.5:build :forge-1.20.1:build :neoforge-1.21.1:build "${flags[@]}"
(cd neoforge-26.1.2 && JAVA_HOME="$JAVA_HOME_25" ./gradlew test build "${flags[@]}")
for target in "${targets[@]}"; do
    python3 scripts/verify_copy_gui_mixin.py "$target"
    if [[ "$target" == neoforge-26.1.2 ]]; then
        (cd "$target" && JAVA_HOME="$JAVA_HOME_25" ./gradlew runGameTestServer "${flags[@]}")
    elif [[ "$target" != forge-1.16.5 ]]; then
        ./gradlew ":$target:runGameTestServer" "${flags[@]}"
    fi
    case "$target" in
        forge-1.20.1|neoforge-26.1.2) bash scripts/jenkins_client.sh "$target" integrated ;;
    esac
    bash scripts/jenkins_client.sh "$target" dedicated
done
python3 scripts/release_bundle.py
