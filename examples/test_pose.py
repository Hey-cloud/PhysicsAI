"""Synthetic reference tests, including a quaternion sign change and a missing frame."""

import math
import unittest
from check_pose import compare


class PoseCheck(unittest.TestCase):
    def setUp(self):
        a = dict(camera_ns=1, profile="synthetic", target="STRIP", coordinates="table",
                 pose_model="lid-ippe/1", loss="", x_mm=0, y_mm=0, z_mm=-30, qw=1, qx=0, qy=0, qz=0)
        b = dict(a, camera_ns=40_000_001, loss="MISSING",
                 x_mm="", y_mm="", z_mm="", qw="", qx="", qy="", qz="")
        c = dict(a, camera_ns=250_000_001, x_mm=3, y_mm=4, qw=-math.sqrt(.5), qy=-math.sqrt(.5))
        self.rows = [a, b, c]

    def test_rotation_sign_distance_and_gap(self):
        result = compare(self.rows, 1, 3, 6, 88)
        self.assertAlmostEqual(-1, result["distance_error_mm"])
        self.assertAlmostEqual(2, result["rotation_error_deg"])
        self.assertEqual(1, result["rejected_frames"])
        self.assertEqual(1, result["time_gaps_over_150_ms"])

    def test_missing_endpoint(self):
        with self.assertRaises(ValueError):
            compare(self.rows, 1, 2, 0, 0)

    def test_invalid_headers_and_pose(self):
        for key, value in [("camera_ns", 1), ("qw", 0), ("x_mm", "nan"), ("profile", "other"),
                           ("coordinates", "camera"), ("loss", "MISSING")]:
            with self.subTest(key=key), self.assertRaises(ValueError):
                compare(self.rows[:2] + [dict(self.rows[-1], **{key: value})], 1, 3, 0, 0)

    def test_invalid_references(self):
        for d, angle in [(0, float("nan")), (-1, 0), (1, 181)]:
            with self.assertRaises(ValueError):
                compare(self.rows, 1, 3, d, angle)


if __name__ == "__main__":
    unittest.main()
