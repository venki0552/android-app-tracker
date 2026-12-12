#!/usr/bin/env bash
# Runs App Tracker on a USB-connected phone and saves screenshots, logs and timings into
# phone-test/<timestamp>/ next to this script. Nothing is uploaded anywhere.
#
#   ./phone-test.sh            fresh install (clears app data) and full first-run test
#   KEEP_DATA=1 ./phone-test.sh   reinstall but keep data (tests the cached second run)
set -u
cd "$(dirname "$0")"
PKG=dev.ambati.apptracker

ADB=""   # prefer the adb bundled in tools/ (official Google platform-tools)
for c in "$PWD/tools/platform-tools/adb" "$HOME/Library/Android/sdk/platform-tools/adb" /opt/homebrew/bin/adb /usr/local/bin/adb; do
  [ -z "$ADB" ] && [ -x "$c" ] && ADB="$c"
done
[ -z "$ADB" ] && ADB=$(command -v adb || true)
[ -z "$ADB" ] && { echo "adb not found. Install it with:  brew install --cask android-platform-tools"; exit 1; }

n=$("$ADB" devices | grep -c "device$")
if [ "$n" -ne 1 ]; then
  echo "Need exactly one phone with USB debugging allowed (found $n)."
  echo "On the phone: unlock it and tap 'Allow' on the USB debugging prompt."
  "$ADB" devices
  exit 1
fi

SIZE=$("$ADB" shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
W=${SIZE%x*}; H=${SIZE#*x}; W=${W:-1080}; H=${H:-2340}

OUT="phone-test/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$OUT"
log()  { echo "[$(date +%H:%M:%S)] $*" | tee -a "$OUT/run.txt"; }
shot() { "$ADB" exec-out screencap -p > "$OUT/$1.png" && log "screenshot $1"; }
ui()   { "$ADB" shell uiautomator dump /sdcard/at_ui.xml >/dev/null 2>&1; "$ADB" shell cat /sdcard/at_ui.xml; }
swipe_up() { "$ADB" shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H / 4)) 300; sleep 1; }

# Tap the centre of the first on-screen element whose text matches the regex $1.
tap_text() {
  local want="$1" b
  b=$(ui | tr '>' '\n' | grep -m1 -E "text=\"$want\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | tr '\n' ' ')
  if [ -z "$b" ]; then log "not on screen: $want"; return 1; fi
  set -- $b
  "$ADB" shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  sleep 2
}

log "=== device"
{
  echo "model:   $("$ADB" shell getprop ro.product.model)"
  echo "android: $("$ADB" shell getprop ro.build.version.release) (SDK $("$ADB" shell getprop ro.build.version.sdk))"
  echo "oneui:   $("$ADB" shell getprop ro.build.version.oneui)"
  echo "screen:  ${W}x${H}"
  echo "apps:    $("$ADB" shell pm list packages | wc -l | tr -d ' ') total, $("$ADB" shell pm list packages -3 | wc -l | tr -d ' ') user-installed"
} | tee "$OUT/device.txt"

log "=== install"
"$ADB" shell input keyevent KEYCODE_WAKEUP
if [ -z "${KEEP_DATA:-}" ]; then "$ADB" uninstall "$PKG" >/dev/null 2>&1; fi
"$ADB" install -r app-debug.apk | tee -a "$OUT/run.txt"
"$ADB" shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null
"$ADB" logcat -c

log "=== launch"
"$ADB" shell am start -n "$PKG/.MainActivity" >/dev/null
sleep 4
shot 01_onboarding
tap_text "Turn on alerts"
sleep 6
shot 02_scanning

log "=== waiting for the scan to finish (first run reads every app's code; can take a few minutes)"
for i in $(seq 1 120); do
  if "$ADB" logcat -d -s AppTracker:I | grep -q "scan complete mode=FOREGROUND"; then break; fi
  [ $((i % 6)) -eq 0 ] && log "  ...$(( i * 5 ))s, $("$ADB" logcat -d -s AppTracker:I | grep -c ' code pkg=') apps' code scanned"
  sleep 5
done
"$ADB" logcat -d -s AppTracker:I | grep -E "phase1|codeScan done|scan complete" | tee -a "$OUT/run.txt"

log "=== screens"
shot 03_apps
swipe_up; shot 04_apps_scrolled
tap_text "Access" && shot 05_access
tap_text "Watching" && shot 06_watching
tap_text "Changes" && shot 07_changes
tap_text "Apps"
if tap_text "[0-9]+ high"; then shot 08_detail_top; swipe_up; shot 09_detail_mid; swipe_up; shot 10_detail_bottom; "$ADB" shell input keyevent KEYCODE_BACK; sleep 1; fi
if tap_text "[0-9]+ medium"; then shot 11_detail_medium; "$ADB" shell input keyevent KEYCODE_BACK; sleep 1; fi

# Optional: EXAMPLE_APP="TikTok" ./phone-test.sh  -> full-page screenshots of one app for docs.
if [ -n "${EXAMPLE_APP:-}" ]; then
  log "=== example app: $EXAMPLE_APP"
  tap_text "Apps"
  if tap_text "Search apps"; then
    "$ADB" shell input text "$(printf '%s' "$EXAMPLE_APP" | sed 's/ /%s/g')"; sleep 2
    "$ADB" shell input keyevent KEYCODE_BACK; sleep 1   # hide keyboard
    if tap_text "$EXAMPLE_APP"; then
      shot example_1; swipe_up; shot example_2; swipe_up; shot example_3; swipe_up; shot example_4
      "$ADB" shell input keyevent KEYCODE_BACK; sleep 1
    fi
  fi
fi

log "=== second scan (should be fast: everything cached)"
"$ADB" logcat -c
"$ADB" shell input keyevent KEYCODE_HOME; sleep 1
"$ADB" shell am start -n "$PKG/.MainActivity" >/dev/null; sleep 8
"$ADB" logcat -d -s AppTracker:I | grep -E "phase1|scan complete" | tee -a "$OUT/run.txt"

log "=== collecting logs"
"$ADB" logcat -d -s AppTracker:I > "$OUT/apptracker_log.txt"
"$ADB" logcat -d -b crash > "$OUT/crashes.txt"
"$ADB" shell run-as "$PKG" cat files/last_report.md > "$OUT/report.md" 2>/dev/null
"$ADB" shell run-as "$PKG" ls -l files > "$OUT/app_files.txt" 2>/dev/null
"$ADB" shell dumpsys meminfo "$PKG" | head -40 > "$OUT/memory.txt"
"$ADB" shell dumpsys gfxinfo "$PKG" | grep -E "Total frames|Janky|percentile" > "$OUT/frames.txt"
"$ADB" shell rm -f /sdcard/at_ui.xml

echo
log "Done. Results are in: $OUT"
[ -s "$OUT/crashes.txt" ] && log "CRASH LOGGED — see crashes.txt" || log "No crashes."
