# weather-widget — Android home-screen widget for `weather`

A native Android widget that calls the `weather serve` JSON API
(`/api/v1/glance`) and renders the 2-hour Buienalarm + Buienradar
mini-chart on the home screen. Tapping it opens the glance page (`/glance`)
for the widget's own location in the browser: now, the next two hours, the
next 12 hours or the rest of today, and the next 13 days in one scroll.

The widget has one fixed layout for each size, so a refresh only changes text
and images. At the default 4×2 size it shows a header with the place and the
refresh time, a conditions panel (temperature now and in two hours, plus a
NOW / +2H table of feels-like, wind and UV), a rain lane underneath and a
square radar map on the right. The rain lane starts with the nowcast sentence;
below it is the two-provider chart when rain is due, or, when it's dry, the
next five hours (sky and temperature, with a moon after dark), when rain is
next expected and the sunset. Narrow widgets drop the map, and short (4×1) widgets put
everything in one row. Each refresh draws the widget once, after the forecast
and both map themes have arrived; "Refreshing…", resizes and offline fallbacks
redraw the stored forecast and map in the same layout.

The map always shows, whether or not it's raining. It is the latest KNMI
observation within 50 km, rendered by the server at 512×512 on a grey PDOK
basemap with town names above the rain, and a thin line marks where KNMI's
nowcast expects the rain in 30 minutes. If KNMI's observation is stale, the
map shows no rain and says "Radar unavailable"; offline, the widget keeps its
last map near the same place and labels it with the observation time.
Tapping the map plays the next two hours in the browser.

Every update carries light and dark versions of the map and chart, and the
warning colours are theme resources, so the launcher switches themes at once
without starting the app. Corners follow the launcher's own widget radius.
Long-press the widget and choose Settings to change the server or location in
place; a new widget can be placed without setting anything (Auto location, the
last-used server). After a refresh the widget picker shows the real widget.

Deploy the updated server before installing this widget: it relies on
`/api/v1/radar/local?always=1&size=512&outline=30` and opens `/glance`. Older servers still work,
but the map slot then shows "No radar map here" on dry days.

Forecasts use KNMI's five-minute nowcast, pinned to one run through its
`reference_time` dimension. Frames load only on a map tap or Play, and reuse
the observation's projection and basemap. The server caches KNMI WMS requests
in memory and on disk. PDOK background
tiles have a separate seven-day cache; the embedded land outline remains the
fallback when map tiles cannot be fetched. Anonymous WMS access works without
configuration but has a shared quota; set the server's
`KNMI_WMS_API_KEY` environment variable for a dedicated quota. Images older
than 20 minutes are rejected rather than shown as current observations.
Request the **Web Map Service (WMS)** key in the KNMI API catalogue. Anonymous
access allows one request per second per IP and shares a 1,000-request hourly
quota; an API key allows twenty per second and 1,000 per hour. The server spaces
requests accordingly, retains the caches and honours rate-limit cooldowns.
Keep the key on the server, outside the browser and widget configuration.

Limits: https://developer.dataplatform.knmi.nl/wms

> **Target device:** the author's Galaxy A56 on One UI 9 (Android 17). The
> widget must keep working on One UI 8.5 (Android 16), so it uses no Android
> 17-only APIs. `minSdk` is 35 (Android 15), set by the widget picker's
> live-preview API; there are no compatibility shims for older releases.

> **Target host:** Fedora Linux. All commands assume `dnf` and standard
> Fedora layout. The project author runs Fedora on every dev machine;
> ports to other distros are out of scope.

## Pinned versions

`build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties` and
`gradle/gradle-daemon-jvm.properties` pin these. The compile and target SDK
are 37 (Android 17); the minimum supported Android version is 15 (API 35).

| Component | Version |
|---|---|
| Build JDK | 25 (Gradle downloads it when no JDK 25 is installed) |
| Android SDK platform | `android-37.0` (Gradle installs it when missing) |
| Android build-tools | `37.0.0` (Gradle installs it when missing) |
| Gradle | 9.8.1 (`./gradlew` downloads it on first build) |
| Android Gradle Plugin | 9.4.1 |
| Kotlin | 2.4.21 (AGP built-in Kotlin) |

The `*.lockfile`s under `android/` pin every library and Gradle plugin,
transitive ones included, and the build fails when a resolved version differs
from them. After changing a dependency or the toolchain, run `make lock` from
the repository root and commit the lockfiles with the change.

## Bootstrap a fresh Fedora machine

Two install paths. **Path A** is the agent's default — no GUI, smallest
footprint, fully scriptable. **Path B** is for humans who want Layout
Inspector / Profiler.

