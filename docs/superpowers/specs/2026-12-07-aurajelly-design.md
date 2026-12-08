# AuraJelly — Ambient Photorealistic Jellyfish Overlay for XREAL Aura

## Summary

- **Goal:** Build a lightweight Android XR app (**AuraJelly**) for XREAL Aura optical see-through glasses that floats 1–3 photorealistic, translucent bioluminescent 3D jellyfish on the top-most visual layer while the user works in other apps underneath, without blocking readability or input.
- **What changes (new repo `/Users/hyun/Downloads/AuraJelly`):**
  - `docs/superpowers/specs/reference/jellyfish_webgl_preview.html` — Approved WebGL2/GLSL 3D jellyfish prototype serving as the exact 1:1 visual, mesh, and shader oracle for the Android OpenGL ES 3.0 port.
  - `app/` — Single-module Kotlin Android app (`com.hyun.aurajelly`, `minSdk = 34`, `targetSdk = 36`, `compileSdk = 36` or `37` matching local SDK) containing:
    - Pure-Kotlin 3D simulation, spine physics, mesh builders, and palettes (`sim/`)
    - OpenGL ES 3.0 procedural 3D jellyfish renderer + 5 GLSL ES 300 es shaders + half-res separable bloom pass (`render/`)
    - Top-most click-through Foreground Overlay Service (`overlay/JellyOverlayService.kt`) with `DisplayTargetResolver` and notification Pause/Stop actions
    - Transparent separate-window Home Space Panel fallback (`ui/PanelModeActivity.kt`) sharing the exact same renderer and mutually exclusive runtime state
    - Minimal Jetpack Compose Control UI (`ui/MainActivity.kt`) + persisted settings (`data/JellyConfigRepository.kt`)
  - `app/src/test/` — JUnit 4 unit tests for simulation physics, spine constraints, drift bounds, ribbon/bell mesh math, palettes, and config serialization.
- **Decisions:**
  - **D1 — Top-most Click-Through Overlay + Panel Fallback (Chosen: Overlay Service + Panel Mode fallback):** Use a Foreground Service attaching a full-screen translucent `TextureView` via `WindowManager` (`TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_TOUCHABLE`, `FLAG_NOT_FOCUSABLE`, `LayoutParams.alpha <= 0.75f` clamped below `InputManager.maximumObscuringOpacityForTouch` to satisfy Android 12+ untrusted-touch pass-through rules). *Reason:* Only mechanism that renders on the layer closest to the user's eyes while other Android XR Home Space apps remain active underneath. *Alternatives rejected:* Home Space panel only (blocks pointers when placed directly over work windows and doesn't follow eye viewport); Full Space XR app (hides all other workspace apps).
  - **D2 — Rendering Engine (Chosen: OpenGL ES 3.0 GLSL on translucent `TextureView`):** Port `docs/superpowers/specs/reference/jellyfish_webgl_preview.html` 1:1 to GLSL ES 300 es (Fresnel glass bell + glowing inner mesoglea core + 4 twisting lacy ruffled oral arms + 20 sweeping silk tentacles + separable half-res bloom). *Reason:* 2D Canvas/AGSL looked flat in prototyping; real 3D normals, Fresnel rim glow, twisting pleated lace ribbons, and soft bloom match the user's 4 photographic references at ~8.7k triangles/jellyfish (60fps-capable on XR hardware). *Alternatives rejected:* Compose Canvas / AGSL (flat vector look); Unity/Filament `.glb` asset (heavy binary/engine overhead for a tiny background overlay service).
  - **D3 — Visual Direction & Default Palette (Chosen: Photo 4 `Ice → Rose` gradient + 2 curated presets):** Default palette transitions smoothly from pale ice-cyan bell → misty lavender upper veil → luminous orchid-rose lacy tail tips, with `Electric Cyan` and `Crystal Silver` presets. Default glow kept gentle (`45%`) so text underneath remains crisp on optical see-through optics.
  - **D4 — Simulation Behavior (Chosen: 1 calm jellyfish by default, configurable 1–3):** Slow asymmetric pulse (~5s period), water-drag glide, gentle 3D wandering drift across the viewport corridor without sudden jumps; staggered depth tiers for 2–3 companions.
  - **D5 — Delivery Strategy (Builder/Assistant Call — Chosen: Full MVP built end-to-end in one pass before first device test):** Because all 5 GLSL shaders and mesh equations are already proven in the reference prototype and `PanelModeActivity` shares the same renderer, build the complete working AuraJelly MVP (Overlay Mode + Panel Fallback + full OpenGL ES 3.0 jellyfish + Compose controls) in one pass so the user's first XREAL Aura sideload tests click-through overlay, visual translucency, and fallback mode together. *Alternative:* Build a barebones blank-box overlay spike APK first, wait for device feedback, then build the renderer.
  - **D6 — Standard Android SDK First, No Jetpack XR Lock-in in v1 (Builder/Assistant Call):** Keep v1 strictly on standard Android SDK + Jetpack Compose + OpenGL ES 3.0 (no alpha/preview `androidx.xr.*` dependencies). If XREAL Aura testing reveals that `TYPE_APPLICATION_OVERLAY` is blocked *and* a plain translucent `PanelModeActivity` gets opaque system backing, add Jetpack XR spatial panel APIs in a targeted follow-up.
  - **D7 — Display Topology & Mutual Exclusion (Builder/Assistant Call):** Resolve the target display via `DisplayManager` (`DisplayTargetResolver`: picks an external/XR display when present, otherwise default display, using `createDisplayContext(display).createWindowContext(TYPE_APPLICATION_OVERLAY, null)` on API 30+, with hot-plug listener). Run `PanelModeActivity` in a separate Home Space task (`taskAffinity` + `FLAG_ACTIVITY_NEW_TASK`) so live sliders in `MainActivity` stay usable alongside it, coordinated by a shared `JellyRuntimeController` so Overlay and Panel modes hot-swap cleanly and never run two GL loops simultaneously.
