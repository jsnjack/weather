# Android Project Conventions

Use alongside `AGENTS.universal.md` and any other language conventions that
apply. These rules cover standalone Android apps and Android modules inside
other projects. Keep app-specific paths, package IDs and setup instructions in
the project's `AGENTS.md` and README.

## Project and toolchain

- Use Kotlin and the committed Gradle wrapper. All apps share this toolchain
  and move to a new one together, after checking compatibility:

  | Component | Version |
  |-----------|---------|
  | Gradle | 9.8.1 |
  | Android Gradle Plugin | 9.4.1 |
  | Kotlin and its plugins | 2.4.21 |
  | `compileSdk` and `targetSdk` | 37 |
  | Build tools | 37.0.0 |
  | Compose BOM (Compose apps) | 2026.09.00 |
  | Build JDK (`gradle/gradle-daemon-jvm.properties`) | 25 |
  | Java source and target | 17 |

  An app with a lower `targetSdk` says why beside it. A library shared by
  several apps has one version in all. Each dependency outside AndroidX and
  kotlinx has a comment saying what the app needs it for.
- Lock every resolved dependency, transitive ones and the build's plugins
  included, so a build uses only versions that someone reviewed. Each module
  calls `dependencyLocking { lockAllConfigurations() }` with
  `LockMode.STRICT`, and the root `build.gradle.kts` and `settings.gradle.kts`
  call `activateDependencyLocking()` on their `buildscript` classpath. Commit
  the generated `gradle.lockfile`, `buildscript-gradle.lockfile` and
  `settings-gradle.lockfile`; never edit them by hand. After a dependency or
  toolchain change, `make lock` deletes them and writes them again with
  `--write-locks`. It runs `:app:dependencies` with the Gradle tasks of
  `make check` (`make android-check` in a mixed repo), then those of
  `make release-apk` in a second run, because some configurations, such as
  `androidApis`, resolve only inside a build task. Until then, a new or
  raised version fails the build, and a lowered one stays at the locked
  version.
- Builds must work from a terminal without Android Studio. Any Java 17 or
  newer runtime starts `./gradlew`; Gradle runs the build on the pinned JDK,
  downloaded into `~/.gradle/jdks/`. Change it with
  `./gradlew updateDaemonJvm --jvm-version=<version>`. Commit
  `org.gradle.java.installations.auto-detect=false` in `gradle.properties`:
  otherwise Gradle may pick a system Java that has no compiler (Fedora's
  `java-25-openjdk` without `-devel`) and the build fails.
- Locate the SDK with `ANDROID_HOME` or ignored `local.properties`, and
  document a command-line bootstrap. Once the SDK licence is accepted, Gradle
  installs the pinned platform and build tools, as it does the JDK. Tools not
  pinned in the repository (a Java runtime to start Gradle, the SDK with its
  licence, `adb`) print an install command when missing and fail.
- Reuse the user's Gradle caches. Do not run `clean`, disable caches or create
  a separate Gradle home for routine builds.
- Keep the application ID stable so updates preserve installed app data.
  Document the supported Android versions, and the compatibility effect of any
  change to the SDK requirements.

## Application code

- Keep Activities, widgets and receivers thin. Put parsing, calculations and
  other logic that does not need Android in plain Kotlin with JVM tests,
  conventionally in a `core` package.
- Kotlin is public by default, so the universal rules for exported symbols
  (doc comments, tests for new functions) apply to that plain-Kotlin logic,
  with tests in `src/test` under the same package.
- Run network and disk operations away from the main thread. Give requests
  timeouts and handle unavailable networks without crashing the app.
- Use lifecycle-aware work and WorkManager for persistent background jobs.
  Document widget refresh cadence and permissions; device background limits
  can delay scheduled work.
- Request only needed permissions. Export only components that must receive
  external intents, and validate those inputs. Document intentional network
  security exceptions such as configurable HTTP server access.
- Use resources for UI text, colours and themes. Check light and dark themes
  and relevant screen or widget sizes when changing the UI.
- Each app has one logcat tag, defined once as a constant, for `make logs`.
  The app uses logcat instead of the universal debug flags. Avoid logging
  secrets or personal location data.
- Decide backup explicitly. With backup on, `dataExtractionRules` lists what
  goes into backups and device transfers. With backup off, set
  `allowBackup="false"` and add `dataExtractionRules` that exclude every
  domain from both: on Android 12 and higher, some manufacturers' devices
  still copy the app's data to a new device when only the flag is off.
- R8 removes classes that a library finds by name or reflection. Keep them in
  `proguard-rules.pro` with a comment naming the library: kotlinx.serialization
  needs the app package's generated serializers and companions kept, and ML
  Kit its component registrars' constructors.

## Go and Kotlin in one project

- When Go and Kotlin implement the same protocol, format or rendering, change
  both in the same commit. Cross-check them with test vectors both suites
  assert, a Go test that reads the Android resource, or an interop test.
- To pair, the app scans a QR code with the server's address and a
  short-lived one-time code (plus the certificate fingerprint with TLS) and
  exchanges the code for a token. The token is never logged or backed up.

## Make commands and validation

Expose these commands from the repository root:

