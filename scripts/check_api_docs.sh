#!/bin/bash
set -eEuo pipefail
# the canonical path of this script
SELF_PATH=$(realpath -- "$0")
readonly SELF_PATH SELF_DIR=${SELF_PATH%/*}

# cd to project directory
cd "$SELF_DIR"/..

# checking target directory containing the aggregated apidocs
# instead of checking individually each apidoc directory
# e.g. cffu-core/target/reports/apidocs, cffu-ttl-executor-wrapper/target/reports/apidocs
readonly TARGET_DIR=target/reports/apidocs
readonly INDEX_FILE="$TARGET_DIR/allclasses-index.html"

if [ ! -f "$INDEX_FILE" ]; then
  echo "Generate JavaDoc first so $INDEX_FILE exists." >&2
  exit 1
fi

# NOTE about rg exit code: 0: match found; 1: no match; >=2: tool error
rg_status=0

rg -F '<summary>invalid reference</summary>' \
  --with-filename --line-number -C3 "$TARGET_DIR" || rg_status=$?

# succeeds only if no match is found
((rg_status == 1))
