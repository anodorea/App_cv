#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_ID="it.cvto.diario"
MAIN_ACTIVITY="it.cvto.diario/.MainActivity"
APK_PATH="$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk"

LOCAL_CACHE_DIR="${XDG_CACHE_HOME:-$HOME/.cache}/app_cv_gradle"
LOCAL_BUILD_DIR="$LOCAL_CACHE_DIR/build"
LOCAL_PROJECT_CACHE_DIR="$LOCAL_CACHE_DIR/project-cache"

USE_SCRCPY=1
BUILD_ONLY=0
DO_CLEAN=0
BUILD_RELEASE=0
STOP_DAEMON=0
WIFI_TARGET=""

print_usage() {
    cat <<'EOF'
Uso: ./dev-run.sh [opzioni]

Compila l'APK debug in locale (senza Android Studio), lo installa sul telefono
tramite adb, avvia l'app e apre la finestra scrcpy.

Opzioni:
  --wifi <IP:PORTA>   Collega prima il dispositivo via Debug Wireless (adb connect)
  --release           Compila e installa APK release ottimizzato (R8, fluido 120Hz)
  --clean             Esegue gradle clean prima di compilare
  --stop-daemon       Arresta i Gradle Daemon attivi prima di compilare
  --no-scrcpy         Compila, installa e avvia l'app senza lanciare scrcpy
  --build-only        Compila solo l'APK debug senza richiedere un dispositivo collegato
  -h, --help          Mostra questo aiuto
EOF
}

while (( $# > 0 )); do
    case "$1" in
        --no-scrcpy)
            USE_SCRCPY=0
            shift
            ;;
        --build-only)
            BUILD_ONLY=1
            shift
            ;;
        --clean)
            DO_CLEAN=1
            shift
            ;;
        --release)
            BUILD_RELEASE=1
            shift
            ;;
        --stop-daemon)
            STOP_DAEMON=1
            shift
            ;;
        --wifi)
            if (( $# < 2 )) || [[ -z "${2:-}" ]]; then
                echo "Errore: --wifi richiede un indirizzo <IP:PORTA>." >&2
                exit 1
            fi
            WIFI_TARGET="$2"
            shift 2
            ;;
        -h|--help)
            print_usage
            exit 0
            ;;
        *)
            echo "Opzione non riconosciuta: $1" >&2
            print_usage >&2
            exit 1
            ;;
    esac
done

# 1. Java 17
if [[ -d /usr/lib/jvm/java-17-openjdk ]]; then
    export JAVA_HOME="/usr/lib/jvm/java-17-openjdk"
    export PATH="$JAVA_HOME/bin:$PATH"
fi

# 2. Android SDK
if [[ -z "${ANDROID_HOME:-}" ]]; then
    if [[ -f "$REPO_ROOT/local.properties" ]]; then
        SDK_FROM_PROPS="$(grep -E '^sdk\.dir=' "$REPO_ROOT/local.properties" | head -n 1 | cut -d= -f2- || true)"
        if [[ -n "$SDK_FROM_PROPS" ]]; then
            export ANDROID_HOME="$SDK_FROM_PROPS"
        fi
    fi
fi
if [[ -z "${ANDROID_HOME:-}" && -d "$HOME/Android/Sdk" ]]; then
    export ANDROID_HOME="$HOME/Android/Sdk"
fi
if [[ -n "${ANDROID_HOME:-}" ]]; then
    export ANDROID_SDK_ROOT="$ANDROID_HOME"
    if [[ -d "$ANDROID_HOME/platform-tools" ]]; then
        export PATH="$ANDROID_HOME/platform-tools:$PATH"
    fi
fi

# 3. Gradle binary (gradlew -> Gradle 8.9 locale -> gradle di sistema)
GRADLE_BIN=""
if [[ -x "$REPO_ROOT/gradlew" ]]; then
    GRADLE_BIN="$REPO_ROOT/gradlew"
elif [[ -x "$HOME/Android/gradle-8.9/bin/gradle" ]]; then
    GRADLE_BIN="$HOME/Android/gradle-8.9/bin/gradle"
elif command -v gradle >/dev/null 2>&1; then
    GRADLE_BIN="$(command -v gradle)"
