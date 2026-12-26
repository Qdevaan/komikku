#!/usr/bin/env bash
# Opens the app on an emulated phone that has a small library and many extensions, and measures how long it takes.
# Fails if the app crashes or freezes, or if it opens much slower than the previous version.
#
# Usage: check_on_phone.sh <apk> [apk of the previous version]
# Writes screenshots, logs and results.md to $OUT (default: phone).
set -euo pipefail

apk="$1"
previous="${2:-}"
OUT="${OUT:-phone}"
EXTENSIONS="${EXTENSIONS:-300}"
COMIC=61
RUNS="${RUNS:-5}"
PKG=app.komikku.beta
ACTIVITY="$PKG/eu.kanade.tachiyomi.ui.main.MainActivity"
DATA="/data/data/$PKG"
IMAGE='system-images;android-34;google_apis;x86_64'
# Without this, avdmanager may save the phone where the emulator doesn't look for it
export ANDROID_AVD_HOME="$HOME/.android/avd"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

work=$(mktemp -d)
mkdir -p "$OUT" "$ANDROID_AVD_HOME"
failed=0

start_phone() {
  echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
  sudo udevadm control --reload-rules
  sudo udevadm trigger --name-match=kvm
  (yes || true) | sdkmanager --install emulator platform-tools "$IMAGE" > /dev/null
  echo no | avdmanager create avd --force -n phone -k "$IMAGE" -d pixel_7 > /dev/null
  emulator -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 4096 \
    -cores 4 > "$OUT/emulator.log" 2>&1 &
  local emulator_pid=$!
  sleep 5
  if ! kill -0 "$emulator_pid" 2> /dev/null; then
    cat "$OUT/emulator.log"
    return 1
  fi
  timeout 300 adb wait-for-device
  timeout 300 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 2; done'
  adb root > /dev/null
  adb wait-for-device
  # Its own setup would use the processor during the first measurements
  sleep 20
}

# Real extension files are about this big. Nobody trusts them, so the app reads them but doesn't run them.
make_extensions() {
  local tools jar
  tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
  jar=$(ls "$ANDROID_HOME"/platforms/android-*/android.jar | sort -V | tail -1)
  mkdir -p "$work/exts" "$work/assets" "$work/manifests"
  head -c 150000 /dev/urandom > "$work/assets/data"
  keytool -genkeypair -keystore "$work/key" -storepass android -alias key -keyalg RSA -validity 10000 \
    -dname CN=test 2> /dev/null
  make_extension() {
    local name="eu.kanade.tachiyomi.extension.en.test$1"
    cat > "$work/manifests/$1.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$name"
    android:versionCode="1" android:versionName="1.4.1">
  <uses-feature android:name="tachiyomi.extension" />
  <application android:label="Tachiyomi: Test $1" android:hasCode="false">
    <meta-data android:name="tachiyomi.extension.class" android:value=".Test" />
    <meta-data android:name="tachiyomi.extension.nsfw" android:value="0" />
  </application>
</manifest>
XML
    "$tools/aapt2" link -o "$work/exts/$name.ext" -I "$jar" --manifest "$work/manifests/$1.xml" \
      --min-sdk-version 26 --target-sdk-version 34 -A "$work/assets"
    "$tools/apksigner" sign --ks "$work/key" --ks-pass pass:android "$work/exts/$name.ext"
    rm -f "$work/exts/$name.ext.idsig"
  }
  export -f make_extension
  export work tools jar
  seq "$EXTENSIONS" | xargs -P 4 -I{} bash -euc 'make_extension {}'
  ls "$work/exts" | wc -l
}

