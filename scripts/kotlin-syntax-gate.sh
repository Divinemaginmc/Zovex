#!/usr/bin/env bash
# Kotlin syntax gate — parses every .kt file in the repo with a real Kotlin compiler
# and reports only genuine syntax diagnostics. Type-level checking is not possible
# here (no Android/Maven classpath is reachable from this sandbox), but everything
# that would break the parser — unbalanced braces, dangling comments, malformed
# expressions from patch surgery — surfaces as [SYNTAX].
#
# Toolchain sources (all reachable from the restricted sandbox network):
#   JDK:    pip download jdk4py          (Temurin JVM bundled as a wheel)
#   kotlinc: npm pack kotlin-compiler    (full compiler distribution)
#
# Usage: scripts/kotlin-syntax-gate.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TC="$ROOT/build/toolchain"

# --- JDK via jdk4py ---
if ! [ -x "$TC/venv/bin/python" ]; then
  python3 -m venv "$TC/venv"
fi
if ! "$TC/venv/bin/python" -c "import jdk4py" 2>/dev/null; then
  mkdir -p "$TC/pypkgs"
  pip download jdk4py --no-deps -d "$TC/pypkgs"
  "$TC/venv/bin/pip" install --no-index --find-links "$TC/pypkgs" jdk4py
fi
JAVA_HOME=$("$TC/venv/bin/python" - <<'PY'
import jdk4py, pathlib
home = pathlib.Path(jdk4py.__file__).parent / 'java-runtime'
print(home)
PY
)
export PATH="$JAVA_HOME/bin:$PATH"

# --- kotlinc via npm ---
if ! [ -x "$TC/package/bin/kotlinc" ]; then
  (cd "$TC" && npm pack kotlin-compiler@2.5.0 && tar xzf kotlin-compiler-*.tgz)
fi
export KOTLIN_OPTS="-Xmx3g"

SYNTAX_TOTAL=0
run_batch() {
  local out="$1"; shift
  "$TC/package/bin/kotlinc" -Xrender-internal-diagnostic-names "$@" -d /tmp/kout-gate 2> "$out" || true
  local n
  n=$(grep -c 'error: \[SYNTAX\]' "$out" || true)
  if [ "$n" -gt 0 ]; then
    grep 'error: \[SYNTAX\]' "$out" | head -20
  fi
  SYNTAX_TOTAL=$((SYNTAX_TOTAL + n))
}

# Small modules compile whole; the big app module is chunked to stay in heap.
for m in ai common document search speech web workspace oauth local-llm highlight material3; do
  if ls "$ROOT/$m/src" >/dev/null 2>&1; then
    run_batch "/tmp/gate_$m.log" $(find "$ROOT/$m/src" -name '*.kt' | tr '\n' ' ')
  fi
done

# app chunked: ~300 files per kotlinc run.
rm -f /tmp/appchunk_*
find "$ROOT/app/src" -name '*.kt' | split -l 300 -d - /tmp/appchunk_
for c in /tmp/appchunk_*; do
  run_batch "/tmp/gate_app_$(basename $c).log" $(tr '\n' ' ' < "$c")
done

echo "syntax errors: $SYNTAX_TOTAL"
[ "$SYNTAX_TOTAL" -eq 0 ]
