# Smart Calc

A fast, dark-theme calculator for Android with a basic mode and a scientific mode.
Works fully **offline**, requests **no permissions**, collects **no data**, and ships as a very small APK.

| | |
|---|---|
| App name | Smart Calc |
| applicationId / namespace | `com.developers_stop.smartcalc` |
| Min Android version | **Android 6.0 (API 23)** |
| Target / compile SDK | **36** |
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Version | 1.0.0 (`versionCode` 1) |
| Tests | 39 JUnit 4 tests, all green |


---

## 1. Features

### Basic mode
- `+  −  ×  ÷  %`, brackets, decimals, backspace, clear
- Correct operator precedence — `2+3×4 = 14`
- Smart percent — `200+10% = 220`, `200−10% = 180`, `50% = 0.5`
- Smart brackets — one `( )` key opens or closes itself, a missing `)` is auto-closed
- Live result preview while you type
- Long-press `⌫` to clear everything

### Scientific mode (toggle in the top bar)
- `sin cos tan`, `sin⁻¹ cos⁻¹ tan⁻¹`, `ln`, `log`, `√`, `x²`, `xʸ`, `x!`, `1/x`, `π`, `e`
- **DEG / RAD** switch
- Clean results — `sin(30) = 0.5`, `sin(180) = 0`, `tan(90)` reports "Undefined"

### Number handling
- Friendly errors: "Can't divide by 0", "Invalid input", "Undefined", "Result too large" (including overflow such as `2^1024`)
- Floating-point clean-up: `0.1+0.2 = 0.3`, while genuine differences such as `1E20+1E6−1E20` are preserved
- Up to **15 significant digits**; scientific notation (mantissa capped at 9 digits) for very large or very small values
- Thousands separators — `1,234,567.89`
- Continue from a result (`=` then `+`) or start fresh (`=` then a digit)
- Copy button, haptic feedback on every key

### History
- Last **100** calculations, stored offline in `SharedPreferences`
- Tap an expression *or* a result to reuse it; "Clear all" to wipe it
- Each entry remembers its DEG/RAD mode, so reusing `sin(30)` gives the same answer as before
- Reusing a trig expression opens Scientific mode automatically

### Interface
- **Auto-fitting display**: the result is drawn at the largest size that fits the screen width (56sp down to 28sp), and the preview line from 26sp down to 16sp. Past that floor the text keeps its size and the display scrolls sideways, starting at the right-hand end — the tail of a long number, or the digits you are typing, is always visible
- Portrait and landscape layouts
- TalkBack labels on every key
- AMOLED-friendly pure black theme (dark-only by design)

---

## 2. Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.1.21 (JVM target 17) |
| UI | Jetpack Compose, BOM 2025.06.01, Material 3 |
| Architecture | MVVM — `AndroidViewModel` + `StateFlow` |
| Math engine | Custom recursive-descent parser, **no third-party math libraries** |
| Persistence | `SharedPreferences` (no database) |
| Build | Gradle 8.13 (wrapper included), AGP 8.13.2, Kotlin DSL |
| Tests | JUnit 4, plain JVM — no Robolectric needed |
| Permissions | None |

> **Why these versions?** Newer Compose releases require compileSdk 37 and AGP 9. This set is pinned to a
> mutually compatible combination that builds against SDK 36 with current Android Studio. Upgrade later with
> Android Studio's *AGP Upgrade Assistant* and keep the `kotlin.android` and `kotlin.plugin.compose` plugin
> versions identical.

---

## 3. Project structure

```
SmartCalc/
├── README.md
├── settings.gradle.kts             rootProject name, repositories
├── build.gradle.kts                plugin versions (AGP 8.13.2, Kotlin 2.1.21)
├── gradle.properties
├── gradlew / gradlew.bat           Gradle 8.13 wrapper
├── store-assets/                   Play Store icon (512×512) + feature graphic (1024×500)
└── app/
    ├── build.gradle.kts            applicationId, SDK levels, dependencies, release signing
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml         no permissions, allowBackup=false
        │   ├── res/                        strings, dark theme, launcher icons
        │   └── java/com/developers_stop/smartcalc/
        │       ├── MainActivity.kt         edge-to-edge single activity
        │       ├── CalculatorViewModel.kt  StateFlow of CalcState + history
        │       ├── data/HistoryStore.kt    SharedPreferences read/write
        │       ├── engine/Evaluator.kt     recursive-descent parser (pure Kotlin)
        │       ├── engine/CalculatorCore.kt keypad rules as pure functions (pure Kotlin)
        │       ├── engine/Formatter.kt      number formatting (pure Kotlin)
        │       └── ui/{Theme.kt, CalculatorScreen.kt}
        └── test/java/com/developers_stop/smartcalc/engine/
            ├── EvaluatorTest.kt            19 tests
            └── CalculatorCoreTest.kt       20 tests
```