make_library() {
  mkdir -p "$work/covers"
  local titles=('Blue Harbor' 'Night Courier' 'The Last Lantern' 'Paper Dragons' 'Cloud Kitchen' 'Iron Garden'
    'Second Summer' 'Moonlit Detective' 'A Quiet Kingdom' 'River of Glass' 'Ninth Street' 'Winter Archive')
  local now id chapter read cover hour=3600000
  now=$(($(date +%s) * 1000))
  python3 "$(dirname "$0")/make_covers.py" "$work/covers" "${#titles[@]}"
  # More of them, so that there is something to scroll through. They share the covers.
  local covers=${#titles[@]}
  for i in $(seq 48); do titles+=("Another Story $i"); done
  {
    echo 'BEGIN;'
    for i in "${!titles[@]}"; do
      id=$((i + 1))
      cover=$((i % covers + 1))
      echo "INSERT INTO mangas(_id, source, url, author, description, title, status, thumbnail_url, favorite, initialized,
        viewer, chapter_flags, cover_last_modified, date_added)
        VALUES($id, 1, '/m/$id', 'Test Author', 'A story to test the app with. It has a longer description, so the title page can be checked too.', '${titles[$i]}', 1, 'file://$DATA/files/covers/$cover.png', 1, 1, 0, 0, 0,
        $((now - 900 * hour)));"
      for chapter in $(seq 1 20); do
        # The first ones are being read, and the last chapters are new
        read=0
        [ "$id" -le 8 ] && [ "$chapter" -lt $((id + 8)) ] && read=1
        echo "INSERT INTO chapters(_id, manga_id, url, name, read, bookmark, last_page_read, chapter_number, source_order,
          date_fetch, date_upload) VALUES($((id * 100 + chapter)), $id, '/m/$id/$chapter', 'Chapter $chapter', $read, 0,
          $((read ? 0 : 4)), $chapter, $((20 - chapter)), $((now - (21 - chapter) * 20 * hour)),
          $((now - (21 - chapter) * 20 * hour)));"
      done
      if [ "$id" -le 8 ]; then
        echo "INSERT INTO history(chapter_id, last_read, time_read)
          VALUES($((id * 100 + id + 8)), $((now - id * 5 * hour)), 60000);"
      fi
    done
    # A comic that can be read, which was left after its first chapter a month ago
    id=$COMIC
    echo "INSERT INTO mangas(_id, source, url, title, status, thumbnail_url, favorite, initialized, viewer, chapter_flags,
      cover_last_modified, date_added)
      VALUES($id, 0, 'Panel Test', 'Panel Test', 2, 'file://$DATA/files/covers/1.png', 1, 1, 2, 0, 0, $((now - 950 * hour)));"
    for chapter in 1 2; do
      echo "INSERT INTO chapters(_id, manga_id, url, name, read, bookmark, last_page_read, chapter_number, source_order,
        date_fetch, date_upload) VALUES($((id * 100 + chapter)), $id, 'Panel Test/Chapter $chapter', 'Chapter $chapter',
        $((2 - chapter)), 0, 0, $chapter, $((2 - chapter)), $((now - 900 * hour)), $((now - 900 * hour)));"
    done
    echo "INSERT INTO history(chapter_id, last_read, time_read)
      VALUES($((id * 100 + 1)), $((now - 720 * hour)), 60000);"
    echo 'COMMIT;'
  } > "$work/library.sql"
  for chapter in 1 2; do
    mkdir -p "$work/storage/local/Panel Test/Chapter $chapter"
    python3 "$(dirname "$0")/make_pages.py" "$work/storage/local/Panel Test/Chapter $chapter" 6
  done
}

run_on_phone() { adb shell "$1" | tr -d '\r'; }

put_data() {
  local uid
  uid=$(run_on_phone "stat -c %u $DATA")
  cat > "$work/prefs.xml" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="__APP_STATE_onboarding_complete" value="true" />
    <int name="__APP_STATE_preview_last_version_code" value="999999" />
    <string name="__APP_STATE_storage_dir">file://FILES/storage</string>
    <boolean name="reader_navigation_overlay_new_user" value="false" />
    <boolean name="reader_panel_by_panel" value="true" />
    <boolean name="reader_sharper_pages" value="true" />
</map>
XML
  sed -i "s|FILES|$DATA/files|" "$work/prefs.xml"
  adb push "$work/prefs.xml" /data/local/tmp/prefs.xml > /dev/null
  run_on_phone "mkdir -p $DATA/shared_prefs $DATA/files && cp /data/local/tmp/prefs.xml $DATA/shared_prefs/${PKG}_preferences.xml"
  adb push "$work/covers" "$DATA/files/" > /dev/null
  adb push "$work/storage" "$DATA/files/" > /dev/null
  run_on_phone "chown -R $uid:$uid $DATA/shared_prefs $DATA/files && restorecon -R $DATA"

  # The app makes its database first
  adb shell am start -W -n "$ACTIVITY" > /dev/null
  sleep 15
  adb shell am force-stop "$PKG"
  adb push "$work/library.sql" /data/local/tmp/library.sql > /dev/null
  run_on_phone "sqlite3 $DATA/databases/tachiyomi.db < /data/local/tmp/library.sql"
  adb push "$work/exts" "$DATA/files/" > /dev/null
  run_on_phone "chown -R $uid:$uid $DATA/databases $DATA/files && restorecon -R $DATA"
}

