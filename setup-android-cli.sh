#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK_DIR="$HOME/Android/Sdk"
CMDLINE_DIR="$SDK_DIR/cmdline-tools/latest"
GRADLE_DIR="$HOME/Android/gradle-8.9"
GRADLE_ZIP_URL="https://services.gradle.org/distributions/gradle-8.9-bin.zip"
FALLBACK_CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "==> 1/5 Verifica pacchetti Arch Linux (jdk17-openjdk, android-tools, scrcpy, unzip, curl)..."
REQUIRED_PKGS=(jdk17-openjdk android-tools scrcpy unzip curl)
MISSING_PKGS=()
for pkg in "${REQUIRED_PKGS[@]}"; do
    if ! pacman -Qi "$pkg" >/dev/null 2>&1; then
        MISSING_PKGS+=("$pkg")
    fi
done

if (( ${#MISSING_PKGS[@]} > 0 )); then
    echo "    Installazione pacchetti mancanti: ${MISSING_PKGS[*]}"
    sudo pacman -S --needed --noconfirm "${MISSING_PKGS[@]}"
else
    echo "    Tutti i pacchetti di sistema sono già installati."
fi

if [[ -d /usr/lib/jvm/java-17-openjdk ]]; then
    export JAVA_HOME="/usr/lib/jvm/java-17-openjdk"
elif [[ -z "${JAVA_HOME:-}" ]]; then
    JAVA_BIN="$(command -v java || true)"
    if [[ -n "$JAVA_BIN" ]]; then
        export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$JAVA_BIN")")")"
    fi
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "$JAVA_HOME/bin/java" ]]; then
    echo "Errore: JDK 17 non trovato. Assicurati che jdk17-openjdk sia installato." >&2
    exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"
echo "    JAVA_HOME=$JAVA_HOME"

echo "==> 2/5 Verifica Android Command-Line Tools in $CMDLINE_DIR..."
SDKMANAGER="$CMDLINE_DIR/bin/sdkmanager"
if [[ ! -x "$SDKMANAGER" ]]; then
    mkdir -p "$SDK_DIR/cmdline-tools"
    TMP_DIR="$(mktemp -d)"
    trap 'rm -rf "$TMP_DIR"' EXIT

    CMDLINE_URL="$(
        curl -fsSL "https://developer.android.com/studio" 2>/dev/null \
            | grep -oE 'https://dl\.google\.com/android/repository/commandlinetools-linux-[0-9]+_latest\.zip' \
            | head -n 1 || true
    )"
    if [[ -z "$CMDLINE_URL" ]]; then
        CMDLINE_URL="$FALLBACK_CMDLINE_URL"
    fi

    echo "    Scaricamento da $CMDLINE_URL..."
    curl -fL "$CMDLINE_URL" -o "$TMP_DIR/cmdline-tools.zip"
    unzip -q "$TMP_DIR/cmdline-tools.zip" -d "$TMP_DIR/extracted"
    rm -rf "$CMDLINE_DIR"
    mv "$TMP_DIR/extracted/cmdline-tools" "$CMDLINE_DIR"
    rm -rf "$TMP_DIR"
    trap - EXIT
else
    echo "    Command-Line Tools già presenti."
fi

echo "==> 3/5 Accettazione licenze e installazione SDK (platform-tools, android-35, build-tools;35.0.0)..."
export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
yes | "$SDKMANAGER" --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
"$SDKMANAGER" --sdk_root="$SDK_DIR" \
    "platform-tools" \
    "platforms;android-35" \
    "build-tools;35.0.0"

echo "==> 4/5 Verifica Gradle 8.9 (compatibile con AGP 8.7.2) in $GRADLE_DIR..."
if [[ ! -x "$GRADLE_DIR/bin/gradle" ]]; then
    mkdir -p "$HOME/Android"
    TMP_GRADLE="$(mktemp -d)"
    trap 'rm -rf "$TMP_GRADLE"' EXIT
    echo "    Scaricamento Gradle 8.9..."
    curl -fL "$GRADLE_ZIP_URL" -o "$TMP_GRADLE/gradle-8.9-bin.zip"
    unzip -q "$TMP_GRADLE/gradle-8.9-bin.zip" -d "$HOME/Android"
    rm -rf "$TMP_GRADLE"
    trap - EXIT
else
    echo "    Gradle 8.9 già presente."
fi

echo "==> 5/5 Configurazione local.properties..."
cat > "$REPO_ROOT/local.properties" <<EOF
sdk.dir=$SDK_DIR
EOF
echo "    Creato $REPO_ROOT/local.properties (ignorato da git)."

cat <<'EOF'

Setup completato!
Da ora puoi compilare, installare sul telefono e aprire lo schermo in finestra con un solo comando:

  ./dev-run.sh

Opzioni utili:
  ./dev-run.sh --wifi IP:PORTA   # Se usi Debug Wireless (dopo eventuale 'adb pair IP:PORTA_ABBINAMENTO')
  ./dev-run.sh --no-scrcpy       # Compila, installa e avvia l'app sul telefono senza aprire scrcpy
  ./dev-run.sh --build-only      # Compila solo l'APK debug in locale senza telefono collegato
EOF
