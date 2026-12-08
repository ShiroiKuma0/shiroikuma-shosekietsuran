# shiroikuma-shosekietsuran

A fork of [Aryan-Raj3112/episteme](https://github.com/Aryan-Raj3112/episteme) (AGPL-3.0) — a
multi-platform document / e-book reader. Our Android build: package `shiroikuma.shosekietsuran`, label
**「白い熊 書籍閲覧」**, installable side-by-side with upstream Episteme.

Sync, commit and release are the global skills “up”, “c”, “p” with the sheet
`~/.claude/skills/up/repos/shiroikuma-shosekietsuran.md`.

## Branch & remote model (same as the sister forks)

- `origin` = `git@github.com:ShiroiKuma0/shiroikuma-shosekietsuran.git` (ssh) — our fork.
- `upstream` = `https://github.com/Aryan-Raj3112/episteme.git` (https, fetch only; push address `DISABLED`).
- **`main`** mirrors upstream Android releases by **tag** (pattern `v<X.Y.Z>-oss`, e.g.
  `v1.0.51-oss`; ignore the `windows-*` tags). No fork work lives on `main`.
- **`custom`** carries all our work, rebased onto `main` on each new upstream release. **All
  development happens on `custom`.**
- **Do not rename the `com.aryan.reader` code namespace** — only the installed `applicationId`
  differs (`shiroikuma.shosekietsuran`). Renaming would make every rebase a mass-conflict.

## Build, versioning, signing

- **Build env (this machine):** default `java` is JDK 11. Always:
  `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ANDROID_HOME=/home/shiroikuma/android-sdk`.
- **Build:** `./gradlew buildApk` (assembles `ossRelease`, signed; copies the APK to `~/tmp`,
  refusing a name that already exists, and raises `BUILD_NUMBER` and `FORK_VERSION_CODE`). Fast dev
  iteration: `./gradlew :app:assembleOssDebug`.
- **Lambda-capture check:** `buildApk` fails when a lambda captures more than 250 of the 255
  argument words (the reader composables are close to it). Fix it by moving logic into top-level
  helpers or bundling captured locals into one state holder, never by raising the margin.
- **Versioning:** upstream's `versionCode` / `versionName` literals stay in
  `app/build.gradle.kts` → `defaultConfig` (rebase-friendly); the fork lines directly below them
  set the real values: `versionName = "<upstream>+<BUILD_NUMBER padded to 3 digits>"`,
  `versionCode = FORK_VERSION_CODE`. Both keys live in `gradle.properties`; `FORK_VERSION_CODE` is
  a plain number that only ever rises. `VERSION_CODE` / `VERSION_NAME` in `gradle.properties`
  belong to the bundled PdfiumAndroidKt POM block, not to the app. The upstream `.oss` appId suffix
  and `-oss` versionName suffix are removed in the `oss` flavor.
- **The counter is zero-padded to three digits wherever it is text** — `versionName`, the APK
  filename and the release tag (`1.0.52+020`, never `+20`) — so those lists sort in build order;
  Adopted 2026-08-16, from `1.0.52+020` onward.
  **Releases published before that keep their unpadded tags** (`1.0.52+16`, …) — never retag them.
- **APK filename:** `shiroikuma-shosekietsuran_<versionName>_arm64-v8a.apk` (single-ABI arm64 build via
  `ndk.abiFilters`).
- **Signing:** release signed from gitignored `keystore.properties` →
  `~/.android-keystores/shiroikuma-shosekietsuran.jks` (alias `shosekietsuran`). The properties are mapped onto
  upstream's `MYAPP_RELEASE_*` local.properties mechanism, so upstream's signing blocks stay
  untouched. The password is in 白い熊's keystore registry, never anywhere in this repository's
  tracked files.
- **Label:** `白い熊 書籍閲覧`. ⚠ The launcher label comes from the **oss flavor override**
  `app/src/oss/res/values/strings.xml` → `app_name` (flavor source sets win over `main`); also set
  `app_name`, `app_name_oss` and `about_app_name` in `app/src/main/res/values/strings.xml`.
- **Branding:** no user-visible "Episteme" anywhere — replaced with `白い熊 書籍閲覧` across
  `values*/strings.xml` (all locales), the oss override, and the Bubble-Zoom toast in
  `PdfViewerScreen.kt`; the sync directory is `ShiroikumaSyncData` (`LOCAL_FOLDER_SYNC_DATA_DIR` in
  `shared/.../LocalFolderSync.kt`). License headers, log tags, User-Agent and resource *key names*
  (e.g. `desktop_support_episteme_desc`) intentionally keep the upstream wording.
- **Delivery:** the APK lands in `~/tmp`, then `/after-build` pushes it to `/sdcard/tmp/`; 白い熊
  installs it from the on-device file manager (never `adb install`).

## Working rules (override harness defaults where noted)

- **No `Co-Authored-By: Claude` / "Generated with Claude" trailer** in commits or PR bodies — end
  the message at the last line of the body. (Overrides the harness default; global rule in
  `~/.claude/CLAUDE.md`.)
- **Never `adb install` / `adb uninstall`** — 白い熊 installs manually from `/sdcard/tmp/`.
