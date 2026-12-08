# AuraJelly MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

## Summary

- **Goal:** Build and verify the complete **AuraJelly** Android XR MVP (`com.hyun.aurajelly`): pure-Kotlin 3D jellyfish simulation & procedural mesh builders, OpenGL ES 3.0 GLSL ES 300 es renderer + half-res bloom ported 1:1 from `jellyfish_webgl_preview.html`, top-most click-through `JellyOverlayService` with multi-display resolution and notification controls, mutually exclusive `PanelModeActivity` fallback, and Jetpack Compose `MainActivity` control panel.
- **What changes:** New Gradle Android app under `app/` (`sim/`, `data/`, `render/`, `overlay/`, `ui/`), JUnit 4 unit tests under `app/src/test/`, Gradle wrapper (`gradlew`), and `.gitignore`.
- **Decisions:** Follows all approved spec decisions D1–D7 (no open decisions). Uses locally cached Gradle `9.5.0`, AGP `9.1.1` (built-in Kotlin), Kotlin Compose plugin `2.2.21`, Compose BOM `2026.05.01`, JUnit `4.13.2`, Android SDK `compileSdk = 37` (`platforms/android-37.0`), `minSdk = 34`, `targetSdk = 36`.
- **Tests & verification:** Pure-Kotlin logic (`sim/`, `data/`, `JellyRuntimeController`) follows TDD with JUnit 4 (`./gradlew testDebugUnitTest`). Android/GL/Compose/Service wiring is verified via `./gradlew assembleDebug` + XREAL Aura device test checklist.
- **Risks:** Android XR `TYPE_APPLICATION_OVERLAY` policy (mitigated by clamping `LayoutParams.alpha <= 0.75f` below `InputManager.maximumObscuringOpacityForTouch`, `DisplayTargetResolver`, and `PanelModeActivity` fallback).

**Goal:** Deliver a verified, unit-tested debug APK of AuraJelly for XREAL Aura that floats 1–3 photorealistic 3D translucent jellyfish on the top-most click-through layer over other Home Space apps.

**Architecture:** Pure-Kotlin 3D simulation (`sim/`) feeds dynamic vertex buffers into an OpenGL ES 3.0 renderer (`render/`) running on a translucent `TextureView` (`isOpaque = false`, `EGL_ALPHA_SIZE = 8`) hosted either by `JellyOverlayService` (`TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_TOUCHABLE`) or by `PanelModeActivity` (separate-task translucent fallback), coordinated by `JellyRuntimeController` and configured live via `JellyConfigRepository` and Jetpack Compose `MainActivity`.

**Tech Stack:** Kotlin (AGP 9.1.1 built-in), Jetpack Compose (BOM 2026.05.01), OpenGL ES 3.0 / GLSL ES 300 es, EGL14, Android WindowManager / DisplayManager, JUnit 4.13.2.

**Spec:** `docs/superpowers/specs/2026-12-07-aurajelly-design.md` (Visual/shader oracle: `docs/superpowers/specs/reference/jellyfish_webgl_preview.html`).

## Global Constraints

- Package name: `com.hyun.aurajelly`; `minSdk = 34`, `targetSdk = 36`, `compileSdk = 37`.
- Standard Android SDK + Compose + OpenGL ES 3.0 only (no `androidx.xr.*` dependencies in v1).
- Never request Full Space (`XR_ACTIVITY_START_MODE_FULL_SPACE_MANAGED`) in manifest.
- `WindowManager.LayoutParams.alpha` clamped to `min(0.75f, maxObscuringOpacity - 0.02f)`.
- Pure black (`#000000`) renders with `alpha = 0` (premultiplied alpha `rgb <= a` in composite pass).
- All GLSL shaders, palette RGB stops, mesh dimensions, and bloom weights match `jellyfish_webgl_preview.html` 1:1.
- Gradle commands run with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.

## Review Focus

- `dt` spike or zero (`dt = 0f`, `dt = 5.0f`, negative `dt`): simulation must clamp `dt` to `[0f, 0.04f]` and never produce `NaN`/`Infinity` in positions or normals.
- Out-of-range persisted config values (corrupt `SharedPreferences`, `count = 0` or `99`, `glow = -1f` or `5f`): `JellyConfig.sanitized()` must clamp cleanly to spec ranges (`glow 0.15..1.0`, `count 1..3`, `speed 0.5..1.6`, `size 0.6..1.4`).
- Rapid Overlay ↔ Panel mode switching: `JellyRuntimeController` must enforce mutual exclusion and never allow both modes active simultaneously.
- Extreme viewport aspect ratios (`width = 0` or `height = 0`, ultra-wide XR viewport): projection matrix & FBO resize must guard against division by zero.
- Screen-off / surface-destroyed mid-frame: `EglRenderLoop` must stop cleanly without leaking EGL contexts or crashing on detached surfaces.

---

### Task 1: Android Gradle Project Scaffold & Wrapper