# Prints "<ms until the first screen> <longest time in ms that the screen was stuck>", the median of all the runs
measure() {
  local opened stuck
  adb shell cmd package compile -m speed-profile -f "$PKG" > /dev/null
  : > "$work/runs"
  for _ in $(seq "$RUNS"); do
    adb shell am force-stop "$PKG"
    sleep 2
    adb logcat -c || true
    opened=$(run_on_phone "timeout 60 am start -W -n $ACTIVITY" | sed -n 's/^TotalTime: //p')
    # A tap that isn't handled within 5 seconds is what makes Android offer to close an app
    adb shell input tap 500 1200 &
    sleep 14
    wait $! || true
    adb logcat -d > "$work/log"
    # Each frame that was skipped is 1/60 of a second
    stuck=$(sed -n 's/.*Skipped \([0-9]*\) frames.*/\1/p' "$work/log" | sort -n | tail -1)
    echo "${opened:-60000} $((${stuck:-0} * 1000 / 60))" | tee -a "$work/runs" >&2
    cat "$work/log" >> "$OUT/$1.log"
  done
  echo "$(cut -d' ' -f1 "$work/runs" | sort -n | sed -n "$(((RUNS + 1) / 2))p") $(cut -d' ' -f2 "$work/runs" |
    sort -n | sed -n "$(((RUNS + 1) / 2))p")"
}

# Prints how long 9 out of 10 frames take at most, in ms, while the library scrolls. The median of three times.
measure_scrolling() {
  local frame
  # Compiled completely, because an update starts without what Android learned about the version before it
  adb shell cmd package compile -m speed -f "$PKG" > /dev/null
  : > "$work/frames"
  for _ in 1 2 3; do
    adb shell am force-stop "$PKG"
    adb shell am start -W -n "$ACTIVITY" > /dev/null
    sleep 10
    tap_text Library || true
    sleep 5
    adb shell dumpsys gfxinfo "$PKG" reset > /dev/null
    for _ in 1 2 3 4; do
      adb shell input swipe 540 1700 540 700 200
      sleep 0.5
    done
    for _ in 1 2 3 4; do
      adb shell input swipe 540 700 540 1700 200
      sleep 0.5
    done
    frame=$(run_on_phone "dumpsys gfxinfo $PKG" | sed -n 's/^90th percentile: \([0-9]*\)ms$/\1/p' | head -1)
    echo "${frame:-0}" | tee -a "$work/frames" >&2
  done
  sort -n "$work/frames" | sed -n 2p
}

count_failures() {
  grep -cE "ANR in $PKG|Process: $PKG[, ]" "$OUT/$1.log" || true
}

tap_text() {
  local bounds
  adb shell uiautomator dump /data/local/tmp/ui.xml > /dev/null 2>&1 || return 1
  bounds=$(run_on_phone 'cat /data/local/tmp/ui.xml' | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]*\"" | tail -1 |
    grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr '[],' '   ')
  [ -n "$bounds" ] || return 1
  # shellcheck disable=SC2086
  set -- $bounds
  adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2))
}

take_screenshots() {
  local screen
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACTIVITY" > /dev/null
  sleep 12
  adb exec-out screencap -p > "$OUT/0-start.png"
  if tap_text 'Search your library and sources'; then
    sleep 3
    adb shell input text blue
    adb shell input keyevent ENTER
    sleep 8
    adb exec-out screencap -p > "$OUT/search.png"
    adb shell am force-stop "$PKG"
    adb shell am start -W -n "$ACTIVITY" > /dev/null
    sleep 8
  fi
  if tap_text 'Pick for me'; then
    sleep 3
    adb exec-out screencap -p > "$OUT/mood.png"
    adb shell input keyevent BACK
    sleep 2
  fi
  # Home when a cover is held, further down, and in the dark
  adb shell input swipe 250 700 250 700 1200
  sleep 3
  adb exec-out screencap -p > "$OUT/home-peek.png"
  adb shell input keyevent BACK
  sleep 2
  adb shell input swipe 540 1900 540 700 300
  sleep 2
  adb exec-out screencap -p > "$OUT/home-scrolled.png"
  adb shell cmd uimode night yes > /dev/null
  sleep 5
  adb exec-out screencap -p > "$OUT/home-dark-scrolled.png"
  adb shell input swipe 540 700 540 1900 300
  sleep 2
  adb exec-out screencap -p > "$OUT/home-dark.png"
  adb shell cmd uimode night no > /dev/null
  sleep 5
  # Home is open already, and a tap on the tab that is open does something else
  for screen in Library Feed Discover You Settings; do
    if tap_text "$screen"; then
      sleep 4
      adb exec-out screencap -p > "$OUT/$screen.png"
      if [ "$screen" = You ] && tap_text Recap; then
        sleep 5
        adb exec-out screencap -p > "$OUT/recap.png"
        adb shell input keyevent BACK
        sleep 2
      fi
      if [ "$screen" = Feed ] && tap_text 'Add sources'; then
        sleep 3
        adb exec-out screencap -p > "$OUT/feed-add.png"
        adb shell input keyevent BACK
        sleep 2
      fi
      if [ "$screen" = You ] && tap_text 'Marked pages'; then
        sleep 3
        adb exec-out screencap -p > "$OUT/marked-pages.png"
        adb shell input keyevent BACK
        sleep 2
      fi
      if [ "$screen" = Library ] && tap_text 'Paper Dragons'; then
        sleep 5
        adb exec-out screencap -p > "$OUT/title.png"
        adb shell input keyevent BACK
        sleep 2
      fi
    fi
  done
  # These are on the screen of the settings, which is still open
  for screen in 'Search settings' 'Look and feel' Reader Downloads 'Privacy and security' Presets; do
    if tap_text "$screen"; then
      sleep 3
      adb exec-out screencap -p > "$OUT/settings-${screen// /-}.png"
      adb shell input keyevent BACK
      sleep 1
      # The search closes its keyboard first
      [ "$screen" != 'Search settings' ] || adb shell input keyevent BACK
      sleep 1
    fi
  done
  read_comic
  # A tablet, or a phone that folds open
  adb shell am force-stop "$PKG"
  adb shell wm size 1600x2560
  adb shell wm density 320
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation 1
  adb shell am start -W -n "$ACTIVITY" > /dev/null
  sleep 12
  adb exec-out screencap -p > "$OUT/tablet.png"
  if tap_text Library; then
    sleep 4
    adb exec-out screencap -p > "$OUT/tablet-library.png"
  fi
  adb shell wm size reset
  adb shell wm density reset
  adb logcat -d > "$OUT/screens.log"
}