The three `engine/` files never touch an Android class. That is what lets the whole calculator be tested as
plain JVM code, and it keeps the UI a thin layer over it.

---

## 4. How it works

```mermaid
flowchart LR
  Key["Key tap"] --> VM["CalculatorViewModel.onKey"]
  VM --> Core["CalculatorCore.press(CalcState, key)"]
  Core --> Eval["Evaluator.evaluate(expression, degrees)"]
  Eval --> Core
  Core --> State["new CalcState"]
  State --> Screen["CalculatorScreen renders StateFlow"]
  Core -->|on equals| Store["HistoryStore.save"]
```

- **`CalcState`** holds `expression`, `preview`, `previewRaw`, `error`, `justEvaluated`, `degrees`. Keys are
  pure functions `CalcState -> PressResult`, so every behaviour is reproducible in a test.
- **Grammar** (lowest precedence first): `expr → term (+|- term)*`, `term → unary (×|÷|implicit)*`,
  `unary → (-|+) unary | power`, `power → postfix (^ unary)?` (right-associative, `-2^2 = -4`),
  `postfix → primary (!|%)*`, `primary → number | (expr) | constant | function`.
- **Rounding-error tracking**: every value carries a running error bound, so a sum smaller than its own
  accumulated error is treated as 0 (`0.1+0.2−0.3 = 0`) while real differences of large numbers survive.
- **Trig noise**: results below the floating-point noise of the angle in radians become 0 (`sin(180°) = 0`),
  but genuinely small results such as `sin(1E-13 rad)` are kept.

---

## 5. Build and run

### Requirements
- Android Studio (latest stable)
- JDK 17+ — the JDK bundled with Android Studio is fine
- Internet on the first sync (Gradle + library downloads)
- Android SDK Platform 36 (Android Studio offers to install it)

### Run
```bash
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```
Or in Android Studio: **File → Open** the `SmartCalc` folder, wait for Gradle sync, pick a device, **Run ▶**.
For a physical phone enable *Developer options → USB debugging*; for an emulator use *Device Manager* with any
API 23+ image.

### Tests
```bash
./gradlew test                 # Windows: gradlew.bat test
```
Or right-click `app/src/test` → **Run Tests** in Android Studio.

Current result: **39 passed, 0 skipped, 0 failed.** Coverage includes precedence, percent semantics, factorial
limits, DEG/RAD trig, inverse-trig domain errors, auto-closed brackets, scientific-notation round-trip,
precision after `=`, overflow messages, cancellation noise, and keypad rules (operator replacement, decimal
handling, backspace of whole function tokens, 200-character limit, history mode restoration, negative-operand
wrapping for `x²` / `1/x` / `x!`).

---

## 6. Customize

| What | Where |
|---|---|
| App name under the icon | `app/src/main/res/values/strings.xml` |
| Colors | `ui/Theme.kt` → `CalcColors` |
| Keys and layout | `ui/CalculatorScreen.kt` → `sciRows`, `mainRows` |
| Display font limits | `ui/CalculatorScreen.kt` → `ResultMaxFontSize`, `ResultMinFontSize`, `PreviewMaxFontSize`, `PreviewMinFontSize` |
| Number formatting | `engine/Formatter.kt` (15-digit precision, scientific-notation thresholds) |
| Expression length cap | `engine/CalculatorCore.kt` → `MAX_LENGTH` |
| History size | `CalculatorViewModel.kt` → `MAX_HISTORY` |
| Version | `app/build.gradle.kts` → `versionCode` (+1 per upload) and `versionName` |
| Package ID | Already `com.developers_stop.smartcalc`. **Cannot be changed after publishing.** |

