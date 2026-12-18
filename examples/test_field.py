"""All entries are synthetic. No external records or phone data."""
import csv
import json
import math
from pathlib import Path
import tempfile
import unittest

from check_field import analyze, COLUMNS


class FieldTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path = Path(folder.name) / "attempts.csv"
        self.rows = []
        self.add("a1", "s1", "train", 1)
        self.add("a2", "s2", "test", 2)

    def add(self, attempt, session, split, result, settled=32):
        t = (len(self.rows)+1)*10000
        f = dict(config=dict(model="cube-motion/3", count=32, pose=dict(top=1),
                            path=dict(source="track", sourceStartMs=t, points=[dict(time=7.0)])),
                 generatedMs=t+8000, settled=[settled, 0, 0, 0, 0, 0], unstable=0)
        trial = dict(forecast=f, lockedMs=t+8100, result=result, revealedMs=t+8200 if result else None)
        record = dict(schema=9, createdMs=t+8100, dice=trial)
        name = attempt+".json"
        (self.path.parent / name).write_text(json.dumps(record), encoding="utf-8")
        self.rows.append([attempt, session, split, "phone", "cup1", "low", "lock", name])

    def report(self):
        with self.path.open("w", newline="", encoding="utf-8") as f:
            writer = csv.writer(f)
            writer.writerow(COLUMNS)
            writer.writerows(self.rows)
        return analyze(self.path)

    def test_heldout_reference_and_ties(self):
        self.add("a3", "s3", "test", 1)
        r = self.report()
        self.assertEqual([1, 0, 0, 0, 0, 0], r["training_labels"])
        self.assertAlmostEqual((-math.log(.125)-math.log(.375))/2, r["training_frequency"]["log_loss"])
        self.assertAlmostEqual(5/6, r["uniform"]["brier"])
        self.assertEqual(.5, r["original"]["top_1_and_2"][0]["accuracy"])
        self.assertIsNone(r["original"]["top_1_and_2"][1]["accuracy"])
        self.assertEqual(2, len(r["groups"]["session"]))
        self.assertEqual(r["paired_brier"], self.report()["paired_brier"])
        self.assertEqual(2, r["paired_brier"]["sessions"])
        self.assertAlmostEqual(r["original"]["brier"]-5/6, r["paired_brier"]["original_minus_uniform"])
        self.assertEqual(.5, r["coverage_curve"][0]["hit_rate"])
        self.assertEqual(1, r["uniform"]["actual_by_predicted_last_column_ties"][1][-1])

    def test_denominators(self):
        self.add("a3", "s2", "test", None)
        self.add("a4", "s2", "test", 3, 25)
        self.rows.append(["a5", "s3", "test", "phone", "cup1", "high", "lost", ""])
        r = self.report()
        self.assertEqual(.25, r["test_coverage"])
        self.assertIsNone(r["paired_brier"])
        self.assertEqual(.25, r["coverage_curve"][0]["coverage"])
        self.assertEqual(1, r["attempt_counts"]["test"]["missing_outcome"])
        self.assertEqual(1, r["attempt_counts"]["test"]["withheld"])
        self.assertEqual(1, r["attempt_counts"]["test"]["lost"])

    def test_report_even_when_nothing_is_scorable(self):
        self.rows.pop()
        self.add("a3", "s2", "test", 4, 0)
        r = self.report()
        self.assertEqual(0, r["test_coverage"])
        self.assertNotIn("original", r)

    def test_reject_session_crossing_and_training_after_test(self):
        self.rows[1][1] = "s1"
        with self.assertRaisesRegex(ValueError, "Session crosses"):
            self.report()
        self.rows[1][1] = "s2"
        self.add("a3", "s3", "train", 3)
        with self.assertRaisesRegex(ValueError, "precede"):
            self.report()

    def test_reject_repeat_timing_and_external_paths(self):
        self.rows[1][-1] = "a1.json"
        with self.assertRaisesRegex(ValueError, "overlapping"):
            self.report()
        self.rows[1][-1] = "../a2.json"
        with self.assertRaisesRegex(ValueError, "sibling"):
            self.report()

    def test_reject_practice_late_and_inconsistent_counts(self):
        path = self.path.parent / "a2.json"
        raw = path.read_text(encoding="utf-8")
        for bad in (raw.replace('"track"', '"practice"'), raw.replace("28200", "28000"),
                    raw.replace('"unstable": 0', '"unstable": 1')):
            path.write_text(bad, encoding="utf-8")
            with self.assertRaises(ValueError):
                self.report()

    def test_resample_whole_sessions_and_keep_abstentions(self):
        self.add("a3", "s2", "test", 1)
        self.add("a4", "s3", "test", 1)
        self.add("a5", "s4", "test", None)
        r = self.report()
        # s2 contains one hit and one miss. The miss cannot be resampled alone.
        sessions = r["groups"]["session"]
        lo, hi = r["paired_brier"]["percentile_95"]
        self.assertAlmostEqual(sessions["s3"]["brier"]-5/6, lo)
        self.assertAlmostEqual(sessions["s2"]["brier"]-5/6, hi)
        self.assertEqual(.75, r["coverage_curve"][0]["coverage"])
        self.assertEqual(2, r["paired_brier"]["sessions"])


if __name__ == "__main__":
    unittest.main()