| Command | Convention |
|---------|------------|
| `make build` | Build the primary project artifact; a standalone app produces an APK in `bin/`. |
| `make apk` | Build the Android APK in a mixed-language repo, using the same version stamping as releases. |
| `make test` / `make lint` | Run JVM tests and Android lint in a standalone app. |
| `make android-check` | Build the APK, run JVM tests and Android lint in a mixed-language repo. |
| `make check` | Run the primary project's validation gate; in a standalone app, the format step, APK build, JVM tests, Android lint and the `AGENTS.md` size check. |
| `make lock` | Write the Gradle dependency lockfiles again after a dependency or toolchain change. |
| `make install` | Explicitly install with `adb install -r`; never install as a build or check side effect. |
| `make logs` | Show the app's log with `adb logcat -s <Tag>`. |
| `make release-apk` | Build, sign and verify the release APK; delete it and fail when its certificate differs from `APP_CERT_SHA256`. |
| `make release` | Validate, build the signed release APK, upload it to the app's GitHub release and the install page. |
| `make publish-apk` | Put the signed release APK on the install page again, to retry that step. |
| `make standards` | Refresh the committed convention files from `jsnjack/standards`. |

Run `make check` after changes. In mixed-language repositories, also run
`make android-check` when Android code, toolchain or release behavior changes.
Releases must pass both gates. Test behavior and failure cases; do not add tests
that merely restate configuration. Changes that affect shrinking, widgets,
permissions or external app integration also need a device smoke test of the
release build; report when that was not done. Project documentation records
the device and Android version tested on, what was tested and what has not yet
run on a device.

Agents use `adb` on the user's phone or tablet only when asked, and never
uninstall the app or clear its data, even to get past a signing or version
error. The screen locks during long sessions and adb cannot unlock it: check
`topResumedActivity` in `adb shell dumpsys activity activities` before tapping
or taking a screenshot, and stop and ask the user when the screen is locked.

## Versioning

Derive the release version from `monova` and the universal `M` / `m` / `p`
commit prefixes. Pass it to Gradle as `-PappVersion=major.minor.patch`; use
that value for `versionName` in both local APKs and hosted releases.

Use this numeric mapping for `versionCode`:

```text
major * 1,000,000 + minor * 1,000 + patch
```

Minor and patch must each be below 1,000. Keep the result within Android's
version-code limit. Every release must have a code greater than the last
released one. Preserve any initial version-code floor needed
to update existing installations. A development fallback is allowed when no
version property is supplied; document it and use Make for release builds.

Check the latest published code before installing a local APK over a
released build. Its code must be at least as high and its signing certificate
must match.

## Signing and private files

All personal apps are signed with one key, named by its certificate
SHA-256 `53d59cccec238bea3efb034a95734a69134d15b220330c2bab7ebedbb6613ebf`.
It is the debug keystore `~/.android/debug.keystore` (alias
`androiddebugkey`), so debug builds and releases install over each other. It
is a permanent signing asset: Android refuses an update signed with another
key, so changing keys means uninstalling and losing the app's data. Copy the
keystore to a new machine before its first Android build, or the build tools
create a different key there. Makefiles set `APP_CERT_SHA256` to the
fingerprint; `KEYSTORE=` overrides the path.

Release builds are optimized, non-debuggable, built locally and signed by
`apksigner` from the pinned build tools; a debug key does not make a debug
build.

Keep keystores, passwords and SDK paths out of Git, public artifacts and logs.
Use ignored local files with restricted permissions; a copy of the key lives
in the install page repository's ignored `private/` folder, with an encrypted
backup. Check certificate fingerprints rather than printing private key
material. APK contents are downloadable from a release; obtain the owner's
agreement before publishing a private app for the first time.

## Release

Apps are published as signed APKs on their GitHub releases and on the shared
install page https://jsnjack.github.io/android-apps/, where a phone or tablet
installs them with one tap. There is no F-Droid repository and no GitHub
Actions workflow.

1. The user commits the app changes and pushes the release commit to
   `origin/master`; an agent does this only when explicitly asked.
   `make release` must reject a dirty checkout or a commit that differs from
   the remote release branch.
2. Run the required validation and `make release-apk`.
3. Upload the APK and any other release artifacts with the project's existing
   `grm release` command to the release `v<monova version>`. Give the APK a
   fixed file name so the latest release's download link stays stable.
4. Last, `make publish-apk` replaces the app's APK on the `apps` release of
   `jsnjack/android-apps`, with the version as the asset's label:
   `gh release upload apps bin/release/<app>.apk#$(monova) --clobber --repo jsnjack/android-apps`.
   It needs an authenticated `gh`; run it again to retry. `make status` in
   that repository lists apps whose latest release is not on the page.

Before its first release, a new app needs four entries in
`jsnjack/android-apps`: in the app list in `index.html`, in `status.sh`, in
the README's table, and in `icons.py`, followed by `make icons`.

## Keeping conventions current

Commit `AGENTS.android.md` beside `AGENTS.universal.md` in each Android app
repository and link both from its root `AGENTS.md`. Mixed Go/Android projects
also retain `AGENTS.go.md`. Update `make standards` to download all applicable
files from the standards repository; use failing HTTP requests so an error page
does not silently replace a convention file.

Project documentation must state the APK path, build prerequisites, signing
policy, version stamping and release command. Keep app-specific exceptions
explicit rather than duplicating the shared rules.

References: [Android app signing](https://developer.android.com/studio/publish/app-signing),
[Android versioning](https://developer.android.com/studio/publish/versioning),
[Android 12 backup](https://developer.android.com/about/versions/12/behavior-changes-12#backup-restore).