fi

if [[ -z "$GRADLE_BIN" ]]; then
    echo "Errore: Gradle non trovato. Esegui prima ./setup-android-cli.sh" >&2
    exit 1
fi

mkdir -p "$LOCAL_BUILD_DIR" "$LOCAL_PROJECT_CACHE_DIR"

if (( STOP_DAEMON == 1 )); then
    echo "==> Arresto Gradle Daemon in esecuzione..."
    "$GRADLE_BIN" --stop || true
elif "$GRADLE_BIN" --status 2>/dev/null | grep -q "BUSY"; then
    echo "==> Rilevato Gradle Daemon bloccato: arresto in corso..."
    "$GRADLE_BIN" --stop || true
fi

GRADLE_ARGS=(
    --project-cache-dir "$LOCAL_PROJECT_CACHE_DIR"
    "-PcvLocalBuildDir=$LOCAL_BUILD_DIR"
    --no-watch-fs
)

GRADLE_TASK="assembleDebug"
APK_PATH="$LOCAL_BUILD_DIR/app/outputs/apk/debug/app-debug.apk"
if (( BUILD_RELEASE == 1 )); then
    GRADLE_TASK="assembleRelease"
    APK_PATH="$LOCAL_BUILD_DIR/app/outputs/apk/release/app-release.apk"
fi

echo "==> Cache e build locale SSD: $LOCAL_CACHE_DIR"
if (( DO_CLEAN == 1 )); then
    echo "==> Pulizia e compilazione APK ($GRADLE_BIN clean $GRADLE_TASK)..."
    (cd "$REPO_ROOT" && "$GRADLE_BIN" "${GRADLE_ARGS[@]}" clean "$GRADLE_TASK")
else
    echo "==> Compilazione APK ($GRADLE_BIN $GRADLE_TASK)..."
    (cd "$REPO_ROOT" && "$GRADLE_BIN" "${GRADLE_ARGS[@]}" "$GRADLE_TASK")
fi

if [[ ! -f "$APK_PATH" ]]; then
    echo "Errore: APK non trovato in $APK_PATH" >&2
    exit 1
fi

if (( BUILD_ONLY == 1 )); then
    echo "==> Build completata: $APK_PATH"
    exit 0
fi

if ! command -v adb >/dev/null 2>&1; then
    echo "Errore: 'adb' non trovato. Esegui prima ./setup-android-cli.sh" >&2
    exit 1
fi

if [[ -n "$WIFI_TARGET" ]]; then
    echo "==> Connessione ADB Wi-Fi a $WIFI_TARGET..."
    adb connect "$WIFI_TARGET"
fi

READY_DEVICE="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [[ -z "$READY_DEVICE" ]]; then
    cat >&2 <<'EOF'
Errore: nessun dispositivo Android pronto trovato via ADB.
Verifica una di queste due modalità sul telefono:
  1) USB: Opzioni sviluppatore -> Debug USB attivo (poi accetta il popup RSA sullo schermo).
  2) Wi-Fi (Android 11+): Opzioni sviluppatore -> Debug wireless -> abbina con:
       adb pair IP:PORTA_ABBINAMENTO
     e poi esegui:
       ./dev-run.sh --wifi IP:PORTA_CONNESSIONE
EOF
    exit 1
fi

echo "==> Installazione su dispositivo ($READY_DEVICE)..."
adb -s "$READY_DEVICE" install -r "$APK_PATH"

echo "==> Avvio $APP_ID..."
adb -s "$READY_DEVICE" shell am start -S -n "$MAIN_ACTIVITY"

if (( USE_SCRCPY == 1 )); then
    if command -v scrcpy >/dev/null 2>&1; then
        if ! pgrep -x scrcpy >/dev/null 2>&1; then
            echo "==> Apertura finestra scrcpy..."
            nohup scrcpy -s "$READY_DEVICE" --window-title "Croce Verde Torino 118" >/dev/null 2>&1 &
        else
            echo "==> scrcpy è già aperto."
        fi
    else
        echo "Nota: 'scrcpy' non trovato; app già installata e avviata sul telefono."
    fi
fi

echo "==> Fatto!"
