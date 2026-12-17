# Feature completion matrix

PhysicsAI 0.2.0 debug, 2026-12-17. Tested means the described scope has direct automated or manual evidence. A tested calculation does not imply field accuracy. Implemented means the code path exists but verification is incomplete. Partial means a subset of the specification works. Blocked denotes a missing prerequisite. Unsupported refers to the tested hardware only. Planned work has no user-facing placeholder.

Milestone 2 passed 26 core tests and ten Android tests with zero lint errors. See TESTING.md for the verification history.

| Master scope | Status | Evidence or outstanding work |
| --- | --- | --- |
| M1 native app, Gradle, signing | Tested | Kotlin/JVM core, Android Compose app, debug APK, emulator launch |
| M1 navigation and themes | Tested | Five working destinations, light/dark/system, phone and landscape layouts, DataStore |
| M1 permissions and capabilities | Tested | Camera denial, recovery link, grant, hardware feature report, no microphone or Internet permission |
| M1 local experiments | Tested | Room v1, create note, reopen, delete, search UI, atomic structured records |
| M1 camera preview | Tested | CameraX delivers frames to the Android 11 emulator. Front lens and device coverage remain open |
| M1 point tracking and loss | Tested | Synthetic padded Y planes, stationary and moving targets, ambiguous texture, occlusion, cleanup and negative timestamps |
| M1 motion prediction | Tested | 250 ms constant-velocity fit, RMS residual and explicit abstention. No calibrated confidence |
| M1 physical device qualification | Partial | A Pixel is available for a Home launch check. Field accuracy unknown |
| M2 planar calibration and ruler | Tested | Two taps, optional error bounds, length and angle, saved reference geometry. No depth or perspective correction |
| M2 interval and trajectory analysis | Tested | Displacement, path, velocity, local acceleration, speed plot, retrospective forecast errors |
| M2 timed positions | Tested | Timestamped positions, termination, saved final fit, JSON round trip and bounded capture |
| M2 phone motion | Implemented | Optional accelerometer and gyroscope association in Live. Timing and serialization tested synthetically |
| M2 synchronized device readings | Unsupported on current hardware | AVD reports UNKNOWN camera time source. The app refuses to join incomparable streams |
| M2 recording and replay | Partial | Position playback, speed, stepping, opt-in save on stop, pending track review across rotation. No video or audio |
| M3 analytical sandbox | Tested | Speed, gravity, elevation, angle, timeline, playback, reset and deterministic vacuum equations |
| M3 two-disk rigid-body simulation | Tested | Gravity, spin, friction, restitution, inertia, wall and disk impacts, step-size controls and analytical tests |
| M3 seeded trials and replay | Tested | Presets, per-disk editing, seed reproduction, step, timeline, impact jump, pinned comparison, save and replay |
| M3 broader scene support | Planned | Arbitrary shapes, many bodies, deformation and 3D contacts |
| M4 hidden state | Planned | Current tracker stops on loss. No occlusion propagation |
| M5 dice | Planned | No hidden-die face prediction, locking or scoring |
| M6 projectile module | Partial | Analytical free fall and ideal projectile. Other phenomena pending |
| M7 learning and analytics | Planned | No trained models, training pipeline or accuracy dashboard |
| M8 assistant, digital twins, AR | Planned | No external AI, 3D reconstruction or AR |
| M9 accessibility and performance | Partial | Screen labels, system text scale, scrollable content, bounded buffers and cleanup. Formal audits and benchmarks pending |
| M9 privacy and security | Partial | Local processing, restricted permissions, private data, backup exclusions, selective deletion. No encrypted exports or security audit |
| Journal interoperability | Partial | JSON, numeric positions CSV, sample fixture and Python script. Real provider export, import and restore pending |
| Architecture and documentation | Implemented | Architecture, schema, device guides, tests, model boundaries, roadmap, handoff and Git history |

Remaining master-spec items are planned unless explicitly marked above. See TESTING.md for checks and KNOWN_LIMITATIONS.md for the release boundary.