---

## 7. Signed release for Google Play

Play requires an **Android App Bundle (.aab)** signed with an **upload key**.

### Step 1 — create an upload keystore (once)
```bash
keytool -genkey -v -keystore smartcalc-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```
Back the file up (cloud + offline). Never commit it — `.gitignore` already blocks `*.jks`, `*.keystore` and
`keystore.properties`. With **Play App Signing** Google holds the final app-signing key, so a lost upload key
can be reset through Play support; keep a backup anyway.

### Step 2A — build in Android Studio
**Build → Generate Signed App Bundle / APK → Android App Bundle**, choose the keystore and the **release**
variant. Output: `app/release/app-release.aab`.

### Step 2B — build from the command line
Create `keystore.properties` in the project root (git-ignored):
```properties
storeFile=smartcalc-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=upload
keyPassword=YOUR_KEY_PASSWORD
```
```bash
./gradlew bundleRelease        # Windows: gradlew.bat bundleRelease
# output: app/build/outputs/bundle/release/app-release.aab
```
If `keystore.properties` is absent, the release build is produced unsigned. Release builds enable R8 minifying
and resource shrinking, so the APK/AAB stays very small.

### Step 3 — test the release build
Install a release build on a real phone and check every key, history persistence, rotation and scientific mode
before uploading. R8 can surface issues a debug build never shows.

---

## 8. Publishing checklist

> Play Console rules change often. Confirm each "check" item in Play Console before submitting.

1. **Developer account** — https://play.google.com/console (one-time fee, identity verification).
2. **Privacy policy URL** — the app collects nothing, but a short public page stating that is expected by the
   forms. A GitHub Pages or Google Sites page is enough.
3. **Graphics** — icon and feature graphic are ready in `store-assets/`; add at least 2 phone screenshots
   (basic and scientific mode), plus tablet screenshots if you target tablets.
4. **Target API** — the project targets API 36; verify the level Play currently requires for new apps and
   updates: https://support.google.com/googleplay/android-developer/answer/11926878
5. **Store listing** — category *Tools*, contact email (required). Suggested copy:
   - Short description (≤80): `Fast dark calculator with scientific mode, history and live results.`
   - Full description (≤4000): reuse the feature list in section 1.
6. **App content declarations** — no ads, no login needed, no data collected or shared, complete the content
   rating questionnaire.
7. **Testing track** — newly created personal accounts have generally been required to run a closed test with
   a minimum number of testers for a minimum period before production access; organizations are usually exempt.
   Check **Testing → Closed testing** for the rule that applies to your account.
8. **Release** — create a release, accept Play App Signing, upload `app-release.aab`, add release notes, start
   the rollout.
9. **Updates** — raise `versionCode`, rebuild with the **same keystore**, upload as a new release.

---

## 9. Troubleshooting

| Problem | Fix |
|---|---|
| "SDK location not found" | Android Studio writes `local.properties` automatically; otherwise set `sdk.dir=/path/to/Android/sdk` |
| "Failed to find Platform SDK with path: platforms;android-36" | Tools → SDK Manager → SDK Platforms → install Android SDK Platform 36 |
| AGP / Gradle version warning | Update Android Studio, or run **Tools → AGP Upgrade Assistant** |
| Compose compiler / Kotlin mismatch | Keep `kotlin.android` and `kotlin.plugin.compose` versions identical in the root `build.gradle.kts` |
| A dependency cannot be resolved | Check connectivity to `google()` and `mavenCentral()`; corporate or school proxies often block them |
| `./gradlew: Permission denied` (macOS/Linux) | `chmod +x gradlew` |
| Release build is unsigned | Create `keystore.properties` (section 7) or use *Generate Signed App Bundle* |
| Upload rejected: version code already used | Increase `versionCode` |
| Upload rejected: target API too low | Raise `targetSdk` / `compileSdk` to the level Play currently requires |

---

## 10. Privacy

No internet permission, no analytics, no ads, no accounts. History lives in app-private storage
(`SharedPreferences`) and is deleted when the app is uninstalled. `allowBackup` is disabled so history is not
pulled into device backups.

---

## 11. License

You are free to use, modify and publish this project as your own app. No warranty is provided.
