#!/usr/bin/env bash
# Construit une image applicative autonome (Linux ou Windows) avec jpackage.
# Prérequis : JDK 25 (jpackage) et le jar "with-dependencies" déjà construit.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

JAR="$(find target -maxdepth 1 -name 'Kazisafex-*-jar-with-dependencies.jar' -print -quit)"
if [[ -z "${JAR}" ]]; then
  echo "Jar with-dependencies introuvable : lancez d'abord mvn -DskipTests package" >&2
  exit 1
fi

INPUT="target/jpackage-input"
DEST="target/jpackage"
rm -rf "$INPUT" "$DEST"
mkdir -p "$INPUT"
cp "$JAR" "$INPUT/"

case "$(uname -s)" in
  Linux)
    zip -q -d "$INPUT/$(basename "$JAR")" '*.dll'
    ;;
  CYGWIN*|MINGW*|MSYS*|Windows_NT)
    zip -q -d "$INPUT/$(basename "$JAR")" '*.so'
    ;;
  *)
    echo "Plateforme non prise en charge : $(uname -s)" >&2
    exit 1
    ;;
esac

jpackage \
  --type app-image \
  --name Kazisafex \
  --input "$INPUT" \
  --main-jar "$(basename "$JAR")" \
  --main-class com.endeleya.kazisafex.Main \
  --java-options '--enable-native-access=ALL-UNNAMED' \
  --jlink-options '--strip-native-commands --strip-debug --no-man-pages --no-header-files --compress=zip-9' \
  --dest "$DEST"

echo "Image applicative : $DEST/Kazisafex"
