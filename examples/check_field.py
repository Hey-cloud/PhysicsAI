"""Offline, session-separated analysis of privately exported schema 9 dice records."""
import argparse
import csv
from collections import Counter, defaultdict
import json
import math
import random
from pathlib import Path
import re
from statistics import mean


COLUMNS = "attempt session split device apparatus intensity status record".split()
FAILURES = {"abandoned", "lost", "unsupported", "late", "ambiguous", "other"}
MODELS = {"cube-motion/2", "cube-motion/3"}
UNIFORM = [1/6] * 6


def require(ok, message):
    if not ok:
        raise ValueError(message)


def load_lock(file):
    require(not file.is_symlink() and file.is_file() and file.stat().st_size <= 524288,
            "Expected a local dice JSON up to 512 KiB")
    root = json.loads(file.read_text(encoding="utf-8"))
    trial = root["dice"]
    f = trial["forecast"]
    c = f["config"]
    path = c["path"]
    require(root["schema"] == 9 and c["model"] in MODELS and path["source"] == "track",
            "Use schema 9 recorded locks only")
    start, gen, lock = path["sourceStartMs"], f["generatedMs"], trial["lockedMs"]
    duration = path["points"][-1]["time"]
    require(all(type(t) is int and t > 0 for t in (start, gen, lock)) and
            0.25 <= duration <= 15 and start + int(duration*1000) <= gen <= lock == root["createdMs"],
            "Invalid observation or generation chronology")
    y, revealed, top = trial["result"], trial["revealedMs"], c["pose"]["top"]
    require(type(top) is int and top in range(1, 7), "Starting face missing")
    require((y is None and revealed is None) or
            (type(y) is int and y in range(1, 7) and type(revealed) is int and revealed > lock),
            "Invalid outcome or reveal chronology")
    n, counts, failed = c["count"], f["settled"], f["unstable"]
    require(type(n) is int and n in (32, 64, 128, 256) and len(counts) == 6 and
            all(type(k) is int and 0 <= k <= n for k in [*counts, failed]) and sum(counts)+failed <= n,
            "Invalid ensemble counts")
    resolved = sum(counts)
    p = [(k+.5)/(resolved+3) for k in counts] if resolved*5 >= n*4 else None
    return start, revealed or lock, c["model"], top, p, y


def metrics(pairs):
    loss, brier, entropy, confidence, correct = [], [], [], [], []
    ranks = [[], []]
    matrix = [[0]*7 for _ in range(6)]
    for p, y in pairs:
        order = sorted(range(6), key=p.__getitem__, reverse=True)
        choices = []
        for k in (1, 2):
            valid = p[order[k-1]] - p[order[k]] > 1e-12
            if valid:
                ranks[k-1].append((y-1) in order[:k])
            choices.append(valid)
        if choices[0]:
            confidence.append(max(p))
            correct.append(order[0]+1 == y)
        matrix[y-1][order[0] if choices[0] else 6] += 1
        brier.append(sum((v-int(i+1 == y))**2 for i, v in enumerate(p)))
        loss.append(-math.log(p[y-1]))
        entropy.append(-sum(v*math.log2(v) for v in p))
    bins = []
    for i in range(5):
        grouped = [(p, hit) for p, hit in zip(confidence, correct) if min(int(p*5), 4) == i]
        if grouped:
            bins.append(dict(lower=i/5, count=len(grouped), predicted=mean(p for p, _ in grouped),
                             observed=mean(hit for _, hit in grouped)))
    ece = (sum(b["count"]*abs(b["predicted"]-b["observed"]) for b in bins)/len(correct)
           if correct else None)
    return dict(n=len(pairs), brier=mean(brier), log_loss=mean(loss), entropy_bits=mean(entropy),
                top_1_and_2=[dict(hits=sum(r), eligible=len(r), accuracy=mean(r) if r else None)
                             for r in ranks], calibration_error=ece, reliability=bins,
                actual_by_predicted_last_column_ties=matrix)


def paired_interval(pairs):
    """Resample intact scored sessions. Estimate a trial-weighted paired Brier difference."""
    by_session = defaultdict(list)
    for p, y, _, _, row in pairs:
        difference = sum((v-int(i+1 == y))**2 for i, v in enumerate(p)) - 5/6
        by_session[row["session"]].append(difference)
    groups = [(sum(values), len(values)) for values in by_session.values()]
    if len(groups) < 2:
        return None
    generator = random.Random(9173)
    estimates = []
    for _ in range(2000):
        total, count = 0.0, 0
        for delta, n in generator.choices(groups, k=len(groups)):
            total += delta
            count += n
        estimates.append(total/count)
    estimates.sort()
    return dict(sessions=len(groups), original_minus_uniform=sum(x for x, _ in groups)/len(pairs),
                percentile_95=[estimates[49], estimates[1949]], replicates=2000, seed=9173,
                warning="Exploratory. Assumes independent sessions. Few sessions give unreliable limits.")


