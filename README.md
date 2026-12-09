# AuraJelly — Ambient 3D Bioluminescent Jellyfish for XREAL Aura

A lightweight Android XR app (`com.hyun.aurajelly`) for **XREAL Aura** optical see-through glasses that floats 1–3 photorealistic, translucent 3D bioluminescent jellyfish smoothly in a pure-black (optically transparent) Home Space panel while you work.

## Key Features
- **Photorealistic Procedural 3D Jellyfish (OpenGL ES 3.0 / GLSL ES 300 es):**
  - 3D parametric glass bell dome (`56×28`) + glowing inner mesoglea crown (`32×16`) with Fresnel rim scattering, 24 radial striations, upper-cap micro-speckle, and traveling pulsation wave.
  - 4 twisting, pleated 3D lacy oral arms (`48×9` ribbon meshes with distance-constrained spines) and 20 hair-thin sweeping marginal tentacles (`34×2`).
  - Separable half-resolution Gaussian bloom pass with premultiplied alpha output (`#000000` = 100% optically transparent on additive see-through optics).
- **3 Curated Bioluminescence Palettes:**
  - **Ice → Rose** (default): glacial ice-cyan bell → misty lavender veil → orchid-rose lacy tips
  - **Electric Cyan**: deep glacial cyan & turquoise
  - **Crystal Silver**: translucent pearl-white shimmer
- **Clean Zero-Permission UX:**
  - 1-tap **Start Floating** launches the separate-task translucent jellyfish window and auto-closes the control panel.
  - Tap the floating jellyfish window anytime (or reopen `AuraJelly`) to tweak **Palette**, **Glow Brightness**, **Count (1–3)**, **Drift Speed**, and **Size** live, then tap **Done** to hide controls while keeping the jellyfish floating.
- **Interactive Shader Reference:** [jellyfish_webgl_preview.html](docs/superpowers/specs/reference/jellyfish_webgl_preview.html) (WebGL2/GLSL 1:1 oracle).

## Build & Install

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest assembleDebug
~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **XREAL Aura Tip:** Resize the floating jellyfish Home Space window wide so the system-drawn Home Space frame sits outside your central field of view.
