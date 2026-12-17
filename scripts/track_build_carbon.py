#!/usr/bin/env python3
"""
Lightweight Software Carbon Intensity (SCI) build wrapper for Armature Overlay.
Measures exact wall-clock build time on an 8-core desktop workstation (125W CPU TDP)
and appends an auditable energy & CO2e entry to CARBON_FOOTPRINT.md.

Usage:
  python3 scripts/track_build_carbon.py ./gradlew testDebugUnitTest assembleDebug
"""

from datetime import datetime, timezone
from pathlib import Path
import subprocess
import sys
import time

# Workstation & regional grid constants (US Eastern / eGRID average, conservative location-based)
ACTIVE_BUILD_WATTS = 155.0        # 125W CPU TDP under multi-core Gradle load + RAM/SSD/board
GRID_INTENSITY_G_PER_KWH = 390.0  # EPA eGRID US average (~380-400 gCO2e/kWh)
EMBODIED_G_PER_HOUR = 12.0        # Desktop embodied carbon (~210 kgCO2e amortized over 4 yrs @ 12h/day)


def main() -> int:
    cmd = sys.argv[1:] or ["./gradlew", "assembleDebug"]
    repo_root = Path(__file__).resolve().parent.parent
    ledger_path = repo_root / "CARBON_FOOTPRINT.md"

    start_ts = datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")
    t0 = time.monotonic()
    proc = subprocess.run(cmd, cwd=repo_root)
    elapsed_sec = time.monotonic() - t0

    hours = elapsed_sec / 3600.0
    energy_wh = ACTIVE_BUILD_WATTS * hours
    operational_g = (energy_wh / 1000.0) * GRID_INTENSITY_G_PER_KWH
    embodied_g = EMBODIED_G_PER_HOUR * hours
    total_g = operational_g + embodied_g

    status = "PASS" if proc.returncode == 0 else f"EXIT {proc.returncode}"
    cmd_str = " ".join(cmd)
    row = (
        f"| `{start_ts}` | `{cmd_str}` ({status}) | "
        f"{elapsed_sec:.1f} s | {energy_wh:.3f} Wh | **{total_g:.3f} gCO2e** |\n"
    )

    if ledger_path.exists():
        content = ledger_path.read_text(encoding="utf-8")
        marker = "<!-- AUTOMATED_BUILD_LOG_ROWS -->"
        if marker in content:
            content = content.replace(marker, row + marker)
            ledger_path.write_text(content, encoding="utf-8")

    print(
        f"[Carbon Tracker] {elapsed_sec:.1f}s | {energy_wh:.3f} Wh | "
        f"{total_g:.3f} gCO2e logged to CARBON_FOOTPRINT.md"
    )
    return proc.returncode


if __name__ == "__main__":
    raise SystemExit(main())
