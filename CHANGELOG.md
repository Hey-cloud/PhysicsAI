# Change log

## 0.11.0 debug

- Connected calibrated motion to a separate six-axis closed-container solver with an equipment wizard, time and observation gates, cancelable ensembles, source-checked locking and manual reveal.
- Added optional visible face suggestions for manual confirmation, a separate post-lock scanner and paired numerical step comparisons.
- Added experimental markerless tracking for an individually measured textured rectangle, four recording durations, optional stillness stop, in-app motion recovery and long-record support.
- Retained previous planar simulation and learning categories. Introduced schema 11 for extended camera studies.

## 0.10.0 debug — 2026-12-17

- Added an A4 checkerboard and target PDF, rear-camera calibration wizard, two held-out checks, named profiles and a fresh board recheck on reuse.
- Added experimental single or paired ArUco lid tracking, a fixed table reference, candidate rejection, 3D translation, quaternion rotation, timestamp-aware rates and conditional image-noise sensitivity.
- Added timeline review, a ruler comparison, versioned schema 10 camera records and per-frame CSV export. Planar experiments retain their previous schema and calculation paths.
- Added the OpenCV Android dependency, offline license screen, synthetic camera and UI tests and a native package check.

## 0.9.0 debug — 2026-12-17

- Launch observation, dice, notes, analysis or the library from Home. Keep the original tools and navigation.
- Add opt-in motion-guided point tracking, reverse checks and luminance diagnostics.
- Extend eligible planar tracks to the Live limit. Add a full stop-span check, 256 trajectories, experimental friction ranges, power guidance, progress and complete trajectory accounting.
- Keep model, camera and calibration provenance in new locks. Add uncertainty ranges, top-two coverage and paired sensitivity replay.
- Add the offline field checker and protocol for separate training and test sessions.
- Migrate to Room v3 and record schema 9. Support opt-in position recovery and authenticated single-entry export without images.
- Document scientific limits, release checks and unverified areas in the [audit](AUDIT_FINDINGS.md).

## 0.8.0 debug — 2026-12-17

- Project a grid, saved scene and mass center onto a stationary rectangle. Estimate distances within its corners.
- Link and transform groups of digital twins. Preserve links in schema 8 scene files.
- Change inputs for all nine Mechanics models in the offline assistant. Compare simulations and inspect parameter sweeps.
- Upgrade the journal to Room v2, index common queries and filter favorites. Cache twin geometry and group related screen-reader values.
- Remove the unused debug test activity. Check both packaged manifests and build unsigned release artifacts.

## 0.7.1 debug — 2026-12-17

- Added exact millimetre and gram entry for digital twins with range checks and cancellation. Updated scene counts to show which object is selected.

## 0.7.0 debug — 2026-12-17

- Added a bounded JSON study importer with explicit local refitting, separate imported copies, lighting and tracking breakdowns, chronological charts and per-face bias checks.
- Added retrospective motion comparisons on matched samples at 100, 250 and 500 ms.
- Added digital twin editing, calculated volumes, mass centers and drop playback, scene import and export, and calibrated fixed-plane camera overlays.
- Added an offline experiment assistant with local question matching, evidence summaries and typed what-if launch commands.

## 0.6.0 debug — 2026-12-17

- Added draining tank and steady top simulations. Extended recorded intervals with net flow, wheel slip checks, frequency spectra and conditional flight return estimates.
- Added an on-device Learning lab with explicit dataset review, vessel groups, a separate synthetic exercise, training, validation, chronological test reports and saved study exports.
- Added an optional second forecast for new cup recordings. Select an earlier study or keep the original simulation. Schema 6 stores both predictions when selected and still reads schemas 1–5.
- Included a local Python program to reproduce training from study JSON and check exported predictions and scores against CSV.

## 0.5.0 debug — 2026-12-17

- Added optional two-marker lid tracking, recorded rotation, a moving cup bottom and separate base coefficients. Closed-cup practice also supports vertical shaking. Schema 5 keeps earlier locks readable.
- Added seven Mechanics experiments with diagrams, timelines, numerical readings, saved setups and CSV replay. Recorded intervals can estimate free-flight velocity, cycle frequency and decay or paired planar turn.

## 0.4.1 debug — 2026-12-17

- Added a comparison of recorded cup forecasts with earlier face frequencies and the original upward face. Only outcomes available before each lock count toward its frequency reference.
- Lab tabs and die setup options now wrap onto another line on narrow displays and with large text. Existing locks and exports use the same format.

## 0.4.0 debug — 2026-12-17

- Extended hidden motion with sequential particle updates after each revealed return, a rejection stop, and an independent planar angle tool with whole-turn alternatives.
- Added a single-die lab with generated or measured translation of a square or cylindrical cover, a 3D rigid cube solver, adjustable physical and numerical inputs, trajectory history, conditional face shares and explicit abstention.
- Added persistent locks and one-time outcome entry, recorded-track scores, fair-die comparison, practice exclusion, JSON and CSV export. Returning from Live restores the lab setup. The app needs no new permissions.

## 0.3.0 debug — 2026-12-17

- Extended the collision lab to two through six disks with placement, contact presets, resolution settings, a push and torque, velocity arrows, simultaneous comparison and two new experiments. Kept legacy trial replay and extended CSV to carry each disk.
- Introduced a hidden-motion lab, recorded-track analysis, conservative camera return search and a seeded particle filter. Added candidate rejection, replayable saved analyses, pre-return CSV and synthetic tests. The app requests no additional permissions.

## 0.2.0 debug — 2026-12-17

- Added planar ruler and angle measurements, optional sensitivity bounds, interval and curve analysis, retrospective forecast checks, phone gyro pairing and timestamped position playback.
- Preserved interrupted tracks in memory with discard confirmation and opt-in save on stop. Added v2 record payloads with legacy v1 reads and a dedicated emulator test launcher.
- Built a two-disk collision lab with deterministic seeding, adjustable contact physics, spin, playback, inspection, pinned comparison, journal replay and simulation CSV.
- Added optional small grayscale snapshots for local replay, fixed backward stepping between captures and verified JSON and CSV exclude images. Numerical recording stays the default.
- Verified the debug signature and a physical Pixel launch with camera permission off. Automated device tests ran on a separate virtual device.

## 0.1.0 debug — 2026-12-17

- Preserved the original master specification and added repository engineering instructions.
- Set up the Gradle wrapper, independent Kotlin core, Android app, private Room database, preferences and test infrastructure.
- Added responsive Compose navigation, themes, hardware reporting, camera permission handling and local tracking with explicit loss and abstention.
- Added a 250 ms velocity forecast, two-point scale, optional accelerometer pairing, bounded coordinate capture and sample review.
- Added an analytical projectile simulator with interactive parameters and replay, local notes, journal search, deletion and export.
- Corrected a startup failure detected on the emulator and added feedback for invalid camera timestamps. Added synthetic image, timing, physics and Android regression tests.
