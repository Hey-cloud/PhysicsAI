# Feature completion matrix

PhysicsAI 0.1.0 debug, 2026-12-17. This is a local engineering build. Tested means the described scope has direct automated or manual evidence. A tested calculation does not imply field accuracy. Implemented means the code path exists but verification is incomplete. Partial means a subset of the specification works. Blocked denotes a missing prerequisite. Unsupported refers to the tested hardware only. Planned work has no user-facing placeholder.

Final verification passed 20 core tests and nine Android tests with no failures or skips. Lint reported zero errors and ten dependency-update warnings. Signature verification, installation and cold launch succeeded. See TESTING.md for the artifact digest and regression history.

| Master scope | Status | Evidence or outstanding work |
| --- | --- | --- |
| M1 native app, Gradle, signing | Tested | Kotlin/JVM core, Android Compose app, debug APK, emulator launch |
| M1 navigation and themes | Tested | Five working destinations, light/dark/system, phone and landscape layouts, DataStore |
| M1 permissions and capabilities | Tested | Camera denial, recovery link, grant, hardware feature report, no microphone or Internet permission |
| M1 local experiments | Tested | Room v1, create note, reopen, delete, search UI, atomic structured records |
| M1 camera preview | Tested | CameraX delivers frames to the Android 11 emulator. Front lens and device coverage remain open |
| M1 point tracking and loss | Tested | Synthetic padded Y planes, stationary and moving targets, ambiguous texture, occlusion, cleanup and negative timestamps |
| M1 motion prediction | Tested | 250 ms constant-velocity fit, RMS residual and explicit abstention. No calibrated confidence |
| M1 physical device qualification | Blocked | No physical Android device was connected. Field accuracy unknown |
| M2 scale and speed | Partial | Two taps, known planar length, preview px/s and conditional m/s. No depth, camera calibration model or perspective correction |
| M2 timed positions | Tested | Timestamped positions, termination, saved final fit, JSON round trip and bounded capture |
| M2 phone accelerometer | Implemented | Setup readout and optional associations in Live. Timed matching tested synthetically |
| M2 synchronized device readings | Unsupported on current hardware | AVD reports UNKNOWN camera time source. The app refuses to join incomparable streams |
| M2 recording and replay | Partial | Numerical samples and chart scrubber. No synchronized video or audio |
| M3 analytical sandbox | Tested | Speed, gravity, elevation, angle, timeline, playback, reset and deterministic vacuum equations |
| M3 full rigid-body solver | Planned | Collision geometry, mass, restitution, friction, contact and multiple bodies |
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