### Path A — Android CLI (recommended for agents)

Copy-paste, top-to-bottom. The first build downloads Gradle, JDK 25 and the
pinned SDK packages, about 1 GB in total.

```bash
# 1. Any Java 17+ runtime starts ./gradlew; Gradle provisions the build JDK
sudo dnf install -y java-25-openjdk-headless

# 2. Android CLI (replaces the deprecated cmdline-tools sdkmanager)
mkdir -p ~/.local/bin
curl -fL -o ~/.local/bin/android \
    https://dl.google.com/android/cli/latest/linux_x86_64/android-cli
chmod +x ~/.local/bin/android

# 3. SDK with platform-tools. The first run shows the SDK terms and records
#    the licence, which lets Gradle install the pinned platform and build tools
android --no-metrics --sdk="$HOME/Android/Sdk" sdk install platform-tools

# 4. Tell Gradle where the SDK lives (local.properties is gitignored)
echo "sdk.dir=$HOME/Android/Sdk" > /path/to/weather/android/local.properties

# 5. Put adb on PATH for future shells (optional)
cat >> ~/.bashrc <<'BASHRC'
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$ANDROID_HOME/platform-tools:$PATH
BASHRC

# 6. First build, from the repository root
make apk
```

After step 6 succeeds you have `bin/weather-widget.apk`. Gradle caches its
distribution in `~/.gradle/wrapper/dists/` and the build JDK in
`~/.gradle/jdks/`; every later build on this machine reuses both.
`android update` updates the CLI itself; `android sdk update` updates the
installed SDK packages.

The CLI downloads from `dl.google.com` without falling back to IPv4. On a host
with broken IPv6 routing, download the CLI with `curl -4` and avoid the
`android` shim in cmdline-tools, which tries to fetch the CLI itself.

### Path B — Android Studio (humans only)

```bash
flatpak install -y flathub com.google.AndroidStudio
flatpak run com.google.AndroidStudio   # Open the project folder, let it sync
```

Studio writes `local.properties` itself and installs the SDK
automatically. After first sync you can close Studio and use the same
`make apk` / `./gradlew` flow as Path A; no `JAVA_HOME` is needed.

## Phone setup (one-time, per device)

1. **Developer options** — Settings → About phone → Software information
   → tap "Build number" 7×.
2. **USB debugging** — Settings → Developer options → USB debugging ON.
3. **Plug in** — accept the "Allow USB debugging?" RSA prompt on the
   phone. Tick **Always allow from this computer**.
4. **Samsung Auto Blocker** (if Samsung) — Settings → Security and
   privacy → Auto Blocker → toggle off **"Block commands by USB cable"**.
   Master toggle can stay on.
5. **Verify** — `adb devices` should list a `device` line (not
   `unauthorized` or `offline`).

## Build + install + refresh loop

> **JDK.** `./gradlew` needs any Java 17+ runtime on `PATH` (or in
> `JAVA_HOME`) to start. The build itself runs on a JDK 25 found on the
> machine, or one Gradle downloads into `~/.gradle/jdks/`. After changing the
> JDK version, regenerate the download links with
> `./gradlew updateDaemonJvm --jvm-version=<version>`.

The standard dev loop, from `android/`:

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`make release-apk` (repo root) builds the release APK: `assembleRelease` with
R8 minification, non-debuggable, then signed by `apksigner` from build tools
37.0.0 with the debug keystore that dev builds use (`~/.android/debug.keystore`;
override with `KEYSTORE=`) and checked with `apksigner verify`. The result is
`bin/release/weather-widget.apk`. `make release` builds it and uploads it to
the GitHub release as `weather-widget.apk` and to the install page
https://jsnjack.github.io/android-apps/, so a phone installs an update by tapping Install there. Signing with the debug key
is deliberate: it matches dev installs, so the release updates an existing
widget in place; a differently-signed APK would require uninstalling first.

`make apk`, `make release-apk` and `make release` stamp the widget version from
`monova`. The numeric version code is `major * 1,000,000 + minor * 1,000 + patch`.
A direct Gradle build without `-PappVersion` keeps the original development
version; use `make apk` for builds intended to update a released widget.

Run `make android-check` from the repository root to build the widget APK and
run its JVM tests and Android lint. `make release` requires this Android gate
and the Go `make check` gate to pass before uploading artifacts.

Commit changes and push `master` before running `make release`; it refuses a
dirty checkout or a commit that differs from `origin/master`. `grm` uploads
the CLI archives and the APK to the GitHub release `v<monova version>` with its
own token, then `make publish-apk` replaces the APK on the install page with
`gh` (run it again to retry).

