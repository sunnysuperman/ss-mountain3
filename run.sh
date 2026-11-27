#!/usr/bin/env bash
set -euo pipefail

skip_tests=true
case "${1:-}" in
    verify|package|install) maven_phase=$1 ;;
    verify-install)
        maven_phase=install
        skip_tests=false
        ;;
    *)
        printf '用法：%s {verify|package|install|verify-install} [Maven 参数...]\n' "$0" >&2
        exit 2
        ;;
esac
shift

readonly PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [[ -n "${MOUNTAIN_JAVA_HOME:-}" ]]; then
    export JAVA_HOME="$MOUNTAIN_JAVA_HOME"
elif [[ -z "${JAVA_HOME:-}" && -x /usr/libexec/java_home ]]; then
    if ! java_home_25=$(/usr/libexec/java_home -F -v 25 2>/dev/null); then
        printf '找不到 JDK 25，请设置 MOUNTAIN_JAVA_HOME。\n' >&2
        exit 1
    fi
    export JAVA_HOME="$java_home_25"
fi
if [[ -n "${MOUNTAIN_NODE_BIN_DIR:-}" ]]; then
    export PATH="$MOUNTAIN_NODE_BIN_DIR:$PATH"
fi

cd "$PROJECT_ROOT"
# Apply the selected test policy after caller-supplied Maven options.
exec "${MOUNTAIN_MAVEN_BIN:-mvn}" clean "$maven_phase" "$@" -Dmaven.test.skip=false "-DskipTests=$skip_tests"
