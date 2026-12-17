# Carbon Footprint & Offset Ledger — Armature Overlay

This ledger tracks the estimated greenhouse gas emissions ($\text{CO}_2\text{e}$) generated during the design, AI-assisted implementation, dependency fetching, compilation, and testing of **Armature Overlay**, using the [Green Software Foundation Software Carbon Intensity (SCI)](https://sci-guide.greensoftware.foundation/) specification:

$$\text{C} = (E \times I) + M$$

where $E$ is energy consumed ($\text{kWh}$), $I$ is location-based marginal/average grid carbon intensity ($\text{gCO}_2\text{e}/\text{kWh}$), and $M$ is amortized embodied hardware emissions.

---

## 1. Methodology & Hardware Parameters

- **Local Development Workstation:** 8-core x86_64 Linux desktop (`125 W` CPU TDP; estimated `155 W` total wall draw during multi-core Gradle/Kotlin/DEX compilation and `65 W` interactive baseline).
- **Grid Carbon Intensity ($I$):** `390 gCO2e/kWh` (conservative US EPA eGRID location-based average for UTC-05:00).
- **Embodied Workstation Amortization ($M$):** `12.0 gCO2e/hour` (`~210 kgCO2e` desktop manufacturing footprint amortized over 4 years @ 12 hours/day).
- **Network Transfer Intensity:** `0.06 kWh/GB` (IEA / Green Web Foundation fixed-line + CDN transfer estimate).
- **Cloud AI Inference & Grounding:** Location-based upper-bound accounting across all multi-step coding turns, context processing, code generation, datacenter PUE (`1.10`), and embodied accelerator amortization. *(Location-based figures are used rather than market-based renewable matching so voluntary carbon offsets cover full physical grid impact.)*

---

## 2. Cumulative Development Emissions Summary

| Source Category | Activity / Measurement | Energy ($E$) | Emissions ($\text{gCO}_2\text{e}$) |
|---|---|---:|---:|
| **Local Build & Test Compute** | Initial scaffold, KB indexing, 4 Gradle compile/DEX/test runs (`~301 s` @ `130–155 W` + embodied) | `12.80 Wh` | `6.01 gCO2e` |
| **Workstation Interactive Session** | Active IDE/OS baseline during ~53 min non-compile session (`65 W` + embodied) | `57.42 Wh` | `32.99 gCO2e` |
| **Network Artifact Transfer** | Android KB (`21 MB`) + CameraX 1.7 / Compose / Maven artifacts (`~44 MB`, total `~65 MB`) | `3.90 Wh` | `1.52 gCO2e` |
| **Cloud AI Assistance & Search** | 3 multi-step engineering turns (~35 tool steps + 6 web grounding queries + PUE/embodied) | `38.00 Wh` | `18.50 gCO2e` |
| **Baseline Subtotal (v1.0)** | **Complete v1.0 implementation & verification** | **`112.12 Wh`** | **`59.02 gCO2e`** |

### Recommended Offset Target at Completion
- **Point Estimate:** `~59.5 gCO2e` (`0.0595 kgCO2e`) *(including final tracked verification build below)*
- **Recommended `2×` Conservative Offset Target:** **`120 gCO2e` (`0.12 kgCO2e`)** — accounts for upstream ISP routing, monitor draw, and model variance. *(Equivalent to ~0.30 miles / 480 m in an average gasoline passenger vehicle.)*

---

## 3. Automated Build Energy & Carbon Log

Run future Gradle builds via `python3 scripts/track_build_carbon.py ./gradlew testDebugUnitTest assembleDebug` to automatically append measured build durations and $\text{CO}_2\text{e}$ below:

| Timestamp | Command & Status | Wall Duration | Estimated Energy | Estimated Emissions |
|---|---|---:|---:|---:|
| `2026-12-10T21:37:35-05:00` | `android create + KB index` (PASS) | 21.0 s | 0.758 Wh | **0.366 gCO2e** |
| `2026-12-10T22:00:25-05:00` | `./gradlew testDebugUnitTest assembleDebug` (INITIAL) | 128.0 s | 5.511 Wh | **2.576 gCO2e** |
| `2026-12-10T22:03:01-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 129.0 s | 5.554 Wh | **2.596 gCO2e** |
| `2026-12-10T22:03:30-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 6.0 s | 0.258 Wh | **0.121 gCO2e** |
| `2026-12-10T22:29:41-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 16.7 s | 0.719 Wh | **0.336 gCO2e** |
| `2026-12-10T22:41:17-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 11.7 s | 0.503 Wh | **0.235 gCO2e** |
| `2026-12-14T21:01:47-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 37.9 s | 1.631 Wh | **0.762 gCO2e** |
| `2026-12-14T21:21:37-05:00` | `./gradlew assembleDebug` (PASS) | 30.6 s | 1.320 Wh | **0.617 gCO2e** |
| `2026-12-14T21:27:56-05:00` | `./gradlew assembleDebug` (PASS) | 14.4 s | 0.620 Wh | **0.290 gCO2e** |
| `2026-12-14T21:54:58-05:00` | `./gradlew assembleDebug` (PASS) | 3.2 s | 0.137 Wh | **0.064 gCO2e** |
| `2026-12-14T22:14:22-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 24.2 s | 1.041 Wh | **0.486 gCO2e** |
| `2026-12-14T22:30:15-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 14.7 s | 0.631 Wh | **0.295 gCO2e** |
| `2026-12-14T22:58:12-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 9.6 s | 0.412 Wh | **0.193 gCO2e** |
| `2026-12-14T23:31:50-05:00` | `./gradlew testDebugUnitTest assembleDebug` (PASS) | 14.5 s | 0.622 Wh | **0.291 gCO2e** |
| `2026-12-16T20:26:38-05:00` | `./gradlew testDebugUnitTest assembleDebug assembleRelease` (PASS) | 183.8 s | 7.915 Wh | **3.700 gCO2e** |
<!-- AUTOMATED_BUILD_LOG_ROWS -->
