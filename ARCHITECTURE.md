# Architecture

PhysicsAI is a Kotlin Android application. Keep the numerical and tracking code independent of Android. The two Gradle modules share a single direction of dependency.

## Core

`:core` is Kotlin/JVM 17. Tracker searches a borrowed Y plane for a user-selected pattern. Motion turns timestamped preview points into either Forecast or Withheld. Calibration measures a fixed planar reference. Launch evaluates an analytical projectile at any valid time. Record, Shot, Track and SavedForecast form the serialization boundary. No core code opens files, controls devices, calls a network or assumes a sensor exists.

Measurement computes interval summaries, local fits and retrospective comparisons. DiskLab generates immutable trial frames from two to six uniform disks in a rectangular arena. It checks for cancellation each output step and limits event storage. The original two-disk solver and the extended model share pair resolution. Configuration checks enforce the original settings for legacy replays. Use separately versioned models for additional geometries.

## Android

`:app` owns the manifest, lifecycle, dependencies and Material 3 screens under `org.physicsai.lab`.

- LabApp creates Room and DataStore once per process. LabModel exposes state flows and performs persistence and export work off the UI thread. Small constructor-based dependencies suffice here.
- MainActivity contains the responsive navigation, state restoration and theme. The ui package implements Home, Live, Lab, Journal and Setup. Camera access is opt-in. Simulation, field notes and review work without it.
- device.Hardware reports system features and available sensors. Setup registers the phone accelerometer only while resumed. device.CameraAnalysis uses a single analysis executor, a fixed template, bounded recording and a StateFlow for the UI. The CameraX controller is lifecycle-bound and camera frames are closed in finally. Optional preview snapshots sample the Y plane using the inverse preview transform. They carry the exact index of the observed position and never retain an ImageProxy.
- data.Store provides a Room DAO, summary projection and DataStore preferences. The list excludes large payloads. A saved session is one atomic insert. UI observes DB invalidations. Export uses the Android system document picker.
- Tests belong in core/src/test or app/src/androidTest. Preserve app/schemas and supply explicit Room migrations and fixture tests on schema changes.

## Coordinate contract

