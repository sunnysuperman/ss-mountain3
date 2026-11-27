#!/usr/bin/env bash
set -euo pipefail

project_dir=$(cd "$(dirname "$0")" && pwd)
hook_path=$(git -C "$project_dir" rev-parse --git-path hooks/pre-commit)

if [[ "$hook_path" != /* ]]; then
    hook_path="$project_dir/$hook_path"
fi

mkdir -p "$(dirname "$hook_path")"
install -m 755 "$project_dir/assets/pre-commit" "$hook_path"
printf 'Installed pre-commit formatter and verifier: %s\n' "$hook_path"
