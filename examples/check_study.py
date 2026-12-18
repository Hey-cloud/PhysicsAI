"""Independently refit a PhysicsAI schema 6, 7, 8 or 9 study with Python's standard library."""

import argparse
import csv
import json
import math
from pathlib import Path
from statistics import mean


def require(ok, message):
    if not ok:
        raise ValueError(message)


def case(row, synthetic):
    x = row["inputs"]
    p = x["probabilities"]
    start, actual = x["start"], row["actual"]
    require(1 <= start <= 6 and 1 <= actual <= 6 and type(actual) is int and type(start) is int,
            "Invalid face")
    require(len(p) == 6 and all(0 < v <= 1 for v in p) and abs(sum(p) - 1) < 1e-8,
            "Invalid original probabilities")
    limit = 15.0 if x["sourceModel"] == "cube-motion/3" else 6.01
    require(0 <= x["peakSpeed"] <= 2.00001 and 0.25 <= x["duration"] <= limit
            and type(x["closed"]) is bool and type(x["round"]) is bool, "Invalid inputs")
    require(x["sourceModel"] in (["synthetic-scores/1"] if synthetic else ["cube-motion/3", "cube-motion/2", "cube-slide/1"]),
            "Unexpected input model or mixed data")
    terms = (1, x["peakSpeed"] / 2, x["duration"] / 6, int(x["closed"]), int(x["round"]))
    return [math.log(v) for v in p], start - 1, terms, actual - 1


def predict(row, weights):
    logs, start, terms, _ = row
    logits = [w + (1 + weights[6] / 4) * v for w, v in zip(weights, logs)]
    logits[start] += sum(t * w for t, w in zip(terms, weights[7:]))
    top = max(logits)
    unscaled = [math.exp(z - top) for z in logits]
    total = sum(unscaled)
    return [v / total for v in unscaled]


def train(rows, penalty):
    weights = [0.0] * 12
    for _ in range(160):
        gradient = [0.0] * 12
        for row in rows:
            logs, start, terms, actual = row
            residual = predict(row, weights)
            residual[actual] -= 1
            for i, error in enumerate(residual):
                gradient[i] += error
                gradient[6] += error * logs[i] / 4
            for j, term in enumerate(terms, 7):
                gradient[j] += term * residual[start]
        weights = [w - 0.35 * (g / len(rows) + penalty * w) for w, g in zip(weights, gradient)]
    return weights


def losses(p, actual):
    return sum((v - (i == actual)) ** 2 for i, v in enumerate(p)), -math.log(p[actual])


def verify(study, table=None):
    model = study["model"]
    require(study["protocol"] == "forward-60-20-20/1" and model["version"] == "dice-correction/1",
            "Unsupported study or model version")
    require(30 <= len(study["rows"]) <= 500 and type(study["synthetic"]) is bool, "Invalid dataset")
    rows = [case(row, study["synthetic"]) for row in study["rows"]]
    a, b = 3 * len(rows) // 5, 4 * len(rows) // 5
    penalties = (0.01, 0.08, 0.5)
    candidates = [train(rows[:a], k) for k in penalties]
    validation = [mean(-math.log(predict(row, w)[row[3]]) for row in rows[a:b]) for w in candidates]
    best = validation.index(min(validation))
    weights = candidates[best]

    def matches(left, right):
        return len(left) == len(right) and all(abs(x - y) < 1e-9 for x, y in zip(left, right))

    require(matches(validation, study["validationLosses"]) and penalties[best] == model["penalty"]
            and matches(weights, model["weights"]), "The stored fit differs from the independent refit")
    if table is not None:
        with table.open(encoding="utf-8", newline="") as stream:
            reader = csv.DictReader(stream)
            for i, row in enumerate(rows):
                line = next(reader, None)
                split = "train" if i < a else "validation" if i < b else "test"
                require(line and line["split"] == split and int(line["actual"]) == row[3] + 1
                        and int(line["number"]) == i + 1, "CSV assignment mismatch")
                p = predict(row, weights)
                require(matches(p, [float(line[f"fit_{j}"]) for j in range(1, 7)])
                        and matches(losses(p, row[3]), [float(line["fit_brier"]), float(line["fit_log_loss"])]),
                        "CSV fitted prediction or score mismatch")
            require(next(reader, None) is None, "Unexpected CSV rows")
    print("Synthetic example" if study["synthetic"] else "Recorded study with user-entered outcomes")
    print(f"Verified refit with penalty {penalties[best]} on {a} training and {b-a} validation cases.")
    print(f"Scores on {len(rows)-b} held-out cases")
    for label, w in (("Fitted", weights), ("Original", [0.0] * 12)):
        scores = [losses(predict(row, w), row[3]) for row in rows[b:]]
        print(f"{label} mean Brier {mean(s[0] for s in scores):.6f}, log loss {mean(s[1] for s in scores):.6f}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("study", type=Path)
    parser.add_argument("--csv", type=Path, help="Also check fitted probabilities, splits and scores in a study CSV")
    args = parser.parse_args()
    try:
        require(args.study.stat().st_size <= 2_000_000, "Study file exceeds 2 MB")
        record = json.loads(args.study.read_text(encoding="utf-8"))
        require(record["schema"] in (6, 7, 8, 9) and record["study"], "Choose a schema 6, 7, 8 or 9 learning study")
        verify(record["study"], args.csv)
    except (ValueError, TypeError, KeyError, OSError, ArithmeticError, RecursionError, csv.Error) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