# The next page is at the left
read_comic() {
  local step
  # Android explains full screen apps once, over the pages
  adb shell settings put secure immersive_mode_confirmations confirmed
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/eu.kanade.tachiyomi.ui.reader.ReaderActivity" \
    --el manga $COMIC --el chapter $((COMIC * 100 + 2)) > /dev/null
  sleep 10
  adb exec-out screencap -p > "$OUT/reader-previously.png"
  tap_text 'Continue' || true
  sleep 3
  adb exec-out screencap -p > "$OUT/reader-0.png"
  for step in 1 2 3 4 5; do
    adb shell input tap 100 1200
    sleep 2
    adb exec-out screencap -p > "$OUT/reader-$step.png"
  done
  adb shell input swipe 700 1200 700 1200 1200
  sleep 2
  adb exec-out screencap -p > "$OUT/reader-hold.png"
  adb shell input keyevent BACK
  sleep 2
  adb shell input tap 540 1200
  sleep 2
  adb exec-out screencap -p > "$OUT/reader-menu.png"
  adb shell input keyevent BACK
  sleep 1
}

make_library
make_extensions &
extensions_job=$!
start_phone
wait $extensions_job
echo '| Version | Opens in | Longest freeze | Slowest frames when scrolling | Crashes and freezes |' > "$OUT/results.md"
echo '|---|---|---|---|---|' >> "$OUT/results.md"

adb install "${previous:-$apk}" > /dev/null
put_data
if [ -n "$previous" ]; then
  read -r old_opened old_stuck <<< "$(measure previous)"
  old_frame=$(measure_scrolling)
  echo "| Previous | $old_opened ms | $old_stuck ms | $old_frame ms | $(count_failures previous) |" >> "$OUT/results.md"
  # Also checks that it installs as an update, with the data of the previous version
  adb install -r "$apk" > /dev/null
fi
read -r opened stuck <<< "$(measure new)"
frame=$(measure_scrolling)
take_screenshots
crashes=$(($(count_failures new) + $(count_failures screens)))
echo "| New | $opened ms | $stuck ms | $frame ms | $crashes |" >> "$OUT/results.md"
cat "$OUT/results.md" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"

if [ "$crashes" -gt 0 ]; then
  echo "::error::The app crashed or froze on the emulated phone"
  grep -hE -A 25 "ANR in $PKG|FATAL EXCEPTION" "$OUT/new.log" "$OUT/screens.log" | head -80
  failed=1
fi
if [ -n "$previous" ] && [ $((opened + stuck)) -gt $(((old_opened + old_stuck) * 3 / 2 + 500)) ]; then
  echo "::error::The app opens much slower than the previous version"
  failed=1
fi
# The emulated phone draws without a graphics card, so only a big difference means something
if [ -n "$previous" ] && [ "$old_frame" -gt 0 ] && [ "$frame" -gt $((old_frame * 2 + 30)) ]; then
  echo "::error::The library scrolls much slower than in the previous version"
  failed=1
fi
exit $failed
