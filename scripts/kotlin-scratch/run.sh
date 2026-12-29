#!/usr/bin/env bash
# Scratch-compile harness: executes pure Kotlin app logic on a plain JVM.
#
# Unlike the syntax gate (scripts/kotlin-syntax-gate.sh), this type-checks and RUNS code:
# real repo files (Message.kt, UIMessagePart.kt, MiniApp.kt, ...) are compiled against
# minimal kotlinx.* stubs (scripts/kotlin-scratch/stubs) and a TestMain that asserts the
# behavior of the logic under test. Any assertion failure or compile error is a real bug
# in the real source, because the files under test are copied verbatim from the repo.
#
# Scope is deliberately small — only files whose dependency fan-out stays inside the
# stub surface. UI/Android/Gradle code still needs the real off-sandbox build.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TC="$ROOT/build/toolchain"
SCRATCH="$(mktemp -d)"

# --- same toolchain provisioning as the syntax gate ---
if ! [ -x "$TC/venv/bin/python" ]; then python3 -m venv "$TC/venv"; fi
if ! "$TC/venv/bin/python" -c "import jdk4py" 2>/dev/null; then
  mkdir -p "$TC/pypkgs"
  pip download jdk4py --no-deps -d "$TC/pypkgs"
  "$TC/venv/bin/pip" install --no-index --find-links "$TC/pypkgs" jdk4py
fi
JAVA_HOME=$("$TC/venv/bin/python" - <<'PY'
import jdk4py, pathlib
print(pathlib.Path(jdk4py.__file__).parent / 'java-runtime')
PY
)
export PATH="$JAVA_HOME/bin:$PATH"
if ! [ -x "$TC/package/bin/kotlinc" ]; then
  (cd "$TC" && npm pack kotlin-compiler@2.5.0 && tar xzf kotlin-compiler-*.tgz)
fi

# --- assemble the scratch tree: stubs + real repo files + test ---
mkdir -p "$SCRATCH/src"
cp -r "$ROOT/scripts/kotlin-scratch/stubs/." "$SCRATCH/src/"

copy_real() { # <repo-relative src> <pkg dir under src>
  mkdir -p "$SCRATCH/src/$(dirname "$2")"
  cp "$ROOT/$1" "$SCRATCH/src/$2"
}
copy_real ai/src/main/java/com/divinemaginmc/ai/ui/Message.kt             com/divinemaginmc/ai/ui/Message.kt
copy_real ai/src/main/java/com/divinemaginmc/ai/ui/UIMessagePart.kt       com/divinemaginmc/ai/ui/UIMessagePart.kt
copy_real ai/src/main/java/com/divinemaginmc/ai/ui/UIMessageAnnotation.kt com/divinemaginmc/ai/ui/UIMessageAnnotation.kt
copy_real ai/src/main/java/com/divinemaginmc/ai/core/MessageRole.kt       com/divinemaginmc/ai/core/MessageRole.kt
copy_real ai/src/main/java/com/divinemaginmc/ai/core/Usage.kt             com/divinemaginmc/ai/core/Usage.kt
copy_real app/src/main/java/com/divinemaginmc/zovex/data/model/MiniApp.kt com/divinemaginmc/zovex/data/model/MiniApp.kt
cp "$ROOT/scripts/kotlin-scratch/TestMain.kt" "$SCRATCH/src/TestMain.kt"

"$TC/package/bin/kotlinc" $(find "$SCRATCH/src" -name '*.kt') -d "$SCRATCH/out"
java -cp "$SCRATCH/out:$TC/package/lib/kotlin-stdlib.jar" -Dfile.encoding=UTF-8 TestMainKt
