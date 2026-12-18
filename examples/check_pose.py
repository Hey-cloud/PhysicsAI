"""Compare two still frames of a PhysicsAI raw motion CSV to independent references."""

import argparse
import csv
import json
import math
from pathlib import Path


def finite(value):
    number = float(value)
    if not math.isfinite(number):
        raise ValueError("Expected a finite value")
    return number


def compare(rows, start, end, ruler_mm, angle_deg):
    """Frame numbers are one-based, including rejected frames as shown in Journal."""
    if not 1 <= start < end <= len(rows) <= 240:
        raise ValueError("Choose two increasing frame numbers from this recording")
    ruler_mm, angle_deg = finite(ruler_mm), finite(angle_deg)
    if not 0 <= ruler_mm <= 10000 or not 0 <= angle_deg <= 180:
        raise ValueError("Expected 0–10000 mm and 0–180 degrees")
    poses = []
    previous = None
    gaps = 0
    for row in rows:
        if None in row or None in row.values():
            raise ValueError("Unexpected row width")
        if any(row[k] != rows[0][k] for k in ("target", "profile", "coordinates", "pose_model")):
            raise ValueError("Inconsistent geometry")
        if ((row["pose_model"], row["target"]) not in {
                ("lid-ippe/1", "LID"), ("lid-ippe/1", "STRIP"), ("texture-lk-ippe/1", "NATURAL")}
                or row["coordinates"] not in {"camera", "table"}):
            raise ValueError("Unsupported capture")
        ns = int(row["camera_ns"])
        if ns < 0 or (previous is not None and ns <= previous):
            raise ValueError("Camera timestamps must increase")
        if previous is not None and ns - previous > 150_000_000:
            gaps += 1
        previous = ns
        fields = [row[k] for k in ("x_mm", "y_mm", "z_mm", "qw", "qx", "qy", "qz")]
        if row["loss"]:
            if any(fields):
                raise ValueError("Rejected frame contains a pose")
            poses.append(None)
            continue
        point = tuple(map(finite, fields[:3]))
        quat = tuple(map(finite, fields[3:]))
        norm = math.hypot(*quat)
        if abs(norm - 1) > 1e-6:
            raise ValueError("Invalid quaternion")
        poses.append((point, tuple(x / norm for x in quat)))

    a, b = poses[start - 1], poses[end - 1]
    if a is None or b is None:
        raise ValueError("Choose accepted endpoints. Missing observations cannot be interpolated")
    distance = math.dist(a[0], b[0])
    dot = sum(x * y for x, y in zip(a[1], b[1]))
    angle = math.degrees(2 * math.acos(min(1, abs(dot))))
    return {
        "axes": rows[0]["coordinates"],
        "total_frames": len(rows),
        "rejected_frames": poses.count(None),
        "time_gaps_over_150_ms": gaps,
        "selected_frames": [start, end],
        "distance_mm": distance,
        "ruler_mm": ruler_mm,
        "distance_error_mm": distance - ruler_mm,
        "shortest_rotation_deg": angle,
        "reference_deg": angle_deg,
        "rotation_error_deg": angle - angle_deg,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", type=Path)
    parser.add_argument("first", type=int)
    parser.add_argument("last", type=int)
    parser.add_argument("--mm", type=float, required=True, help="Measured straight-line separation")
    parser.add_argument("--degrees", type=float, required=True, help="Measured shortest rotation, 0 to 180")
    args = parser.parse_args()
    try:
        if args.csv.stat().st_size > 1024 * 1024:
            raise ValueError("File exceeds 1 MiB")
        with args.csv.open("r", encoding="utf-8-sig", newline="") as stream:
            reader = csv.DictReader(stream, strict=True)
            keys = reader.fieldnames or []
            if not keys or len(set(keys)) != len(keys):
                raise ValueError("Missing or duplicate column names")
            rows = []
            for row in reader:
                if len(rows) >= 240:
                    raise ValueError("Too many frames")
                rows.append(row)
        data = compare(rows, args.first, args.last, args.mm, args.degrees)
        print(json.dumps(data, indent=2, allow_nan=False))
    except (OSError, ValueError, csv.Error, KeyError, OverflowError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