`adb install -r` redelivers `APPWIDGET_UPDATE` to existing widget instances,
so reinstalling already forces a refresh and re-arms the 15-minute periodic
WorkManager refresh. Manual refresh now lives on a
**non-exported** receiver (`ManualRefreshReceiver`) so other apps can't
trigger it — which also means the old
`am broadcast … ACTION_MANUAL_REFRESH` command no longer reaches it from the
adb shell. To force a refetch without reinstalling, tap the timestamp pill.
Turning the screen on refreshes a forecast older than 4 minutes: a non-wakeup
alarm (`ScreenOnRefresh`) waits while the screen is off and is delivered as it
turns on. `adb shell dumpsys alarm | grep -A4 surfly` shows it armed; the
periodic worker is the floor and re-arms it after a reboot.

## Visual iteration via screenshots

`adb` can pull the phone's framebuffer — useful when an agent is
iterating on widget visuals and needs to *see* what changed:

```bash
adb shell input keyevent KEYCODE_WAKEUP    # if screen is off
adb exec-out screencap -p > /tmp/phone.png
```

The lock screen can't be bypassed via adb — the human has to unlock
the phone manually before the home screen is visible. After that, the
agent can `Read /tmp/phone.png` directly to view it.

> **Stale-frame gotcha.** Right after `adb install -r`, the One UI launcher
> can show a *composited/stale* widget frame for several seconds — old and new
> content superimposed (e.g. a doubled headline, overlapping panels), made
> worse by the Auto-mode two-pass refresh applying two full updates ~2 s apart.
> It is not a layout bug. Force a clean redraw before trusting a screenshot:
> `adb shell input swipe 900 1200 100 1200 200 && adb shell input swipe 100 1200 900 1200 200`
> (swipe to the next home page and back), then re-`screencap`.

## Runtime debugging

Logcat — widgets only briefly host a process during refresh, so live
`--pid` filtering usually catches nothing. `make logs` (repo root) follows
the app's one tag, `RainWidget` (`LOG_TAG` in `LogTag.kt`), whatever the
process. To read the buffer after the fact, crashes included:

```bash
adb logcat -d | grep -E 'AndroidRuntime|RainWidget|surfly\.weather'
```

WorkManager state (next periodic tick, queued one-shots, recent failures):

```bash
adb shell dumpsys jobscheduler | grep -A 20 surfly.weather
```

## Device test record

Device: the Galaxy A56 named under "Target device" above. The repository
records what was seen on it, not what each release was tested with:

- `dumpsys activity broadcasts` showed Android holding the `USER_PRESENT`
  broadcast for the cached widget, which led to the screen-on refresh
  ([docs/widget.md](../docs/widget.md)).
- A widget drawn as a single bitmap stayed light after One UI switched to
  dark mode while the process was dead, which led to updates that carry both
  themes ([docs/widget.md](../docs/widget.md)).
- Right after `adb install -r`, the One UI launcher showed stale widget
  frames (see "Visual iteration via screenshots" above).

The Android version each of these was seen on, what each release was tested
with, and what has not yet run on a device: not recorded yet. Add them here
after the next device test.

## Widget configuration (per-instance, at runtime)

When the widget is dropped on the home screen, a small dialog opens:

- **Server URL** — pre-filled from the previous widget's value or the
  hardcoded `DEFAULT_URL` in `WidgetPrefs.kt`. Override at runtime per
  widget instance.
- **Location** —
  - *Auto* — a current coarse fix each refresh, re-requested whenever the
    last-known fix is stale (>30 min) or inaccurate (>5 km). Needs location
    permission, plus **Allow all the time** (background) for fresh fixes
    while the screen is off or you're travelling. When no trustworthy fix is
    available it shows **No location** rather than silently using the
    server's IP.
  - *Fixed name* — forward a place name to the server.
  - *Fixed coords* — explicit lat/lon.
  - *Server IP* — let the server's MaxMind fallback decide; least
    accurate on cellular, no permissions.
- **Refresh cadence** — when the screen turns on and about every 5 minutes
  while it stays on (only forecasts older than 4 minutes), a 15-minute
  WorkManager periodic floor, and explicit tap-to-refresh.

Tap the chart to open the PWA in the browser. Tap the small refresh
icon (top-right) to force an immediate fetch.

## Cleartext HTTP — intentional

`res/xml/network_security_config.xml` permits cleartext to **any host**
via `<base-config cleartextTrafficPermitted="true">`. One APK works for
a LAN IP, a VPN-internal hostname, or a public HTTPS URL with no
rebuild. HTTPS still validates against the system CA store. APKs are distributed
only through the project's GitHub releases; the user chooses the server when
configuring the widget.
