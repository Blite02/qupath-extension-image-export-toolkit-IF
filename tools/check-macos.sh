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
  for pass in 1 2; do
    echo "GUI pass $pass"
    "$java" -Djava.util.prefs.PreferencesFactory=qupath.ext.quiet.export.MemoryPreferences \
      "-Duser.home=$work" -Dfile.encoding=UTF-8 -cp "$cp:$work" GuiSmoke "$PWD/build/examples/demo/Merge.png" "$work"
  done
fi
