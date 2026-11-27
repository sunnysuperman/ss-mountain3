#!/usr/bin/env bash
set -euo pipefail

repository_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$repository_root"

if [[ $# -gt 1 || ( $# -eq 1 && $1 != --dry-run && $1 != --apply ) ]]; then
    printf 'Usage: %s [--apply|--dry-run]\n' "$0" >&2
    exit 2
fi

if [[ ${1:---apply} == --dry-run ]]; then
    mvn -B -P '!maven-rewrite,!maven-spotless' rewrite:dryRun
else
    mvn -B process-sources
    mvn -B checkstyle:check
fi
