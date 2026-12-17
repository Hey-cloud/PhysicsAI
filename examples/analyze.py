"""Read a PhysicsAI v1 or v2 export without external packages."""
import argparse
import json
import math
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    record = json.loads(parser.parse_args().file.read_text(encoding="utf-8"))
    if record["schema"] not in (1, 2):
        raise ValueError("Unsupported record version")
    print(record["title"])
    if record["track"]:
        points = record["track"]["samples"]
        elapsed = (points[-1]["ns"] - points[0]["ns"]) / 1e9
        path = sum(
            math.dist((a["position"]["x"], a["position"]["y"]),
                      (b["position"]["x"], b["position"]["y"]))
            for a, b in zip(points, points[1:])
        )
        print(f"{len(points)} samples over {elapsed:.3f} s")
        if elapsed > 0:
            print(f"Mean sampled path speed {path / elapsed:.3f} px/s")
    elif record["shot"]:
        print(f"Simulated range {record['shot']['range']:.3f} m")
    elif record.get("collision"):
        trial = record["collision"]
        print(f"Simulated impacts {trial['impacts']}")
        print(f"Energy change {trial['endEnergyJ'] - trial['initialEnergyJ']:.5f} J")
    elif record.get("ruler"):
        measurement = record["ruler"]
        ref = measurement["scale"]
        def distance(a, b):
            return math.hypot(a["x"] - b["x"], a["y"] - b["y"])
        scale = ref["metres"] / distance(ref["first"], ref["second"])
        length = scale * distance(measurement["start"], measurement["end"])
        print(f"Estimated planar length {length:.4f} m")
    else:
        print("Field note")


if __name__ == "__main__":
    main()