def coverage_curve(pairs, attempts):
    # Ties remain abstentions even when the score exceeds the selected cutoff.
    curve = []
    for threshold in (0, .25, .5, .75, .9):
        outcomes = []
        for p, y, *_ in pairs:
            top, runner = sorted(p, reverse=True)[:2]
            if top >= threshold and top-runner > 1e-12:
                outcomes.append(p.index(top)+1 == y)
        curve.append(dict(minimum_share=threshold, n=len(outcomes), coverage=len(outcomes)/attempts,
                          hit_rate=mean(outcomes) if outcomes else None))
    return curve


def analyze(manifest):
    require(manifest.stat().st_size <= 1048576, "Attempt table exceeds 1 MiB")
    with manifest.open(encoding="utf-8-sig", newline="") as stream:
        reader = csv.DictReader(stream)
        require(reader.fieldnames == COLUMNS, "Unexpected attempt table header")
        rows = list(reader)
    require(1 <= len(rows) <= 5000, "Use 1 to 5000 attempts")
    sessions, attempts, training, previous = {}, set(), Counter(), 0
    seen_test = False
    totals = {"train": Counter(), "test": Counter()}
    pairs = []
    for line, row in enumerate(rows, 2):
        try:
            require(None not in row and all(re.fullmatch(r"[A-Za-z0-9_-]{1,40}", row[key])
                    for key in COLUMNS[:-1]), "Use short pseudonymous identifiers")
            attempt, session, split, status = (row[k] for k in ("attempt", "session", "split", "status"))
            require(attempt not in attempts, "Duplicate attempt")
            attempts.add(attempt)
            require(split in totals and not (seen_test and split == "train"), "Training must precede test")
            seen_test |= split == "test"
            require(sessions.setdefault(session, split) == split, "Session crosses the split")
            counts = totals[split]
            counts["attempts"] += 1
            if status in FAILURES:
                require(row["record"] == "", "Failed attempts must omit the record")
                counts[status] += 1
                continue
            require(status == "lock" and re.fullmatch(r"[A-Za-z0-9_-]{1,80}\.json", row["record"]),
                    "Expected a supported failure or a sibling JSON filename")
            start, end, model, top, p, y = load_lock(manifest.parent / row["record"])
            require(start > previous, "Duplicate, overlapping or out-of-order capture")
            previous = end
            counts["locks"] += 1
            counts["withheld"] += int(p is None)
            if y is None:
                counts["missing_outcome"] += 1
                continue
            counts["revealed"] += 1
            if split == "train":
                training[y] += 1
            if p is not None:
                counts["scored"] += 1
                if split == "test":
                    pairs.append((p, y, top, model, row))
        except (KeyError, TypeError, IndexError, ValueError, OSError, RecursionError, OverflowError) as error:
            detail = str(error) if type(error) is ValueError else "Malformed row or unreadable record"
            raise ValueError(f"Manifest line {line}. {detail}") from None
    require(training and seen_test, "Need earlier training outcomes and a separate test session")
    result = {"protocol": "field-session/1", "attempt_counts": totals,
              "test_coverage": len(pairs)/totals["test"]["attempts"],
              "training_labels": [training[i] for i in range(1, 7)]}
    if not pairs:
        return result
    frequency = [(training[i]+.5)/(sum(training.values())+3) for i in range(1, 7)]
    result["original"] = metrics([(p, y) for p, y, *_ in pairs])
    result["uniform"] = metrics([(UNIFORM, y) for _, y, *_ in pairs])
    result["training_frequency"] = metrics([(frequency, y) for _, y, *_ in pairs])
    result["initial_top_one"] = mean(top == y for _, y, top, *_ in pairs)
    result["paired_brier"] = paired_interval(pairs)
    result["coverage_curve"] = coverage_curve(pairs, totals["test"]["attempts"])
    result["groups"] = {}
    for key in ("session", "model", "device", "apparatus", "intensity"):
        groups = defaultdict(list)
        for p, y, _, model, row in pairs:
            groups[model if key == "model" else row[key]].append((p, y))
        result["groups"][key] = {name: metrics(group) for name, group in groups.items()}
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    args = parser.parse_args()
    try:
        print(json.dumps(analyze(args.manifest), indent=2, allow_nan=False))
    except (OSError, UnicodeError, csv.Error, ValueError) as exc:
        parser.error(str(exc) if type(exc) is ValueError else "Could not read the local attempt table")