Preview pixels have origin at upper left, positive right and down. CameraX supplies a [sensor-to-view matrix](https://developer.android.com/reference/androidx/camera/core/ImageAnalysis#COORDINATE_SYSTEM_VIEW_REFERENCED) and a [sensor-to-buffer matrix](https://developer.android.com/reference/androidx/camera/core/ImageInfo#getSensorToBufferTransformMatrix()). Compose view coordinates map through the inverse of the combined buffer-to-view transform to select a camera patch. Matches return to preview pixels. Stop on geometry change. Camera timestamps are monotonic within a track. Do not fuse unrelated clocks. Simulation uses SI units, positive height upwards.

On supported hardware the Live screen can opt into PhoneMotion. It checks the active Camera2 timestamp source, uses SensorSync to pair nearby samples and unregisters on pause or track completion. The 64-element synchronized buffer is shared by sensor delivery and frame analysis. The forecast ignores phone readings.

LabModel retains a pending track across activity recreation. CameraAnalysis delivers it once on manual stop, loss or interruption. Automatic insertion is opt-in. MotionReview reconstructs estimates off the UI thread, separate from the original saved forecast. PreparedTrial cancels outdated simulation work on parameter changes. Replay uses stored inputs and only recomputes a compatible model version.

Record.encodeForStorage is reserved for the private Room row. The public encoder removes the local frame list. Sampling is capped at 31 images of at most 128 × 128 pixels with at least 500 ms between captures. The frame inspector decodes just the selected grayscale image on a background dispatcher. Save-on-stop and visual recording have independent opt-ins.

## Occlusion analysis

GapExperiments prepares a synthetic or recorded prefix and separates the return point. The pure Kotlin Occlusion.predict function accepts only GapInput. Each ensemble contains 200, 400 or 800 particles over at most 30 propagation steps. Only Occlusion.update takes a candidate observation. GapRun performs these calculations in cancellable coroutines on Dispatchers.Default and keeps the original cloud independent of whether the return is shown. GapStudy stores replay inputs and a summary. CSV regeneration runs off the main thread.

CameraAnalysis can use a separate opt-in search on a lost target. Tracker.candidate reuses the original template near four deterministic projected points. The search keeps at most one pending match between frames. No cloud computation runs on the camera executor. An accepted pair produces a separate unverified observation and ends recording with the original forecast withheld. On interruption, timeout or invalid geometry, discard the pending candidate.

## Learning lab

Journal opens an activity-scoped LearningSession. The screen initiates no training from lifecycle events. Load recorded trials requests a single Room snapshot of up to 500 Dice rows. TrainingPool removes unsuitable rows before the selected cohort is split. The session discards the in-memory dataset on exit and keeps it during a configuration change. LearningStudy.fit runs in a cancellable background coroutine. The label-free TrialFeatures type is the entire predictor input. Scores and reliability bins are computed in Evaluation.

The Dice preview optionally reads a recorded study on demand. TrialComparison recomputes the six shares from frozen weights. The Room lock transaction rechecks the selected study and cup track against the preview before inserting the original and second forecast together. The reveal changes only the outcome and time. Later scores compare matched observations by version. There is no global active model.

Saving explicitly writes a new immutable study in Record schema 9 without changing the Room table. It contains ordered derived inputs, user labels, audit counts and the selected coefficient vector. Study replay evaluates the stored vector and test rows without fitting again. The separate synthetic exercise never contributes to the recorded-trial pool. All previous journal schemas remain readable.

## Mechanics modules

The registry Mechanism maps bounded Dial controls to nine versioned mechanics/1 solvers. MechanicsSetup validates complete inputs, dispatches to the selected model and provides deterministic replay. Numerical oscillators and closed-form contact, slide, rotor and stability models are independent of Compose. The UI renders the same MechanicsResult frames in the diagram and timeline. The Journal stores input parameters, recalculates on a background dispatcher and exports the matching CSV trace. A new experiment needs controls, validation, solver, diagram, units, replay and numerical tests. The Tank and Top modules use dedicated trace columns. Guided float measurements, rolling checks and spectral scans share TrackAnalysis with the flight, turn and cycle fits.

TrackAnalysis uses selected timestamps from the existing interval tool. The optional calculations are retrospective. They neither change the original observations nor enter the prediction or scoring pipeline.

## Dice trials

Live can track two patches independently on the same Y plane. A second marker is optional. Calibration, fixed geometry, timestamp continuity, spacing and angular gates protect the paired path. The app never fills a missing mark with a predicted one. The paired track is separate from the search-after-loss workflow. Only the derived pose path, scale and match summaries pass to the dice simulator.

The core package separates calibrated CupPath preparation, DiePose validation, the Cube contact integrator, DiceSimulation ensemble sampling, DiceTrial locking and DiceStats scoring. The engine accepts only numeric model inputs. A later outcome is never passed to the simulator. The Android editor runs on the UI thread and performs simulation on Dispatchers.Default with cancellation checks every 12 steps. The lab's saveable state survives a trip to Live. The stored payload is the authority after locking.

The Room schema is v2. Experiments.lockDice checks source compatibility and duplicate retained tracks inside a transaction before insertion. revealDice reads a pending lock, validates the reported face and time, and uses a conditional update on both id and the previous payload. A race cannot replace the first saved outcome. Access the recent score projection only while the dice screen is active. This design provides application-level ordering. It cannot verify physical reveal time or prevent deletion or out-of-app database modification.

DiceComparison reconstructs earlier face counts on demand from at most 100 retained rows. Both database order and reveal times must precede the target. These summaries never feed the simulation or change the stored trial. No new historical data is persisted or included in a single-trial export.

## Research assistant

ResearchButton creates a transient panel for one structured record. Record.researchBrief computes a restricted numerical summary on a background dispatcher. The ResearchProvider interface receives only that brief, the current question and optional scenario. OfflineResearch uses a local nearest-neighbor question classifier and typed responses. Explicit unit-bearing projectile commands call Launch. The original experiment remains unchanged. Adding a network provider would need separate privacy controls and an explicit review.

## Scenes and camera layers

TwinScene holds one to six bounded TwinBody values. Solid geometry, material density assumptions, centroid math, orthographic projection and the calibrated plane mapping live in core. TwinEditor edits a saveable draft, TwinView renders wireframes and CameraOverlays draws plan outlines with fixed preview coordinates. A calibration change rebuilds overlay state. Scene import shares bounded UTF-8 parsing with study import but decodes only typed geometry. Saved templates use Journal and no Room table changes.

HorizonStudy extends track review with a matched rolling-origin comparison. It fits historical prefixes on a background dispatcher and never writes results back as live forecasts.

## Extensions

Register only reviewed, compiled code. Give a new model a stable ID and version, a typed input and either a result or an explicit abstention with a reason. Add analytical and failure tests first. Introduce a versioned payload and backward reader before changing saved data. Add a UI only after it works end to end. Keep future sync, fusion, inference, ML, AI provider and AR adapters separate from observation and storage. A tracker upgrade must define its coordinate frame and loss policy. A provider must not receive data without explicit consent.

The Gradle scripts pin the Kotlin, AndroidX, serialization and OpenCV dependencies. JUnit 4 is test-only. The camera tools use the OpenCV 4.12.0 Android package. The Apache 2.0 license is bundled in [the Android resources](app/src/main/res/raw/opencv_license.txt) and accessible through Setup. Review transitive notices and device compatibility before production distribution.

## Surface view and assistant calculations

A separate SurfaceTool owns four preview corners and two measurement taps. PlaneMap computes the homography and clips each twin footprint segment in plane coordinates. Grid, outlines and projected mass center are cached by Compose state. Surface taps never reach CameraAnalysis. A stalled feed, pause, lens or viewport change clears registration. Stay in surface mode after a stall so remarking the corners cannot start a recording.

The assistant indexes the local question examples once. MechanicsQuestions validates a single input and runs MechanicsSetup.simulate on a worker thread. Sweeps retain scalar readings from at most eleven simulations, with missing outputs keyed by name and unit. Branch transforms in TwinScene are independent of the isolated body drop.

## Persistence and rendering changes in 0.8.0

LabDatabase.open registers a non-destructive migration from the original schema. Favorites update one column. The list query remains chronological and skips payloads. Ignore identical Room result lists before decoding recent dice trials. Saved input semantics and the order used for study comparisons are unchanged. The twin viewer computes wireframe edges once per scene. During vertical drop playback the projected height offset is linear in the cosine of elevation, so only the falling object's projected offset and the mass center change.

## 0.11.0 measured container workflow

- Home opens GuidedMotion in Live. Equipment collects dimensions, transforms, starting pose, uncertainty and numerical options. Named profiles use local DataStore. The optional visible pip dialog acquires its own preview and disposes it before the tracking controller opens. The outcome scanner exists only inside a locked spatial trial without a result.
- PoseAnalysis owns each optical-flow session on its serial executor. Frozen images are temporary. TextureTracker estimates natural feature correspondences and passes metric points to the same calibrated IPPE path used by printed targets. Loss requires reselection. The optional CaptureLog writes numeric records to a bounded private stream. After an interrupted session the last readable prefix is for review only.
- SpatialMotion produces SI physical states and a start-relative trajectory from accepted raw observations. SpatialDice creates reproducible particles and advances each to successive observed times. The accumulator can advance from a new waypoint. The current product first validates a complete stopped recording. Its extra settling interval is explicit. No live hidden-face readout is offered.
- Cube shares orientation integration, mass-normalized contact impulses and die numbering across the legacy and spatial solvers. The original advancement path stays separate. The spatial path tests all vertices in container coordinates and applies collision impulses in the inertial world.
- Journal and Home use SpatialPanel. A preview can be cancelled, recomputed or paired with a different integration rate. DAO transactions re-read the immutable source, check prior locks and update the same JSON payload and category atomically. Reveal is a second guarded update. Long column reads are split into SQLite text substrings below the Android cursor window. The Room tables are unchanged.

## 0.10.0 camera path

- Live switches explicitly between independent planar and 3D camera sessions. PoseCamera binds the rear lens, observes zoom and releases the controller on disposal. PoseAnalysis serializes commands and native work on the CameraX analysis executor. The analyzer borrows the direct Y buffer with its real stride, closes every frame, and maps native points through the sensor into the preview only for drawing.
- CalibrationKit creates a vector PDF on demand. Optics fits the board, tests held-out views and rechecks loaded profiles. LidDetector groups unique IDs, estimates both IPPE branches and sends candidates to the core. Geometry changes clear calibration. Pause and frame loss end a recording or withhold observations.
- CameraProfile, RigidPose, CupCapture, PoseSensitivity and PoseCsv are JVM-only. Live limits display updates independently of analyzed frames. LabModel keeps a stopped track in memory until save or discard. Review and CSV recompute the same windowed rates from camera timestamps. Camera studies share Room v3, Journal and protected export with earlier entries. There is no route from a 3D capture to a dice lock.

## 0.9.0 changes

Home directs the user to observation, dice prediction, a new experiment note, learning analysis and the journal. The full Lab still owns saved per-tool state. PointTracker separates timestamp-aware matching from CameraX. GuidedTracker retains a bounded local crop and checks a reverse match. PatchQuality stores only scalar statistics. CameraAnalysis posts optional draft snapshots to LabModel. A coroutine mutex orders Room writes, final save and discard. Recovery is isolated from experiment history.

DiceObservation records acquisition provenance separately from CupPath so existing duplicate comparisons still use the original path identity. Store verifies new provenance against the source. DiceSensitivity accepts the frozen forecast only. Its results live on the review screen and cannot overwrite a trial. ProtectedFiles works through picker URIs and dispatchers. ProtectedExport only wraps the public, redacted JSON representation. See [the audit](AUDIT_FINDINGS.md).