- **Tests & Verification:**
  - Off-device: `./gradlew testDebugUnitTest assembleDebug` covering pure-Kotlin simulation determinism, finite coordinates (no NaN/Inf), spine segment-length invariants, bell/ribbon mesh generation counts & normals, palette interpolation, and config persistence logic.
  - On-device (XREAL Aura): Verify click-through overlay (`TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` + `alpha <= 0.75f`) while interacting with another Home Space app underneath; verify zero dark rectangular scrim over text; verify 60fps smoothness, live palette/glow/count/speed/size tuning, notification Pause/Stop, and Panel Mode fallback.
- **Risks:**
  - **R1 (Highest): Android XR overlay policy on XREAL Aura.** Android XR may clip `TYPE_APPLICATION_OVERLAY` to a panel, restrict pass-through gaze/hand pointer events, or limit overlay placement in Home Space. *Mitigation:* Clamp `LayoutParams.alpha` below `InputManager.maximumObscuringOpacityForTouch`, handle multi-display resolution via `DisplayTargetResolver`, and ship `PanelModeActivity` using the exact same `JellyGlRenderer` in the same APK.
  - **R2: OpenGL ES `TextureView` alpha compositing on additive OST optics.** Premultiplied alpha mismatches can cause a faint dark rectangle over underlying windows. *Mitigation:* Configure `EGL_ALPHA_SIZE = 8`, `TextureView.isOpaque = false`, clear to `(0, 0, 0, 0)`, and enforce premultiplied alpha (`rgb <= a`) in `composite.frag`.
  - **R3: Battery / thermal draw in continuous background use.** *Mitigation:* Keep mesh lean (~8.7k tris/jellyfish), cap count at 3, pause GL render loop automatically on `ACTION_SCREEN_OFF` or Pause notification action.

---

## 1. Intent & Why

The user wants a calm, non-distracting ambient pet jellyfish that drifts slowly across the top-most visual layer of XREAL Aura glasses while working in other apps (code editors, notes, browsers). On optical see-through (OST) displays, pure black is optically transparent; translucent bioluminescent light floats naturally in front of the user's eyes like a quiet deep-sea aquarium companion without interrupting focus or hiding workspace text.

## 2. Goals, Non-Goals, and Anti-Goals

