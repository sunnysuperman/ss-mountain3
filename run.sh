#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -P)
readonly PROJECT_ROOT

usage() {
    printf '用法：%s init\n      %s {verify|package|install|verify-install|pre-commit} [Maven 参数...]\n' "$0" "$0"
}

init_hooks() {
    if (( $# != 0 )); then
        printf '用法：%s init\n' "$0" >&2
        return 2
    fi
    local hooks_dir=assets/githooks
    if [[ ! -x "$hooks_dir/pre-commit" ]]; then
        printf '找不到可执行的 Git 钩子：%s/%s/pre-commit\n' "$PROJECT_ROOT" "$hooks_dir" >&2
        return 1
    fi
    git config --local core.hooksPath "$hooks_dir"
    printf '已启用 Git 提交检查（%s）。\n' "$hooks_dir"
}

configure_java() {
    if [[ -n "${PROJECT_JAVA_HOME:-}" ]]; then
        JAVA_HOME=$PROJECT_JAVA_HOME
    elif [[ -z "${JAVA_HOME:-}" && -x /usr/libexec/java_home ]]; then
        if ! JAVA_HOME=$(/usr/libexec/java_home -F -v 25 2>/dev/null ||
                         /usr/libexec/java_home -F 2>/dev/null); then
            printf '找不到 JDK，请设置 PROJECT_JAVA_HOME。\n' >&2
            return 1
        fi
    fi
    if [[ -n "${JAVA_HOME:-}" ]]; then
        export JAVA_HOME
        export PATH="$JAVA_HOME/bin:$PATH"
    fi
}

configure_node() {
    if [[ -n "${PROJECT_NODE_BIN_DIR:-}" ]]; then
        export PATH="$PROJECT_NODE_BIN_DIR:$PATH"
    elif [[ -n "${HOME:-}" ]] && ! command -v node >/dev/null 2>&1; then
        local bin_dir
        for bin_dir in "$HOME"/.nvm/versions/node/*/bin; do
            if [[ -x "$bin_dir/node" && -x "$bin_dir/npm" ]]; then
                export PATH="$bin_dir:$PATH"
                break
            fi
        done
    fi
}

configure_maven() {
    local maven_home=${PROJECT_MAVEN_HOME:-${MAVEN_HOME:-}}
    if [[ -n "${PROJECT_MAVEN_BIN:-}" ]]; then
        MAVEN_COMMAND=$PROJECT_MAVEN_BIN
    elif [[ -n "$maven_home" ]]; then
        MAVEN_COMMAND="$maven_home/bin/mvn"
    else
        MAVEN_COMMAND=mvn
    fi
    if ! command -v "$MAVEN_COMMAND" >/dev/null 2>&1; then
        printf '找不到 Maven：%s。请设置 PROJECT_MAVEN_BIN 或 PROJECT_MAVEN_HOME。\n' "$MAVEN_COMMAND" >&2
        return 1
    fi
}

run_maven() {
    local phase=$1 skip_tests=$2
    shift 2

    configure_java
    configure_node
    configure_maven
    "$MAVEN_COMMAND" clean "$phase" "$@" -Dmaven.test.skip=false "-DskipTests=$skip_tests"
}

reject_new_ignored_files() {
    local path
    while IFS= read -r -d '' path; do
        if ! git --literal-pathspecs diff --cached --quiet --no-renames --diff-filter=A -- "$path"; then
            printf '请从暂存区移除被项目忽略的新增文件：%s\n' "$path" >&2
            return 1
        fi
    done
}

check_commit_workspace() {
    local untracked_files
    untracked_files=$(git ls-files --others --exclude-standard)
    if ! git diff --quiet -- || [[ -n "$untracked_files" ]]; then
        printf '请先处理未暂存或未跟踪的文件，再提交。全量质量检查需要工作区与暂存区一致。\n' >&2
        return 1
    fi
    git ls-files --cached --ignored --exclude-per-directory=.gitignore -z | reject_new_ignored_files
}

run_pre_commit() {
    check_commit_workspace
    run_maven verify true "$@"
    git add --update -- .
}

main() {
    local action=${1:-}
    if (( $# > 0 )); then
        shift
    fi

    case "$action" in
        init) init_hooks "$@" ;;
        verify|package|install) run_maven "$action" true "$@" ;;
        verify-install) run_maven install false "$@" ;;
        pre-commit) run_pre_commit "$@" ;;
        -h|--help) usage ;;
        *) usage >&2; return 2 ;;
    esac
}

cd "$PROJECT_ROOT"
main "$@"
