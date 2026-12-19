#!/bin/bash
set -eEuo pipefail
# the canonical path of this script
SELF_PATH=$(realpath -- "$0")
readonly SELF_PATH SELF_DIR=${SELF_PATH%/*}

# cd to project directory
cd "$SELF_DIR"/..

readonly forbidden_classes=(
  # prefer edu.umd.cs.findbugs.annotations.Nullable
  'javax\.annotation\.Nullable'
  'org\.jetbrains\.annotations\.Nullable'

  # prefer edu.umd.cs.findbugs.annotations.NonNull
  'javax\.annotation\.Nonnull'
  'org\.jetbrains\.annotations\.NotNull'

  # prefer edu.umd.cs.findbugs.annotations.CheckReturnValue
  'javax\.annotation\.CheckReturnValue'
  'org\.jetbrains\.annotations\.CheckReturnValue'

  # prefer @edu.umd.cs.findbugs.annotations.DefaultAnnotationForParameters(NonNull.class)
  'javax\.annotation\.ParametersAreNonnullByDefault'

  # prefer other QA annotations instead of guava
  'com\.google\.common\.annotations'

  # prefer static import methods of `Assertions`
  'org\.junit\.jupiter\.api\.Assertions(?!\.)'
  # NOTE: `rg -P` is required because the default regex engine does not support look-around.
  #   `(?!\.)` is a negative lookahead: skip a following `.`.
  #   `-w` requires word boundaries.
  #   Together they match `import org.junit.jupiter.api.Assertions;`
  #   and skip `import static org.junit.jupiter.api.Assertions.assertEquals;`.
)

PATTERN=$(printf '%s\n' "${forbidden_classes[@]}")
[[ "${GITHUB_ACTIONS:-}" = true || -t 1 ]] && MORE_RG_OPTIONS=(--color=always)
readonly PATTERN MORE_RG_OPTIONS

# NOTE about rg exit code: 0: match found; 1: no match; >=2: tool error
rg_status=0

rg -Pw -n -C2 -f <(printf '%s\n' "$PATTERN") \
  --ignore-vcs --glob='!*.md' --glob='!scripts/' --glob='!src/package-list/' --glob='!package-info.java' \
  ${MORE_RG_OPTIONS[@]:+"${MORE_RG_OPTIONS[@]}"} || rg_status=$?

# succeeds only if no match is found
((rg_status == 1))