### Goals
- Float 1–3 photorealistic, translucent, bioluminescent 3D jellyfish smoothly on the layer closest to the user's eyes while other apps remain usable underneath.
- Preserve full pointer/gaze/hand/touch interaction with underlying work apps in Overlay Mode.
- Match the approved 3D WebGL2/GLSL oracle (`docs/superpowers/specs/reference/jellyfish_webgl_preview.html`) 1:1:
  - Crystalline 3D glass bell with Fresnel rim glow, 24 radial striations, micro-speckle, specular glint, and cloudy glowing inner mesoglea crown.
  - 4 long twisting 3D ruffled-lace oral arms with glowing pleated edges and smooth head-to-tail color gradient (`Ice → Rose` default, plus `Electric Cyan` and `Crystal Silver`).
  - 20 ultra-fine sweeping 3D marginal tentacles.
  - Soft photographic bloom pass with pure transparent background (`#000000` / `alpha = 0`).
- Provide a minimal Control UI to grant overlay permission, start/stop floating, switch palettes, adjust Glow/Opacity, Count (1–3), Speed, Size, and hot-swap Overlay vs. Panel fallback mode.
- Provide instant Pause / Resume / Stop actions from the Foreground Service notification so the user never has to hunt for the app window to dismiss the jellyfish.

