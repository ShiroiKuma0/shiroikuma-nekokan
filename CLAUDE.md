# shiroikuma-nekokan

**白い熊 猫管** — a fork of [Catima](https://github.com/CatimaLoyalty/Android) (GPL-3.0), the
loyalty-card & membership-card wallet. Package `shiroikuma.nekokan`, label **"白い熊 猫管"**,
installable side-by-side with upstream Catima.

## Branch & remote model (same as the sister forks)

- `origin` = `git@github.com:ShiroiKuma0/shiroikuma-nekokan.git` (ssh) — our fork.
- `upstream` = `https://github.com/CatimaLoyalty/Android.git` (https).
- **`main`** tracks the latest upstream **release tag** (current base `v2.46.1`).
- **`custom`** carries all our work, rebased onto `main` on each new upstream release. **All
  development happens on `custom`.**
- **Do not rename the `protect.card_locker` code namespace** — only the installed `APP_ID` differs
  (`shiroikuma.nekokan`). Renaming would make every rebase a mass-conflict.

## Skills (`.claude/skills/`)

- **`build-apk`** — build the signed release APK (foss flavor) via the `buildApk` Gradle task, then
  deliver it automatically via the global `/after-build` skill (adb push to `/sdcard/tmp/` if a
  phone is connected, else scp to skhw) — **no transfer prompt**; never pause to ask how to
  transfer.
- **`upstream-new-version`** — check upstream Catima for a newer release tag; **⛔ before any
  rebase, present a proceed-gated descriptive table of the new upstream version's features and wait
  for 白い熊's explicit go-ahead**; then advance `main`, rebase `custom`, reset `BUILD_NUMBER`,
  build the new `+1`.
- **`publish-version`** — publish the latest tested APK as a GitHub release of the fork: tag
  `<version>` (no `v` prefix), attach the APK, refresh the fork README + the fork block at the top of `CHANGELOG.md`,
  keep the default branch on `custom`. Pin `gh` with `-R ShiroiKuma0/shiroikuma-nekokan` (the
  `upstream` remote otherwise wins).

## Build, versioning, signing

- **Build env (this machine):** default `java` is JDK 11 (can't run modern Gradle). Always:
  `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ANDROID_HOME=/home/shiroikuma/android-sdk`.
- **Build:** `./gradlew buildApk` (foss-flavor release, signed; copies the APK to `~/tmp` and bumps
  `BUILD_NUMBER`). Fast dev iteration: `./gradlew :app:assembleFossDebug` (side-by-side installable
  — debug has a `.debug` applicationId suffix). We never build the `gplay` flavor.
- **Versioning** (`gradle.properties`): `VERSION_NAME`/`VERSION_CODE` track upstream release tags;
  `BUILD_NUMBER` is our increment (bumped every build, reset to 1 on each new upstream version).
  Fork `versionName = "<VERSION_NAME>+<BUILD_NUMBER zero-padded to 3 digits>"` (`2.44.0+002`) — the
  padding is applied when the name is built, `BUILD_NUMBER` stays a plain integer in
  `gradle.properties`, and it keeps builds in order wherever they are read as text.
  `versionCode = VERSION_CODE * 10000 + BUILD_NUMBER`, unpadded (Catima 168 → `1680001`, …). APK
  filename: `shiroikuma-nekokan_<versionName>_arm64-v8a.apk` (no NDK → universal APK; `arm64-v8a`
  is just the filename convention).
- **Signing:** release signed from gitignored `keystore.properties` (committed
  `keystore.properties_sample` documents the keys) →
  `~/.android-keystores/shiroikuma-nekokan.jks` (alias `nekokan`). Password recorded in
  `~/〇/[666] 私資料/[666][27] 暗号/android-keystores.org` (jks backup in `android-keystores/`
  next to it). Losing it loses the signing identity.
- **Delivery:** APK to `~/tmp`, then `/after-build` (adb push to `/sdcard/tmp/` or scp to skhw);
  **the user installs from the on-device file manager** (never `adb install`).

## Working rules (override harness defaults where noted)

- **No `Co-Authored-By: Claude` / "Generated with Claude" trailer** in commits or PR bodies — end
  the message at the last line of the body. (Overrides the harness default; global rule in
  `~/.claude/CLAUDE.md`.)
- **Never commit or push until the user says "Push".** Treat the working tree as scratch between
  "Push" commands; multiple uncommitted fixes can stack. "Push" = `git commit` + `git push origin
  custom` (and `main` after an upstream sync). The user tests each build on-device first.
- **After every successful build, deliver the APK automatically via `/after-build`** — never ask
  how to transfer it, never pause.
- **Commit subjects:** plain descriptive summary, no prefix.
- **`CHANGELOG.md` is unified** (白い熊, 2026-11-29; it was a separate `CHANGELOG-shiroikuma.md`
  until then): the fork's releases stand at the very top, as `## 白い熊 猫管 <tag> — <date>`, above
  upstream's `# Changelog` heading; upstream's text below it is never edited, so a rebase merges
  the file cleanly. The app no longer embeds the file (Catima 2.45.0 dropped the copy).

## Repo layout (upstream Catima)

- `app/src/main/java/protect/card_locker/` — sources (mixed Java + Kotlin, some Compose):
  `MainActivity`, `LoyaltyCardViewActivity`, `LoyaltyCardEditActivity`, barcode handling via ZXing
  (`com.journeyapps:zxing-android-embedded`), import/export (`importexport/`), `DBHelper`/SQLite
  persistence, widgets (`ListWidget`), ACRA crash reporting (foss flavor only).
- `app/src/main/res/` — View-based layouts + some Compose; ~55 translated locales (label change
  therefore lives in the **non-translatable `sk_app_name`** string + manifest, never in the
  translated `app_name`).
- Flavors: `foss` (default, we ship this), `fdroidLegacy` and `gplay`. minSdk 23, targetSdk 37,
  JDK 21. Modules: `:app`, `:shared` (Wear Bluetooth protocol/security + `ForegroundColorHelper`)
  and `:wear` (upstream's Wear OS app — never built here).
- Tests: `./gradlew :app:testFossDebugUnitTest` (Robolectric).

## Fork identity (the standing customization layer)

| What | Value | Where |
| --- | --- | --- |
| App id | `shiroikuma.nekokan` | `gradle.properties` → `APP_ID` |
| Namespace | `protect.card_locker` (never rename) | `gradle.properties` → `APP_NAMESPACE` |
| Label | `白い熊 猫管` | `sk_app_name` in `values/strings.xml` + manifest `android:label` |
| Icon | black-yellow traced Catima glyph (yellow `#FFFF00` line-art on black, adaptive) | `drawable/ic_launcher_*`, `mipmap-anydpi-v26/` |
| Version logic | `forkVersionName`/`forkVersionCode` + `base { archivesName }` + `buildApk` task | `app/build.gradle.kts` |
| Signing | `keystore.properties` (gitignored) → `~/.android-keystores/shiroikuma-nekokan.jks` | `app/build.gradle.kts` |

## Current status

**Released `2.46.1+002`** (2026-11-29; tag `2.46.1+002`, APK attached). Based on upstream **Catima
`v2.46.1`** (versionCode **1010**, so our line is `10100000 + N`; 122 unit tests green). `+001` was
a test build only and is not a release. Upstream 2.46.1 changed only the list widget (thumbnails
scaled to Android 17's widget memory cap, at most 26 cards plus a “View more” tile, taps routed
through a broadcast to `ListWidget`); the fork guards upstream's division by the card count in
`ListWidget.kt` (`coerceAtLeast(1)`) — **keep that line through a rebase until upstream fixes it**.
The rebase conflicted in `app/build.gradle.kts` (version lines) and `values-lv/strings.xml`.

`+002` closes what the black-yellow skill gained since `2.46.0+002`: **“App language” is the first
section of the UI page** (`SkSection.LANGUAGE`, first also in a stored order that does not name it);
`shiroikuma/SkLanguage.kt` holds the picker (the dialog of 2026-11-27, flags
`drawable-nodpi/sk_flag_*.png` rendered by `tools/sk_flags.py` and looked up by name — add a keep
rule if resource shrinking is ever switched on), writes **upstream's own language preference**
(`settings_key_locale`, upstream's `el-rGR` format; no second stored value), filters upstream's
dropdown in Settings (`offeredValues`, one hook line in `SettingsActivity.setupLocalePreference`)
and re-asserts the choice in `LoyaltyCardLockerApplication.onCreate`. **`res/xml/locales_config.xml`
is upstream's file, cut down to the fork's short list of 39** (four fifths or more of upstream's
strings, one row per language) — an upstream sync that touches it conflicts there; keep the short
list and re-measure. `shiroikuma/SkTooltips.kt` replaces the platform's long-press tooltip from
Android 11 on (watched from `CatimaAppCompatActivity.onPostCreate`), and `SkFirstLineIcon` in
`SkRows.kt` centres row icons on the label's first line. The fork's strings are 182 keys in both
languages. **Not yet checked on the device** as of the publish.

Previously **released `2.46.0+002`** (2026-11-24; tag `2.46.0+002`, APK attached). Based on upstream **Catima
`v2.46.0`** (versionCode **1008**, so our line is `10080000 + N`; `compileSdk`/`targetSdk` 37; 122
unit tests green). `+001` was a test build only and is not a release. The 2.46.0 rebase conflicted
in `app/build.gradle.kts`, locale `strings.xml`, `LoyaltyCardLockerApplication.java` and
`gradle/libs.versions.toml` (ACRA stays removed); twenty new occurrences of the app name in seven
locales were rebranded — **never let a search-and-replace touch a resource `name=`** (it broke
`importCatimaMessage` in `values-sv` once).

That release **applied the black-yellow theme fully, the MIXED way** (白い熊, 2026-11-23): upstream's
layouts are untouched; the `SkBlackYellow` overlay holds no colour and points every colour
attribute at `@color/sk_role_…` (`values/sk_roles.xml`, default `values/` only), over which
`SkPalette` lays the stored colours with a `ResourcesLoader` (Android 11+) built by
`com.google.android.material.color.SkColorLoaderBridge`; the fork's own layouts carry no colour and
are painted in code. The role table is `shiroikuma/SkTheme.kt` — `SkSlot` (76 roles in 15
`SkSection`s), `SkIconRole`, `SkSectionColor` — stored under `sk_` keys in the default preferences.
`SkViewInflater` (the theme's `viewInflaterClass`) gives pills, outlined switches, selection marks,
ring FABs and tabs; menus use app copies of AppCompat's two `abc_*_menu_item_layout.xml` with
`SkPillMenuItemView` (re-copy them when AppCompat moves past 1.8.0) and the `SkMenuPills` table by
menu item id; `SkPreferenceRows` gives the settings rows their icons by preference key;
`SkToast.makeText` replaces `Toast.makeText` at every call site (a new upstream toast must be
switched over after a rebase); the three platform-read shapes are `@Keep` drawable classes in
`drawable-v24/`. `SkUiActivity` is the folding page with the chip index. Upstream's Theme list and
OLED switch are removed from `preferences.xml`, and `Settings.getTheme()` answers from the
background role's luminance. The fork's strings live in `values/sk_strings.xml` and
`values-ja/sk_strings.xml` (178 keys then, all translated — keep the key sets equal).

Previously **released `2.45.1+001`** (2026-10-02; tag `2.45.1+001`, APK attached, default branch `custom`;
`README.md` + the fork changelog track it). Previously `2.45.0+004` (2026-09-05),
`2.45.0+003` (2026-09-04) and `2.45.0+001` (2026-08-14). Based on upstream **Catima `v2.45.1`**
(versionCode **1004**, so our line is `10040000 + N`): list-widget refresh on card open, pkpass/PDF
import from network locations moved off the main thread (`MainActivity`, `ScanActivity`,
`PkpassesParser`, and `Utils.retrieveBarcodesFromImage` now throws instead of toasting, with a new
`Utils.showToast`), a Wear sync crash fix with Bluetooth off, AGP 9.4.1 / Kotlin 2.4.20, and new
`MainActivityTest`/`ScanActivityTest` (115 unit tests green). The 2.45.1 rebase conflicted only in
`app/build.gradle.kts` (version lines) and 15 locale `strings.xml` (retranslated brand strings);
Weblate's new translations of the four Wear/widget strings naming the app were rebranded in 24
locales. Upstream versionCodes follow its 2.45.0 scheme: Android releases start at 1000 and use
**even** codes, the odd ones belonging to its `fdroidLegacy` flavor (our line moved from
`1680000 + N` to `10020000 + N` at 2.45.0). Catima 2.45.0 added the **Wear OS companion**: two new Gradle
modules (`:shared`, `:wear` — we build neither, though `:app` now depends on `:shared`), a
Bluetooth `connectedDevice` foreground service under `wearos/` with trusted-device pairing and
allow/block lists, a **Smartwatch support** settings category (sync switch OFF by default), and
the removal of the embedded changelog (About → *Version history* just links out now; the
`copyRawResFiles` task no longer copies `CHANGELOG.md`). `Utils.needsDarkForeground` moved to
`:shared` as `ForegroundColorHelper`. Since AGP 9.3.1 / Kotlin 2.4.10 the **release unit-test task
no longer exists**: run `./gradlew :app:testFossDebugUnitTest`, not the old
`:app:testFossReleaseUnitTest` (115 tests green on 2.45.1). Upstream strings naming *this* app
are rebranded as usual; the Wear token-mismatch warning keeps “the Catima Wear OS app”, which
names the unforked watch-side app. The fork so far: identity + fork versioning +
signing + skills; the black-yellow traced launcher icon (adaptive + legacy mipmaps, splash,
welcome logo, widget preview); the complete string rebrand (default + 54 locales, incl.
transliterations/inflections; card-export filename `shiroikuma-nekokan_<date>.zip`); the
**白い熊 猫管 UI** theming layer (`protect.card_locker.shiroikuma.*` — SkUiActivity page with
Settings entry + long-press-⋮ shortcut, RGBA slider color pickers with recent-color boxes,
external fonts with glyph-rendered list + per-role weight/size, border/roundness sliders to 0,
SkBlackYellow overlay replacing Material You, SkStyler runtime application incl. card rows and
the Compose About screen); the **Export/Import full-app backup** (`SkEximport` +
`SkEximportPanel` — first UI-page section with a last-export status line, settable SAF
directory, categories All cards / UI / App settings as a manifest zip with nested `cards.zip` +
type-tagged prefs JSON + fonts, merging partial import, live n/total progress with cancel via a
per-card `CatimaExporter` hook, owned black-yellow dialog surfaces with pill buttons, success
auto-close chain with Restart now / Later); the **kxkb page format** (1 px section
hairlines, text-wide 20 sp/2.5 dp + 17 sp/1.5 dp underlined headings, 36/54/72/90 dp indent
ladder); and the **保存復元 automation contract** (`SkStateExportReceiver` + `SkAutomation` —
exported token-gated `EXPORT_STATE` / `LIST_CATEGORIES` / `CANCEL_EXPORT`, the four-field
`id⇥label⇥parent⇥on|off` category list seeded from `Cat.defaultOn` (which the in-app panel's
checkboxes also read), the fire-and-forget cancel that flags the run, unwinds it between entries,
deletes the partial file and replies `ERROR:cancelled` once, the same category ZIP run headlessly via
`SkEximport.headlessTarget`, `path` → configured dir → `ERROR:no-directory`, single-fire plain
broadcast reply `OK:<path>|<bytes>|<human>|<n> categories` with no binder and no ordered-result
reliance, 500 ms-throttled real-count progress, an OFF-by-default switch + copy/regenerate token
row + All-files-access row inside the Export/Import section, `MANAGE_EXTERNAL_STORAGE` declared
for absolute-path writes, and the family backup name
`shiroikuma-nekokan_<yyyy-MM-dd_HH-mm-ss>.zip`).

`2.45.0+003` adds **automation contract v2** (`SkAutomation` + `SkAutomationCallers` /
`SkAutomationJobs` / `SkAutomationProvider` / `SkAutomationDataService` / `SkAutomationProgress`):
`automation_enabled` now defaults **on** and the token became the opt-in
`automation_require_token` (**off**), both resolved by one `SkAutomation.refuse()`, with a token
sent to an app that does not want one **ignored, never refused**; a `ContentProvider` at
`${APP_ID}.automation` (`describe`/`export`/`import`/`cancel`) whose caller is checked by exact
package name, uid and **pinned signing certificate**, moving the archive through a caller-supplied
`ParcelFileDescriptor` — `import` exists **only** there, since the receiver is exported with no
permission; a `specialUse` foreground service whose `stop()` goes foreground even on a start it
cannot service (skipping it kills the app with `ForegroundServiceDidNotStartInTimeException`); the
three `shiroikuma.automation.*` `<meta-data>` discovery entries and a `<queries>` naming
**both** `shiroikuma.oyokanri` and `shiroikuma.jiyusagyoban` (`getPackageInfo` /
`getPackagesForUid` are visibility-filtered, so without it the *identity* check fails, not just the
reply); the `cards.images` **sub-option** (parent `cards`, default **on** — photographs are neither
derived nor re-creatable, so the off-by-default rule does not apply; honoured on import too via
`CatimaExporter.setIncludeImages` and nested-archive stripping); synchronous `commit()` of imported
preferences (the caller `SIGKILL`s us on success and an `apply()` in flight is lost); and a
spooled, streamed import so a large restore no longer holds the archive twice in heap.

**Open question for 白い熊, family-wide**: v2's defaults leave the *broadcast* half unauthenticated
by design, and 猫管's payload is scannable card barcodes written to a caller-chosen absolute path.
The defaults were implemented as specified and the risk stated in the 「Use authorization token?」
row rather than deviated from; `shiroikuma-universal-installer` and `shiroikuma-kako` raised the
identical shape. Do not flip either default unilaterally.

`2.45.0+004` removes the **ACRA crash reporter** — a tracker scan of `+003` reported it as the
app's one tracker, so the library is gone rather than disabled: the `acra-mail`/`acra-dialog`
dependency and its version-catalog entries, the `ACRA.init` block in `LoyaltyCardLockerApplication`,
the `useAcraCrashReporter` `BuildConfig` field, the 「Ask to send crash reports」 preference plus its
`setupCrashReporterPreference` wiring, and the About-page third-party credit. The built APK's dex
files contain no occurrence of `acra` (verified on the artefact); the five now-unused `acra_*`
strings stay in the default locale and its 54 translations, since deleting them would conflict with
every upstream Weblate sync. A comment stands where the dependency was so a rebase does not restore
it. `PRIVACY.md`'s 「Crash reporting privacy」 section (shown in-app under About) now states that the
fork carries no crash reporter and no analytics.

**Untested on-device as of the 2.45.0+003 publish**: the whole automation checklist, v1 and v2
alike — the gate, the category list (now with a real `parent` third field for `cards.images` and
the `on|off` fourth), a real export with `path` override, items subset, unknown id, no-directory,
progress broadcasts carrying `item`, `CANCEL_EXPORT` mid-run leaving the directory clean and
replying `ERROR:cancelled`, a cancel with nothing running staying silent, the token absent from the
ZIP — plus the entire provider surface (`describe` on a never-launched app, a refused caller, an
export and an import over a descriptor, a stale `job_id`). The app is **not in 自由作業盤's 保存復元
roster** yet — a wrapper task needs adding there, though v2 no longer needs the `%BR_Token_…`
settings lines unless the token switch is turned on.
