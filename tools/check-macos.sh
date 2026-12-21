#!/bin/bash
# SPDX-License-Identifier: Apache-2.0
# Developer check. Use the packaged JAR on a Mac or build from source when no JAR is supplied.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${QUPATH_APP_DIR:?Set QUPATH_APP_DIR to a QuPath .app or Contents/app directory}"
: "${JAVA_HOME:?Use a matching native JDK 25}"
if [[ $(uname -s) != Darwin ]]; then echo 'This check requires macOS.' >&2; exit 1; fi
lib="$QUPATH_APP_DIR"
if [[ -d "$lib/Contents/app" ]]; then lib="$lib/Contents/app"; fi
core=("$lib"/qupath-core-0.7.[01].jar)
[[ ${#core[@]} == 1 && -f "${core[0]}" ]] || { echo 'Expected one QuPath 0.7.0 or 0.7.1 installation.' >&2; exit 1; }
case "$(uname -m)" in
  arm64) platform=mac-aarch64; arch=aarch64 ;;
  x86_64) platform=mac; arch=x86_64 ;;
  *) echo 'Unsupported CPU architecture.' >&2; exit 1 ;;
esac
fx=("$lib"/javafx-graphics-*-"$platform".jar)
[[ -f "${fx[0]}" ]] || { echo 'This QuPath distribution does not match the process architecture.' >&2; exit 1; }
java="$JAVA_HOME/bin/java"
jvm=$("$java" -XshowSettings:properties -version 2>&1)
[[ "$jvm" == *"os.arch = $arch"* ]] || { echo 'Choose a JDK matching this QuPath installation.' >&2; exit 1; }
shasum -a 256 -c - <<'SHA'
423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9  gradle/wrapper/gradle-wrapper.jar
SHA
sh gradlew clean test shadowJar --console=plain --max-workers=3
version='1.5.1-IF-custom.2'
jar="build/libs/qupath-extension-image-export-toolkit-$version-all.jar"
if [[ -n "${QUIET_EXTERNAL_JAR:-}" ]]; then jar="$QUIET_EXTERNAL_JAR"; fi
test -f "$jar"
cp="$lib/*:$jar"
"$java" -Djava.awt.headless=true -cp "$cp" tools/VerifyJar.java "$jar" "$version"
shasum -a 256 "$jar"
# Exercise the actual packaged extension in two isolated QuPath processes.
# Keep test classes off the classpath except for the preference store.
if [[ "${QUIET_GUI_CHECK:-1}" == 1 ]]; then
  work="$(mktemp -d "$PWD/build/mac-check.XXXXXX")"
  "$JAVA_HOME/bin/javac" -encoding UTF-8 -proc:none -cp "$cp" -d "$work" \
    tools/GuiSmoke.java src/test/java/qupath/ext/quiet/export/MemoryPreferences.java
  options=("-XX:ErrorFile=$work/hs_err_pid%p.log" -Dprism.verbose=true)
  if [[ "$arch" == x86_64 && "${GITHUB_ACTIONS:-}" == true ]]; then
    echo "Intel CI: using JavaFX software rendering for GUI checks"
    options+=(-Dprism.order=sw)
  fi
  # Print only diagnostic fields for this test process, never the full crash report.
  diagnose_failure() {
    local pid="$1" report="$work/hs_err_pid$1.log"
    if [[ -f "$report" ]]; then
      grep -E '^# (SIG|Problematic frame|[CVJjv]  )|^V  |^C  ' "$report" | head -30
    fi
    [[ "${GITHUB_ACTIONS:-}" == true ]] || return 0
    python3 - "$pid" <<'PY'
import json, pathlib, sys, time

pid = int(sys.argv[1])
folder = pathlib.Path.home() / "Library/Logs/DiagnosticReports"
for attempt in range(12):
    for path in folder.glob("*.ips"):
        try:
            text = path.read_text()
            data, end = json.JSONDecoder().raw_decode(text)
            if "pid" not in data:
                data = json.loads(text[end:])
            if data.get("pid") != pid:
                continue
            print("GUI fault:", data.get("exception"), data.get("termination"))
            thread = data["threads"][data["faultingThread"]]
            print("Crashed thread:", thread.get("name"), thread.get("queue"))
            for frame in thread["frames"][:30]:
                binary = data["usedImages"][frame["imageIndex"]]
                print("Frame:", binary.get("name"), frame.get("symbol"), frame.get("imageOffset"))
            sys.exit(0)
        except (OSError, ValueError, IndexError, KeyError, TypeError):
            continue
    time.sleep(1)
print("No macOS fault stack available for test PID", pid)
PY
  }
  for pass in 1 2; do
    echo "GUI pass $pass"
    "$java" "${options[@]}" -Djava.util.prefs.PreferencesFactory=qupath.ext.quiet.export.MemoryPreferences \
      "-Duser.home=$work" -Dfile.encoding=UTF-8 -cp "$cp:$work" GuiSmoke "$PWD/build/examples/demo/Merge.png" "$work" &
    pid=$!
    wait "$pid" || {
      status=$?
      echo "GUI pass $pass failed (PID $pid, exit $status)" >&2
      diagnose_failure "$pid" || echo 'Unable to collect crash diagnostics.' >&2
      exit "$status"
    }
  done
fi