### Non-Goals (v1)
- No hand-poke / gaze interaction with the jellyfish (must stay strictly pass-through and non-distracting).
- No spatial world anchoring / ARCore room mapping (eye-level / display-space ambient layer is intended).
- No audio / music playback.
- No 3D `.glb` asset importer or user-uploaded custom models.
- No Full Space immersive aquarium mode (would hide the user's work apps).

### Anti-Goals (Failure even if it technically compiles)
- **Blocking input:** Any tap, pinch, or cursor click intended for a work window underneath being swallowed by the jellyfish layer.
- **Dark tinted box / muddy rectangle:** Visible rectangular background scrim dimming the workspace behind the jellyfish.
- **Unreadable text:** Default glow so bright or opaque that text in underlying work apps becomes hard to read.
- **Flat/cartoony look:** Reverting to blunt 2D vector lines or losing the lacy silk folds and head-to-tail color gradient.

## 3. Platform & Environment Constraints

- **Target Device:** XREAL Aura running Android XR (optical see-through display + portable compute puck).
- **Local Dev Machine (macOS Apple Silicon):**
  - Android Studio at `/Applications/Android Studio.app`, bundled JDK at `/Applications/Android Studio.app/Contents/jbr/Contents/Home`.
  - Android SDK at `/Users/hyun/Library/Android/sdk` (`build-tools/36.0.0`, `platforms/android-37.0`, `platform-tools/adb`).
  - No standalone `java` on PATH; Gradle runs with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
- **Android XR Multitasking Constraint:**
  - Android XR runs multiple apps concurrently only in **Home Space** (entering Full Space hides other apps). `MainActivity` and `PanelModeActivity` must remain standard Home Space activities (never request `XR_ACTIVITY_START_MODE_FULL_SPACE_MANAGED`).
- **Android 12+ Untrusted Touch Pass-Through Constraint:**
  - On API 31+, touches passing through a `TYPE_APPLICATION_OVERLAY` window with `FLAG_NOT_TOUCHABLE` are dropped by Android's InputDispatcher if the window's `LayoutParams.alpha` exceeds `InputManager.getMaximumObscuringOpacityForTouch()` (typically `0.8f`).
  - Therefore, `WindowManager.LayoutParams.alpha` MUST be clamped to `min(0.75f, maxObscuringOpacity - 0.02f)` (with shader-level `uAlpha` handling fine user Glow control from `15%–100%` of that budget).
- **Permissions:**
  - `android.permission.SYSTEM_ALERT_WINDOW` (granted via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`).
  - `android.permission.FOREGROUND_SERVICE` and `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` (with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" .../>` required on Android 14+).
  - `android.permission.POST_NOTIFICATIONS` (runtime permission on Android 13+ so Pause/Stop notification is visible).

## 4. Approaches Considered

### Approach A + GLSL Renderer (Chosen)
- **How it works:** Foreground Service attaches a full-screen translucent `TextureView` via `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE`, rendered by a dedicated OpenGL ES 3.0 (GLSL ES 300 es) engine ported directly from `docs/superpowers/specs/reference/jellyfish_webgl_preview.html`. The renderer and simulation are decoupled from `WindowManager`, so `PanelModeActivity` can host the exact same `JellyTextureView` inside a separate transparent Home Space window as an immediate fallback.
- **Tradeoffs:** Matches "closest layer to the eyes while working in other apps" and preserves photorealistic 3D Fresnel glass + ruffled lace ribbons + soft bloom in a tiny APK with zero game-engine bloat. Requires one-time overlay permission and on-device verification on XREAL Aura for click-through behavior.

### Approach B: Home Space Transparent Panel Only (Jetpack XR)
- **How it works:** Standard transparent Home Space activity window placed near work windows without `SYSTEM_ALERT_WINDOW`.
- **Why not primary:** In Home Space, placing a panel directly *over* another work window intercepts raycast/pointer input, and the panel is world-locked rather than staying gently across the user's eye viewport. Kept as the built-in `PanelModeActivity` fallback inside Approach A.

### Approach C: Compose Canvas + AGSL `RuntimeShader` (2D/2.5D)
- **How it works:** Draw bell and tentacles via Android 2D Canvas paths and radial gradients.
- **Why rejected:** Prototyped first and evaluated with the user; 2D strokes lacked genuine 3D dome curvature, Fresnel rim glassiness, twisting pleated lace folds, and photographic bloom compared to the user's 4 reference images.

## 5. Visual & Shader Oracle (`jellyfish_webgl_preview.html`)

All shader formulas, dome profile curves, ribbon ruffle equations, and bloom weights MUST match `docs/superpowers/specs/reference/jellyfish_webgl_preview.html` 1:1.

### 5.1 Color Palettes (Linear/Normalized RGB `[0..1]`)

| Palette | `head` (Bell Crown) | `mid` (Upper Veil) | `tail` (Lower Veil & Tips) | `core` (Inner Crown Glow) |
|---|---|---|---|---|
| **Ice → Rose** (Default, Photo 4) | `(0.80, 0.96, 1.00)` | `(0.68, 0.64, 0.98)` | `(0.92, 0.36, 0.74)` | `(0.76, 0.92, 1.00)` |
| **Electric Cyan** (Photo 2) | `(0.58, 0.96, 1.00)` | `(0.14, 0.80, 0.98)` | `(0.06, 0.48, 0.92)` | `(0.78, 0.98, 1.00)` |
| **Crystal Silver** (Photos 1 & 3) | `(0.95, 0.97, 1.00)` | `(0.80, 0.86, 0.98)` | `(0.62, 0.70, 0.92)` | `(0.98, 0.99, 1.00)` |

### 5.2 Geometry & Render Passes
- **Static 3D Bell Meshes:**
  - `OuterBell`: `56` radial segments × `28` meridian rings (`radiusScale = 1.05`, `heightScale = 0.88`, `tuckIn = 0.16`).
  - `InnerCore`: `32` radial segments × `16` meridian rings (`radiusScale = 0.68`, `heightScale = 0.60`, `tuckIn = 0.22`).
- **Dynamic 3D Meshes (updated per frame in `sim/`, uploaded via `glBufferSubData`):**
  - `4` Oral Arms: `48` spine segments × `9` width columns (`3,288` tris/jellyfish), Frenet frame twisting along length (`twist = t * 5.2 + phase + 0.65 * sin(time * 0.35 + phase)`) with dual-frequency 3D pleated edge ruffles and perturbed surface normals.
  - `20` Marginal Tentacles (`14` for secondary/tertiary jellies): `34` spine segments × `2` ribbon vertices camera-facing quad strips (`~1.3k` tris/hero jelly).
- **Render Pipeline (4 passes per frame):**
  1. **Scene Pass (`sceneFbo`, full-res `RGBA8`):** Clear `(0,0,0,0)`, depth test OFF, cull face OFF, additive blending (`GL_ONE, GL_ONE`). Draw back-to-front: Tentacles → Oral Arms → Inner Core → Outer Bell.
  2. **Horizontal Blur (`blurFboA`, half-res `RGBA8`):** 9-tap separable Gaussian (`W = [0.227027, 0.1945946, 0.1216216, 0.054054, 0.016216]`, step `2.2` texels).
  3. **Vertical Blur (`blurFboB`, half-res `RGBA8`):** Same 9-tap Gaussian vertically.
  4. **Composite Pass (default `TextureView` surface):** `rgb = (s.rgb + b.rgb * 0.72) / (1.0 + (s.rgb + b.rgb * 0.72) * 0.32)`, `a = clamp(max(max(rgb.r, max(rgb.g, rgb.b)), max(s.a, b.a * 0.65)), 0.0, 1.0)`. Outputs valid premultiplied alpha so `#000000` is 100% transparent over workspace windows.

## 6. Architecture & Component Design

```
┌────────────────────────────────────────────────────────────────────┐
│  Control UI (MainActivity — Jetpack Compose, Home Space panel)     │
│  • Overlay / Notification permission status & 1-tap grant          │
│  • Start / Stop toggle & Mode switch (Overlay vs. Panel Fallback)  │
│  • Palette (Ice→Rose, Electric Cyan, Crystal Silver)               │
│  • Sliders: Glow (15–100%), Count (1–3), Speed, Size               │
└───────────────┬────────────────────────────────┬───────────────────┘
                │ SharedPreferences / StateFlow  │ JellyRuntimeController
                ▼                                ▼
┌──────────────────────────────┐   ┌─────────────────────────────────┐
│ JellyConfigRepository (data) │◄──┤ JellyOverlayService (overlay)   │
│ • Persisted JellyConfig      │   │ • DisplayTargetResolver         │
│ • Live StateFlow updates     │   │ • Foreground notification w/    │
└──────────────┬───────────────┘   │   Pause / Resume / Stop actions │
               │                   │ • WindowManager translucent     │
               │                   │   TextureView (NOT_TOUCHABLE,   │
               │                   │   alpha <= maxObscuringOpacity) │
               │                   │ • Screen-off broadcast receiver │
               │                   └────────────────┬────────────────┘
               │                                    │
               │   ┌────────────────────────────────┴────────────────┐
               │   │ PanelModeActivity (ui — Fallback transparent    │
               │   │ separate-task Home Space window, mutually       │
               │   │ exclusive with JellyOverlayService)             │
               │   └────────────────────────┬────────────────────────┘
               │                            │
               ▼                            ▼
┌────────────────────────────────────────────────────────────────────┐
│  JellyTextureView + EglRenderLoop (render)                         │
│  • TextureView (isOpaque = false) + EGL14 (GLES3, RGBA8888)        │
│  • Choreographer-driven 60fps render thread (pauses cleanly)       │
├────────────────────────────────────────────────────────────────────┤
│  JellyGlRenderer (render — OpenGL ES 3.0 / GLSL ES 300 es)         │
│  • 1:1 port of jellyfish_webgl_preview.html shaders & bloom        │
├────────────────────────────────────────────────────────────────────┤
│  JellySimulation (sim — Pure Kotlin, Android-free, JUnit 4 tested) │
│  • JellyfishEntity: pulse cycle, thrust + water drag, 3D drift     │
│  • OralArmChain & TentacleChain: 3D distance-constrained spines    │
│  • BellMeshGenerator & RibbonMeshBuilder: geometry & normals       │
│  • JellyPalette: 3-stop head/mid/tail RGB + core glow definitions  │
└────────────────────────────────────────────────────────────────────┘
```

### 6.1 Pure-Kotlin Simulation (`com.hyun.aurajelly.sim`)
- Zero Android/GL imports so all physics, geometry generation, and math run in fast JVM unit tests (`./gradlew testDebugUnitTest`).
- **Camera & Framing:** World-space perspective camera at `(0, 0, 12.2)`, `fovY = 36°`, aspect derived from viewport dimensions.
- **Motion & Depth Tiers:**
  - `dt` clamped to `<= 0.04f` for unconditional stability.
  - Depth tiers for Count `1..3`: hero (`scale = 1.05 * userSize`, `z = 0.0`, `depthFade = 1.0`), companion 2 (`scale = 0.68 * userSize`, `z = -2.2`, `depthFade = 0.72`), companion 3 (`scale = 0.52 * userSize`, `z = -3.6`, `depthFade = 0.52`).
  - Speed multiplier (`0.5×–1.6×`, default `1.0×`) scales pulse cadence and drift rate smoothly without distorting segment lengths.

### 6.2 Runtime Coordination, Display Resolution & Lifecycle
- **`JellyRuntimeController` (process-wide singleton):** Tracks `activeMode` (`NONE`, `OVERLAY`, `PANEL`) and `isPaused` as `StateFlow`. Starting `OVERLAY` automatically broadcasts finish to `PanelModeActivity` if open; starting `PANEL` automatically stops `JellyOverlayService` if running. Switching Overlay ↔ Panel while active hot-swaps immediately so two GL render loops never compete.
- **`DisplayTargetResolver` (`overlay/`):** Queries `DisplayManager.getDisplays()`. Prefers an active non-default external/XR presentation display if one is connected; otherwise falls back to `Display.DEFAULT_DISPLAY`. Creates the overlay `WindowManager` via `createDisplayContext(targetDisplay).createWindowContext(TYPE_APPLICATION_OVERLAY, null)` (API 30+) and registers a `DisplayManager.DisplayListener` to re-attach cleanly on hot-plug/disconnect.
- **`JellyOverlayService`:**
  - `ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE`, notification actions: **Pause / Resume** and **Stop**.
  - `LayoutParams`: `TYPE_APPLICATION_OVERLAY`, `PixelFormat.TRANSLUCENT`, `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS`, `MATCH_PARENT × MATCH_PARENT`, `alpha = min(0.75f, maxObscuringOpacity - 0.02f)`.
  - Listens for `Intent.ACTION_SCREEN_OFF` / `ACTION_SCREEN_ON` to pause/resume the GL render thread automatically.
- **`PanelModeActivity` (Fallback):**
  - Separate Home Space task (`android:taskAffinity="com.hyun.aurajelly.panel"`, launched with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_MULTIPLE_TASK`) so the user can place the jellyfish window beside/near work windows while keeping `MainActivity` open for live tuning.
  - Translucent theme (`android:windowIsTranslucent = true`, `@android:color/transparent`), full-bleed `JellyTextureView`, subtle corner close button that appears briefly on tap.
- **`MainActivity` (Compose Control Panel):**
  - Compact dark UI (`~420dp × 620dp` natural layout, scrollable on smaller bounds).
  - Permission card for `SYSTEM_ALERT_WINDOW` (auto-refreshes in `onResume`) + `POST_NOTIFICATIONS` request when starting Overlay Mode.
  - Primary toggle (**Start Floating** / **Stop Floating**), Mode toggle (**Overlay** / **Panel**), Palette chips (**Ice → Rose**, **Electric Cyan**, **Crystal Silver**), Sliders (**Glow** default `45%`, **Count** default `1`, **Speed** default `1.0×`, **Size** default `1.0×`).

## 7. Verification Strategy

1. **Off-Device Automated Verification:**
   - `./gradlew testDebugUnitTest` — JUnit 4 tests for `JellySimulation`, `BellMeshGenerator`, `RibbonMeshBuilder`, `JellyPalette`, `JellyConfigRepository`, and `JellyRuntimeController` state transitions (all deterministic, zero Android/GL dependencies).
   - `./gradlew assembleDebug` — Clean APK build verified using Android Studio's bundled JBR.
2. **On-Device Verification (XREAL Aura):**
   - Sideload debug APK via `adb install -r`.
   - Grant overlay permission from `MainActivity` and tap **Start Floating (Overlay Mode)**.
   - Open another Home Space app (browser / notes) and verify:
     1. Jellyfish renders on the top-most eye layer with zero dark rectangular box over the workspace.
     2. Pointer/gaze/hand clicks pass cleanly through the jellyfish onto the work app underneath.
     3. Text remains comfortable to read at default `45%` Glow; all 3 palettes (especially `Ice → Rose` gradient), Count 1–3, Speed, and Size update live.
     4. Notification **Pause / Resume** and **Stop** work cleanly.
     5. Switching to **Panel Mode** hot-swaps cleanly without duplicate jellyfish or crashes.

## 8. Left to the Builder

- Exact Gradle wrapper, AGP, Kotlin, and Compose BOM versions compatible with local Android Studio JBR 21 and Android SDK `36`/`37`.
- Notification vector icon asset and Android resource naming.
- Internal helper structuring inside `render/` (e.g., `GlProgram`, `BloomFramebuffer`, `EglSurfaceHelper`) and GL uniform location caching.
- Exact `SharedPreferences` keys inside `JellyConfigRepository`.
