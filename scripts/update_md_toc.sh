#!/bin/bash
set -eEuo pipefail
# the canonical path of this script
SELF_PATH=$(realpath -- "$0")
readonly SELF_PATH SELF_DIR=${SELF_PATH%/*}

readonly BASH_BUDDY_ROOT="$SELF_DIR/bash-buddy"
# shellcheck disable=SC1091
source "$BASH_BUDDY_ROOT/lib/common_utils.sh"

# cd to the project root directory
readonly PROJECT_ROOT=${SELF_DIR%/*}
cd "$PROJECT_ROOT"

readonly doctoc_start='<!-- START doctoc generated TOC '

# Include new guides before they are staged, but not build output or submodules.
files=()
while IFS= read -r -d '' file; do
  [[ -f "$file" ]] && rg -Fq "$doctoc_start" "$file" || continue
  files+=("$file")
done < <(git ls-files -z --cached --others --exclude-standard -- '*.md')

if ((${#files[@]})); then
  cu::log_then_run doctoc --notitle "${files[@]}"
fi
