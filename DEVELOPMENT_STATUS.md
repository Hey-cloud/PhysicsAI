# Feature completion matrix

PhysicsAI 0.11.0 debug, 2026-12-17. Tested indicates direct automated or manual evidence for the stated scope. Synthetic accuracy cannot establish field performance. Experimental paths require independent measurements. Partial indicates outstanding scope.

The 0.11.0 build passed 156 JVM tests, 60 Android tests and 11 Python tests. Both lint runs reported no errors, ten dependency notices and one Android KTX suggestion. See [test results](TESTING.md).

| Master scope | Status | Evidence or outstanding work |
| --- | --- | --- |
| M1 native app, Gradle, signing | Tested | Kotlin/JVM core, Android Compose app, verified v2 debug signature, emulator and physical Pixel launch |
| M1 navigation and themes | Tested | Five original destinations, direct task shortcuts from Home, light and dark, phone and landscape layouts, DataStore |
| M1 permissions and capabilities | Tested | Camera denial, recovery link, grant, hardware feature report, no microphone or Internet permission |
| M1 local experiments | Tested | Room v3, create note, reopen, delete, search UI, atomic structured records |
| M1 camera preview | Tested | CameraX delivers frames to the Android 11 emulator. Front lens and device coverage remain open |
| M1 point tracking and loss | Tested | Padded Y planes, stationary and moving targets, ambiguity, rejected matches, cleanup and negative timestamps. Optional return search is a separate M4 analysis |
| M1 motion prediction | Tested | 250 ms constant-velocity fit, RMS residual and explicit abstention. No calibrated confidence |
| M1 physical device qualification | Partial | Updated to 0.10.0 on the Pixel and verified installed bytes and resumed MainActivity. Field measurements pending |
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
| M4 missing interval | Tested | Four alternative motion families, seed and particle count controls, position noise, optional reflecting edges, replay, synthetic and recorded inputs |
| M4 return and uncertainty | Tested | Conditional weighting, rejection, systematic resampling, sample radius, 250 ms continuation and abstention. Synthetic acceleration challenge covers 225 cases |
| M4 camera search | Partial | Opt-in four-window search and two-frame confirmation in synthetic CameraX frames. Returns kept separate. Physical identity and recall unvalidated |
| M4 sequential updates | Tested | Up to eight subsequent returns using the evolving posterior. Outliers stop assimilation. Earlier estimates stay unchanged. |
| M4 orientation | Tested | Manual directed planar headings, whole-turn alternatives and conservative error bounds. No automatic pose recovery. |
| M4 broader inference | Planned | General occluder geometry, calibrated priors, independent field studies, multi-object tracking and persistent identities |
| M5 dice simulation | Tested | Uniform 3D cube, square and cylindrical sliding covers, generated or measured translation, adjustable geometry, mass, contact settings, seed, budgets, gravity and settling. Numerical checks only. |
| M5 initial pose and cup tracking | Partial | Manual faces and dimensions, calibrated center track or two-marker planar orientation. No automatic face detection, measured lift or depth. |
| M5 lock, reveal and scores | Tested | Persistent forecasts, one outcome per lock, duplicate path rejection, fair-die comparator, conditional shares, entropy, Brier, log loss, practice exclusion, recent history and two export formats |
| M5 past outcomes | Tested | Matched Brier and log loss against earlier face counts, hit counts against the initial top face and exclusion of late reveals. Independent held-out evaluation pending. |
| M5 extended cup motion | Tested | Closed bottom, separate base coefficients, yaw and practice lift. Camera evidence uses synthetic Y planes. Physical validation pending. |
| M5 physical validation | Planned | Independent roll dataset, calibrated prediction accuracy, tilt, tapered cups, nonuniform dice, multiple dice and audio evidence |
| M6 projectile and bounce | Tested | Ideal launch, calibrated side-view initial velocity estimate, vertical bounce from heights, impulse, restitution and impact timing. No real-world validation. |
| M6 rolling and sliding | Tested | Ramp and slide models, paired wheel travel check with inconclusive range. Field thresholds unvalidated. |
| M6 rotation | Tested | Disk braking and angular momentum, paired angular travel, fixed-pivot top with steady precession. No general wobble or fall model. |
| M6 oscillators | Tested | Nonlinear pendulum, damped spring, observed period and decay, windowed multi-peak frequency estimates. |
| M6 stability | Tested | Two-block static stack, combined center and sliding and tipping limits. No structural safety assessment. |
| M6 modules and replay | Tested | Nine registered mechanics experiments, diagrams, model-specific inputs, replay, CSV and track analysis. |
| M6 fluids | Partial | Constant-area tank, changing jet range, float-based level and net discharge, one-droplet free flight. No general fluid or splash solver. |
| M7 data and fitting | Tested | Opt-in eligibility audit, vessel cohorts, chronological split, offline regularized corrections, validation selection, model versions and saved study snapshots. |
| M7 evaluation | Tested | Test-only losses and hit rates, uniform, frequency and starting-face comparisons, reliability, Wilson intervals, confusion, label shift and group slices. |
| M7 future trials | Tested | Optional locked comparison, model selection and return to original, compatibility checks, immutable paired scores and CSV. Synthetic fixtures only. |
| M7 reproducibility | Tested | Study JSON and CSV, independent Python refit and agreement with all fitted study rows. No provenance authentication. |
| M7 import and diagnostics | Tested | Refit before saving, isolated study copies, face residuals and test trends, self-reported lighting and tracking proxies. |
| M7 extensions | Planned | Hardware strata, independent datasets, neural methods and automated field validation |
| M7 horizon evaluation | Tested | Shared matched origins, no future positions in fits, movement and stationary comparisons, timing tolerance, per-delay errors and pixel/scale distinction |
| M8 digital twins | Tested | Up to six solids, exact sizes, mass, orthographic views, isolated free fall, saved templates, nested groups, atomic shifts and quarter turns. No group dynamics or reconstruction. |
| M8 preview overlays | Partial | Per-layer controls, two-point reference, velocity, ghosts, four-corner perspective grid, clipped footprints, mass center and surface lengths tested with synthetic cameras. No world anchors, ARCore or depth. |
| M8 research assistant | Partial | English local retrieval, structured findings, launch and Mechanics what-if commands, comparison and interactive sweeps for all nine models. No open-ended language model or external service. |
| Metric camera calibration | Experimental | Printable A4 kit, guided 12–20 views, intrinsics, distortion, two held-out checks, profile saving and reuse gate. No physical calibration benchmark. |
| Spatial motion and closed container | Experimental | SI transforms, measured mount offset, six-axis wall velocity, angular interpolation, seeded draws, source-checked lock, manual outcome and scores. Synthetic verification only. |
| Visible pip assistance | Experimental | Contrast, perspective and grid checks on generated views, separate post-lock scan, required user direction and correction. No field benchmark or autonomous orientation. |
| Spatial prediction | Experimental | Start-relative trajectory, initial and systematic parameter draws, resolution comparison, accounting, manual before-reveal acknowledgement and scoring. No live inference or measured predictive advantage. |
| Natural lid texture | Experimental | Manual rectangle registration, pyramidal optical flow, reverse test, robust homography, retained feature support, planar pose and texture comparison. No automatic recovery on loss. |
| Long 3D recordings | Partial | Duration choices, actual analyzed frame rate, bounded numeric recovery log, interrupted draft and segmented reads. Synthetic 60 s file test. Device throughput remains open. |
| Rigid lid tracking | Experimental | Single or paired markers, optional table transform, movement and ambiguity checks, position, quaternion attitude, rates and conditional noise sensitivity. Markerless 3D and physical validation pending. |
| Camera study review | Tested on synthetic inputs | Raw and filtered display, gaps, time plot, ruler comparison, schema 10 Journal, numeric CSV and encrypted round trip. Independent offline endpoint comparisons. No raw video. |
| Motion-guided tracking | Experimental | Opt-in one-point projection, reverse check and patch quality. No calibrated accuracy or device throughput claim. |
| Extended dice lab | Partial | Observed stop gate, longer paths, 256 draws, optional friction range, failure accounting, intervals, top-two coverage and paired replay. Physical validation outstanding. |
| M9 accessibility and performance | Partial | Headings, grouped metric labels, spoken slider values, dark and light views, 130% text, landscape. Indexed 1,500-row journal benchmark and cached twin edges. Physical TalkBack and thermal testing pending. |
| M9 migration and favorites | Tested | Room v1 → v2 → v3, archived schemas, ids, creation order, old record bytes, reopen and favorites. |
| M9 interrupted capture | Partial | Opt-in single local position draft. No continuous media recovery or cross-device restore. |
| M9 package checks | Tested | Unsigned release APK and AAB assembled. Both APK manifests, alignment, debug flags and debug signature checked. Lint passed with dependency notices. |
| M9 privacy and security | Partial | Local storage, redacted JSON/CSV and password-protected PAIX export, Android recovery to JSON, package checks and source scanning. Independent audit, license review and production signing pending. |
| Journal interoperability | Partial | JSON and track CSV via the Android Downloads provider on the emulator. Learning study, mechanics, collision, dice and possible-path CSV via local files. Images excluded. General picker UI, other providers and full backup restoration pending |
| Field analysis | Partial | Offline checker with chronological session groups, failed attempts, original and frozen references. Whole-session bootstrap and coverage curves tested synthetically. Real observations pending. |
| Architecture and documentation | Implemented | Architecture, schema, device guides, tests, model boundaries, roadmap, handoff and Git history |

Remaining master-spec items are planned unless explicitly marked above. See TESTING.md for checks and KNOWN_LIMITATIONS.md for the release boundary.
