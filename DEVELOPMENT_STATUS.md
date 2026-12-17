# Feature completion matrix

PhysicsAI 0.3.0 debug, 2026-12-17. Tested means the described scope has direct automated or manual evidence. A tested calculation does not imply field accuracy. Implemented means a code path exists but verification is incomplete. Partial indicates a subset works. Planned work has no placeholder. Unsupported applies only to the tested hardware.

The extended collision lab passed 46 JVM and 16 Android tests. See [test results](TESTING.md).

| Master scope | Status | Evidence or outstanding work |
| --- | --- | --- |
| M1 native app, Gradle, signing | Tested | Kotlin/JVM core, Android Compose app, verified v2 debug signature, emulator and physical Pixel launch |
| M1 navigation and themes | Tested | Five working destinations, light/dark/system, phone and landscape layouts, DataStore |
| M1 permissions and capabilities | Tested | Camera denial, recovery link, grant, hardware feature report, no microphone or Internet permission |
| M1 local experiments | Tested | Room v1, create note, reopen, delete, search UI, atomic structured records |
| M1 camera preview | Tested | CameraX delivers frames to the Android 11 emulator. Front lens and device coverage remain open |
| M1 point tracking and loss | Tested | Synthetic padded Y planes, stationary and moving targets, ambiguous texture, occlusion, cleanup and negative timestamps |
| M1 motion prediction | Tested | 250 ms constant-velocity fit, RMS residual and explicit abstention. No calibrated confidence |
| M1 physical device qualification | Partial | Installed version 0.2.0 and resumed the Home activity on a Pixel with camera permission off. No field measurements |
| M2 planar calibration and ruler | Tested | Two taps, optional error bounds, length and angle, saved reference geometry. No depth or perspective correction |
| M2 interval and trajectory analysis | Tested | Displacement, path, velocity, local acceleration, speed plot, retrospective forecast errors |
| M2 timed positions | Tested | Timestamped positions, termination, saved final fit, JSON round trip and bounded capture |
| M2 phone motion | Implemented | Optional accelerometer and gyroscope association in Live. Timing and serialization tested synthetically |
| M2 synchronized device readings | Unsupported on tested emulator | Virtual camera clock reported UNKNOWN. Pairing requires a comparable camera time base. Physical Pixel sensor compatibility is untested |
| M2 recording and replay | Partial | Up to 15 s or 600 points, playback speed, stepping, opt-in save on stop, review after rotation, optional local grayscale snapshots and image stepping. No continuous video or audio |
| M3 analytical sandbox | Tested | Speed, gravity, elevation, angle, timeline, playback, reset and deterministic vacuum equations |
| M3 two-disk rigid-body simulation | Tested | Gravity, spin, friction, restitution, inertia, simultaneous corner contact, disk impacts, 150 numerical drop comparisons, 45 seeded stress runs |
| M3 seeded trials and replay | Tested | Presets, per-disk editing, seed reproduction, step, timeline, impact jump, pinned comparison, save and replay |
| M3 multi-disk simulation | Tested | Two to six disks, editable positions, loads, contact settings, velocity arrows, pinned scenes, legacy solver replay and multi-body CSV. Checks include a relay, stacked contacts and analytical post-pulse state |
| M3 broader scene support | Planned | Noncircular shapes, deformation, arbitrary group sizes and 3D contacts |
| M4 hidden state | Planned | Current tracker stops on loss. No occlusion propagation |
| M5 dice | Planned | No hidden-die face prediction, locking or scoring |
| M6 projectile module | Partial | Analytical free fall and ideal projectile. Other phenomena pending |
| M7 learning and analytics | Planned | No trained models, training pipeline or accuracy dashboard |
| M8 assistant, digital twins, AR | Planned | No external AI, 3D reconstruction or AR |
| M9 accessibility and performance | Partial | Screen labels, scrolling, 130% text in the dark collision player, bounded buffers and cleanup. Formal audits and benchmarks pending |
| M9 privacy and security | Partial | Local processing, restricted permissions, private data, backup exclusions, selective deletion. No encrypted exports or security audit |
| Journal interoperability | Partial | JSON and track CSV tested via the emulator's Android Downloads provider. Simulation CSV tested through local files. Images excluded. Picker UI, other providers, import and restore pending |
| Architecture and documentation | Implemented | Architecture, schema, device guides, tests, model boundaries, roadmap, handoff and Git history |

Remaining master-spec items are planned unless explicitly marked above. See TESTING.md for checks and KNOWN_LIMITATIONS.md for the release boundary.
