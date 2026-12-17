# Armature Overlay Camera

An Android camera application built with **Jetpack Compose** and **CameraX 1.7** that overlays the **Armature of the Rectangle** on the live camera viewfinder and saves **two copies** of every captured photo:

1. `IMG_<timestamp>_clean.jpg` — High-resolution photo with your active framing, tonal adjustments, and f-stop depth-of-field, **without** the armature grid.
2. `IMG_<timestamp>_armature.jpg` — Identical high-resolution photo **with** the crisp **Armature of the Rectangle** rendered on top.

Both photos are saved to `Pictures/ArmatureOverlay` in `MediaStore` with preserved EXIF camera metadata.

---

## Why Use Geometric Armatures?

Most cameras only offer a generic 3×3 Rule-of-Thirds grid, which ignores angles and treats every aspect ratio identically. For centuries, painters, draftspeople, and photographers—studied in classics like Charles Bouleau's *The Painter's Secret Geometry* and Jay Hambidge's *Dynamic Symmetry*—have used the **internal geometry of the rectangle itself** to organize visual space:

- **Visual Rhythm & Directional Flow ("Gamut"):** Diagonal and reciprocal lines give you natural angles to align horizons, architectural perspective, tree limbs, cast shadows, or the gesture of a figure—guiding the viewer's eye through the frame with intentional movement rather than static boxes.
- **Harmonic Proportions matched to Your Canvas:** Because the lines spring directly from the corners and midpoints of your chosen frame (`4:3`, `3:2`, Golden Ratio `1.618`, Root-2 `1.414`, `16:9`, or `1:1`), every intersection automatically produces organic subdivisions (halves, thirds, quarters, and golden sections) tailored to the exact proportions of the canvas, panel, or print you plan to work on.
- **A Digital Viewfinder & "Claude Glass" in the Field:** Pairing live armatures with the **B&W Value** preset and optical **f-stop depth-of-field** lets plein-air painters, illustrators, and photographers test compositions on location, squint down complex scenes into big light-and-shadow masses, and lock focus on the true center of interest.
- **Seamless Studio Transfer (Why Dual Capture Matters):**
  - Use the **`_armature.jpg`** copy to lightly pencil the matching geometric grid onto your physical canvas, panel, or sketchbook and place major landmarks accurately without tedious grid-squaring.
  - Keep the **`_clean.jpg`** copy side-by-side to judge subtle color, atmosphere, and edge quality unobstructed—or share it directly as a finished photograph.

---

## Features

- **Exact Preview-to-Photo Alignment:** A single pure-Kotlin geometry engine (`ArmatureGeometry`) drives both the live Compose `Canvas` overlay and the `android.graphics.Canvas` JPEG renderer over the identically framed rectangle (`4:3`, `3:2`, `φ` Golden `1.618`, `√2` Root-2, `16:9`, and `1:1`).
- **Classical Armature Constructions:**
  - **Harmonic Armature (14-Line):** 2 main diagonals, 8 corner-to-midpoint lines, and 4 central diamond lines.
  - **Complete Armature (Bouleau 16-Line):** Adds central vertical and horizontal medians per Charles Bouleau's *The Painter's Secret Geometry*.
  - **Dynamic Symmetry (Reciprocal):** Jay Hambidge's main diagonals, $90^\circ$ perpendicular corner reciprocals, and harmonic Eye axes.
  - **Rabatment of the Square:** Main diagonals paired with inward-rotated end squares and their diagonals.
- **Unobstructed Brightness, Contrast & Hue Controls (Photo + Overlay):**
  - **Camera Photo:** Compact inline pill strip (`f-Stop`, `EV`, `Bright`, `Contrast`, `Hue/Tone`) opens one translucent scrubber at a time below the viewfinder—with rainbow spectrum hue track, zero-detent haptic snap, compositional presets (`Natural`, `B&W Value`, `Punchy`, `Warm`, `Cool`), and a press-and-hold **Compare** button.
  - **Armature Overlay:** Scrimless appearance sheet with a $0^\circ\text{–}360^\circ$ rainbow **Overlay Hue** bar, **Overlay Brightness** bar, and **Overlay Contrast Halo** slider (automatically switching between black and white contrast halos for dark vs. light strokes).
- **Hardware AF/AE Focus Lock & Exposure Drag:**
  - **Long-press** anywhere on the viewfinder, tap the lock button next to the focus reticle, or tap the top-bar lock icon to engage persistent hardware **AF/AE Focus Lock** (`disableAutoCancel()`).
  - Drag vertically on the `☀` handle beside the focus ring to adjust sensor **Exposure Compensation (EV)**.
- **f-Stop Optical Depth-of-Field Effects (`Native`, `f/1.4` – `f/16`):**
  - Anchors a sharp focal plane to your active/locked focus point with smooth radial bokeh falloff and natural wide-open optical vignette—previewed live at 60 fps via a 12-tap Golden-Angle AGSL shader on Android 13+ (`API 33+`) and rendered onto both high-resolution saved JPEGs across all supported Android versions (`API 26+`). Also drives physical `LENS_APERTURE` via `Camera2Interop` on variable-aperture hardware.

---

## Build & Carbon Tracking

Standard build and unit test command:

```bash
./gradlew testDebugUnitTest assembleDebug
```

To automatically measure wall-clock build energy and append $\text{CO}_2\text{e}$ emissions to [CARBON_FOOTPRINT.md](CARBON_FOOTPRINT.md):

```bash
python3 scripts/track_build_carbon.py ./gradlew testDebugUnitTest assembleDebug
```

### Estimated Carbon Emissions Summary (for Project Offset)

Tracked using the Green Software Foundation **Software Carbon Intensity (SCI)** methodology ($C = E \times I + M$) for an 8-core Linux desktop workstation (`390 gCO2e/kWh` US eGRID location-based average + embodied hardware) plus network transfer and cloud AI inference:

- **Workstation Builds & Interactive Session:** `~70.2 Wh` (`39.0 gCO2e`)
- **Network Dependency & Docs Transfer (`~65 MB`):** `~3.9 Wh` (`1.5 gCO2e`)
- **Cloud AI Inference & Web Grounding:** `~38.0 Wh` (`18.5 gCO2e`)
- **Cumulative Point Estimate:** **`~59.5 gCO2e` (`0.060 kgCO2e`)**
- **Recommended `2×` Conservative Offset Target:** **`120 gCO2e` (`0.12 kgCO2e`)**

See [CARBON_FOOTPRINT.md](CARBON_FOOTPRINT.md) for the full breakdown, formulas, and automated per-build log.
