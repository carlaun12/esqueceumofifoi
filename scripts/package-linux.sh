#!/usr/bin/env bash
# Empacota a distribuição Compose Desktop em um AppImage.
# Requisitos: JDK 17, gradlew do projeto e appimagetool (APPIMAGETOOL ou PATH).
# Nada é baixado ou instalado automaticamente.
set -euo pipefail

ROOT=$(CDPATH= cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)

# JDK 17: respeita o JAVA_HOME do chamador; senão usa o JDK do sistema, se existir.
if [ -z "${JAVA_HOME:-}" ] && [ -d /usr/lib/jvm/java-17-openjdk ]; then
  JAVA_HOME=/usr/lib/jvm/java-17-openjdk
  export JAVA_HOME
fi

# appimagetool: variável do chamador ou PATH. Sem download automático.
APPIMAGETOOL=${APPIMAGETOOL:-}
if [ -z "$APPIMAGETOOL" ]; then
  if command -v appimagetool >/dev/null 2>&1; then
    APPIMAGETOOL=$(command -v appimagetool)
  else
    echo "appimagetool não encontrado. Baixe em https://github.com/AppImage/appimagetool/releases e defina APPIMAGETOOL=/caminho/appimagetool." >&2
    exit 1
  fi
fi

ARCH=${ARCH:-x86_64}

"$ROOT/gradlew" -p "$ROOT" :desktop:createDistributable

DIST="$ROOT/desktop/build/compose/binaries/main/app/EsqueceuMoFiFoi"
if [ ! -x "$DIST/bin/EsqueceuMoFiFoi" ]; then
  echo "Distribuição não encontrada em $DIST" >&2
  exit 1
fi

# Staging específico: só este diretório é removido e recriado.
APPDIR="$ROOT/desktop/build/appimage/Esqueceu.AppDir"
rm -rf "$APPDIR"
mkdir -p "$APPDIR/usr"
cp -R "$DIST/." "$APPDIR/usr/"

# jpackage/Compose omite bin/java (--strip-native-commands); embute o launcher do JDK17.
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
  echo "JDK17 sem bin/java executável (JAVA_HOME=${JAVA_HOME:-<vazio>})." >&2
  exit 1
fi
if [ ! -x "$APPDIR/usr/lib/runtime/bin/java" ]; then
  mkdir -p "$APPDIR/usr/lib/runtime/bin"
  cp "$JAVA_HOME/bin/java" "$APPDIR/usr/lib/runtime/bin/java"
  chmod +x "$APPDIR/usr/lib/runtime/bin/java"
fi

cp "$ROOT/packaging/linux/AppRun" "$APPDIR/AppRun"
cp "$ROOT/packaging/linux/esqueceu.desktop" "$APPDIR/esqueceu.desktop"
cp "$ROOT/packaging/linux/esqueceu.svg" "$APPDIR/esqueceu.svg"
ln -sf esqueceu.svg "$APPDIR/.DirIcon"

chmod +x "$APPDIR/AppRun"
chmod +x "$APPDIR/usr/bin/EsqueceuMoFiFoi"

mkdir -p "$ROOT/dist"
OUT="$ROOT/dist/Esqueceu-mo-fi-foi-$ARCH.AppImage"
rm -f "$OUT"

TOOL_ARGS=(--no-appstream)
if [ -n "${APPIMAGE_RUNTIME:-}" ]; then
  TOOL_ARGS+=(--runtime-file "$APPIMAGE_RUNTIME")
fi

ARCH="$ARCH" APPIMAGE_EXTRACT_AND_RUN=1 "$APPIMAGETOOL" "${TOOL_ARGS[@]}" "$APPDIR" "$OUT"

echo "Gerado: $OUT"