**Files:**
- Create: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties` (gitignored), `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/ic_jelly_notif.xml`
- Generate: `gradlew`, `gradlew.bat`, `gradle/wrapper/*`

**Interfaces:**
- Produces: Buildable Android application module `com.hyun.aurajelly` with Compose, JUnit 4, and required overlay/FGS manifest declarations (`SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`).

- [ ] **Step 1:** Create root Gradle files, `.gitignore`, `local.properties`, and generate wrapper via cached Gradle 9.5.0.
- [ ] **Step 2:** Create `app/build.gradle.kts`, `AndroidManifest.xml`, minimal placeholder resources/themes (dark theme + translucent panel theme).
- [ ] **Step 3:** Run `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew tasks` and verify exit 0.
- [ ] **Step 4:** Commit scaffold (`Build: scaffold AuraJelly Android Gradle project`).

---

### Task 2: Pure-Kotlin Simulation, Mesh Generators & Palettes (TDD)

**Files:**
- Create: `app/src/main/java/com/hyun/aurajelly/sim/JellyPalette.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/sim/Math3D.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/sim/BellMeshGenerator.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/sim/JellySimulation.kt`
- Test: `app/src/test/java/com/hyun/aurajelly/sim/JellySimulationTest.kt`
- Test: `app/src/test/java/com/hyun/aurajelly/sim/BellMeshGeneratorTest.kt`

**Interfaces:**
- Produces:
  - `enum class JellyPaletteId { ORCHID, CYAN, CRYSTAL }` + `data class JellyPalette(val head: FloatArray, val mid: FloatArray, val tail: FloatArray, val core: FloatArray)` matching exact spec RGB values.
  - `object Math3D` (`perspective`, `translate`, `multiply`, `fromPosRotScale`, `transformPoint`).
  - `data class StaticMeshData(val positions: FloatArray, val normals: FloatArray, val uvs: FloatArray, val indices: ShortArray)` + `BellMeshGenerator.generate(uSegs, vSegs, radiusScale, heightScale, tuckIn)`.
  - `class JellySimulation` (`rebuild(count: Int, sizeScale: Float)`, `step(dt: Float, time: Float, speedScale: Float)`, `fillOralArmMesh(...)`, `fillTentacleMesh(...)`, `jellies: List<JellyEntity>`).

- [ ] **Step 1:** Write failing JUnit 4 tests in `BellMeshGeneratorTest.kt` and `JellySimulationTest.kt` covering vertex/index counts, unit-length normals, exact palette RGB values, `dt` spike clamping (`dt = 0f`, `dt = 5f`, `dt = -1f`), spine segment length invariants, and finite coordinates across 600 frames.
- [ ] **Step 2:** Run `./gradlew testDebugUnitTest` and verify compilation/test failure.
- [ ] **Step 3:** Implement `JellyPalette.kt`, `Math3D.kt`, `BellMeshGenerator.kt`, and `JellySimulation.kt` (matching `jellyfish_webgl_preview.html` 1:1).
- [ ] **Step 4:** Run `./gradlew testDebugUnitTest` and verify all tests PASS.
- [ ] **Step 5:** Commit (`Sim: add 3D jellyfish physics, mesh builders, and palettes`).

---

### Task 3: Config Repository & Runtime Mode Controller (TDD)

**Files:**
- Create: `app/src/main/java/com/hyun/aurajelly/data/JellyConfig.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/data/JellyConfigRepository.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/data/JellyRuntimeController.kt`
- Test: `app/src/test/java/com/hyun/aurajelly/data/JellyConfigAndRuntimeTest.kt`

**Interfaces:**
- Consumes: `JellyPaletteId` from Task 2.
- Produces:
  - `enum class DisplayMode { OVERLAY, PANEL }`
  - `enum class ActiveMode { NONE, OVERLAY, PANEL }`
  - `data class JellyConfig(val palette: JellyPaletteId = ORCHID, val glow: Float = 0.45f, val count: Int = 1, val speed: Float = 1.0f, val size: Float = 1.0f, val preferredMode: DisplayMode = OVERLAY)` with `sanitized()`.
  - `class JellyConfigRepository(prefs: SharedPreferences)` exposing `config: StateFlow<JellyConfig>` and `update(transform)`.
  - `object JellyRuntimeController` exposing `activeMode: StateFlow<ActiveMode>`, `isPaused: StateFlow<Boolean>`, `stopPanelSignal: SharedFlow<Unit>`, and pure state-transition helper `RuntimeStateMachine` (unit-tested for mutual exclusion).

- [ ] **Step 1:** Write failing JUnit 4 tests in `JellyConfigAndRuntimeTest.kt` covering default values, `sanitized()` clamping for out-of-range inputs, and `RuntimeStateMachine` mutual exclusion on Overlay ↔ Panel hot-swaps and Pause/Resume/Stop.
- [ ] **Step 2:** Run `./gradlew testDebugUnitTest` and verify failure.
- [ ] **Step 3:** Implement `JellyConfig.kt`, `JellyConfigRepository.kt`, and `JellyRuntimeController.kt`.
- [ ] **Step 4:** Run `./gradlew testDebugUnitTest` and verify all tests PASS.
- [ ] **Step 5:** Commit (`Data: add persisted JellyConfig and mutually exclusive runtime controller`).

---

### Task 4: OpenGL ES 3.0 Renderer, GLSL Shaders & Translucent `JellyTextureView`

**Files:**
- Create: `app/src/main/java/com/hyun/aurajelly/render/JellyShaders.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/render/GlHelpers.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/render/JellyGlRenderer.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/render/JellyTextureView.kt`

**Interfaces:**
- Consumes: `JellySimulation`, `BellMeshGenerator`, `Math3D`, `JellyPalette`, `JellyConfig`.
- Produces:
  - `JellyTextureView(context)`: translucent `TextureView` (`isOpaque = false`) with dedicated EGL14 GLES3 `HandlerThread` render loop, `setConfig(JellyConfig)`, `setPaused(Boolean)`, `release()`.

- [ ] **Step 1:** Implement `JellyShaders.kt` (all 5 GLSL ES 300 es shader pairs ported verbatim from `jellyfish_webgl_preview.html`: bell, oral arm, tentacle, separable blur, filmic premultiplied composite).
- [ ] **Step 2:** Implement `GlHelpers.kt` (program compile/link with error logging, RGBA8 FBO creation/resize with safe zero-dimension guards, static VAO/VBO upload).
- [ ] **Step 3:** Implement `JellyGlRenderer.kt` (4-pass pipeline: additive scene FBO → half-res H blur → half-res V blur → premultiplied transparent composite) and `JellyTextureView.kt` (EGL14 RGBA8888 context + frame loop + clean pause/teardown).
- [ ] **Step 4:** Verify compilation with `./gradlew compileDebugKotlin`.
- [ ] **Step 5:** Commit (`Render: port OpenGL ES 3.0 3D jellyfish shaders, bloom, and TextureView`).

---

### Task 5: Top-Most Click-Through Overlay Service & Panel Mode Fallback

**Files:**
- Create: `app/src/main/java/com/hyun/aurajelly/overlay/DisplayTargetResolver.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/overlay/JellyOverlayService.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/ui/PanelModeActivity.kt`

**Interfaces:**
- Consumes: `JellyTextureView`, `JellyConfigRepository`, `JellyRuntimeController`.
- Produces:
  - `DisplayTargetResolver`: resolves external/XR display vs default display and creates overlay `WindowContext` + hot-plug listener.
  - `JellyOverlayService`: Foreground Service (`FOREGROUND_SERVICE_TYPE_SPECIAL_USE`), notification with Pause/Resume & Stop intents, `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE` + clamped `alpha <= 0.75f`, screen-off receiver.
  - `PanelModeActivity`: separate-task translucent Home Space fallback hosting `JellyTextureView` with tap-to-show subtle Close button and mutual-exclusion stop listener.

- [ ] **Step 1:** Implement `DisplayTargetResolver.kt`, `JellyOverlayService.kt`, and `PanelModeActivity.kt`.
- [ ] **Step 2:** Wire service & activity declarations in `AndroidManifest.xml` (including `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` and `PanelModeActivity` separate `taskAffinity`).
- [ ] **Step 3:** Verify compilation with `./gradlew compileDebugKotlin`.
- [ ] **Step 4:** Commit (`Overlay: add click-through overlay service, display resolver, and panel fallback`).

---

### Task 6: Jetpack Compose Control UI & Full Verification

**Files:**
- Create: `app/src/main/java/com/hyun/aurajelly/ui/MainActivity.kt`
- Create: `app/src/main/java/com/hyun/aurajelly/AuraJellyApp.kt`

**Interfaces:**
- Consumes: `JellyConfigRepository`, `JellyRuntimeController`, `JellyOverlayService`, `PanelModeActivity`.
- Produces: Complete user-facing dark Compose Control Panel with overlay/notification permission flow, Start/Stop & Overlay/Panel mode controls, palette chips (`Ice → Rose`, `Electric Cyan`, `Crystal Silver`), live sliders (Glow, Count, Speed, Size), and clean debug APK.

- [ ] **Step 1:** Implement `AuraJellyApp.kt` (register in `AndroidManifest.xml`) and `MainActivity.kt` (Compose UI with permission card, live state, Start/Stop, Mode toggle, Palette chips, 4 sliders, and "close window to keep floating" hint).
- [ ] **Step 2:** Run full verification: `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew testDebugUnitTest assembleDebug` — confirm 0 test failures and valid APK at `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] **Step 3:** Commit (`UI: add Compose control panel and wire AuraJelly MVP`).
- [ ] **Step 4:** Present verification evidence, APK path, `adb install` command, and XREAL Aura device test checklist.
