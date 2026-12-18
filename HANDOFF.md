# PhysicsAI handoff

Read AGENTS.md and MASTER_SPEC.md first. The specification is the user's original attachment, checked in verbatim with SHA-256 4EB1C5D3D8B44DA62E299252CD01E8E2DAD52387BEBD159F3B8B0C630728A9F4. The working directory is C:\PhysicsAi. The GitHub origin is public. Follow [the Git workflow](GITHUB_WORKFLOW.md). Push only with authorization and never mirror the repository. The original pre-publication history is retained under a private local backup reference.

## 0.11.0 spatial work

Start with SpatialMotion, SpatialDice, Cube.spatial, TextureTracker, PoseAnalysis and SpatialLab. The Home 3D workflow and Journal prediction panel share one source-checked lock transaction. Re-run SpatialTest, PoseCameraTest, SpatialLabTest and both planar suites after changes. Keep recovered observations ineligible. Avoid re-establishing identity after texture loss without user selection. The level, inverted cover remains a separate solver.

## Camera and lid work

See [the camera guide](CAMERA_GUIDE.md), [source audit](AUDIT_FINDINGS.md) and [validation notes](SCIENTIFIC_VALIDATION.md). Preserve schema 9 for previous experiment types. Schema 10 stores CameraStudy. Keep the 3D measurements separate from the planar dice solver. Regenerate both pages from Setup and rerun OpticsTest, PoseCameraTest, PoseUiTest and PoseTest whenever changing geometry. Verify physical ruler and angle errors with independent observations, time alignment and false-lock measurements before promoting any pose model. Never commit device-specific profiles or recordings.

## 0.9.0 development

Use [the field protocol](FIELD_PROTOCOL.md) for future prospective work. Preserve cube-motion/2 seed order and cup track equality for duplicate lock protection. The optional cube-motion/3 material draw uses a separate stream. Never use retrospective sensitivity runs as prospective forecasts.

Start with [the audit and verification gates](AUDIT_FINDINGS.md). Keep password-protected files outside version control. PAIX authenticates an image-free public record. Recovered files are untrusted and are never automatically inserted in Room.

## Starting point

PhysicsAI 0.10.0 debug passed 149 JVM, 53 Android and 11 Python tests. The verified installer is `C:\PhysicsAi\artifacts\PhysicsAI-0.10.0-debug.apk`. The Pixel received an in-place update and its installed checksum matched. The check covered installation and launch only. Do not use personal phones for automation. Run tools/test-emulator.bat with the dedicated AVD. Future builds update the Gradle output only. Monitor the intermittent Compose issue documented in TESTING.md.

- See DEVELOPMENT_STATUS.md for the feature matrix, TESTING.md for verification, KNOWN_LIMITATIONS.md for open risks and ROADMAP.md for scope. Do not describe planned destinations as implemented.
- Project tools are untracked in .tools. Use physicsai.bat from PowerShell. Avoid the global Java 8 runtime. The local JDK 17, API 35, Gradle cache and PhysicsAI30 AVD are ready. The accepted Android SDK terms covered the standard packages used here. No new account, developer key or system configuration is needed to rebuild on this PC.
- The launcher is org.physicsai.lab/.MainActivity, min API 26. Build output is app/build/outputs/apk/debug/app-debug.apk. The debug key is private to this environment. See BUILD_INSTRUCTIONS.md for emulator, installation and Windows lock recovery. Never commit .tools, credentials or APKs.
- Core tests and the Python fixture require no camera. The Android tests use a disposable virtual device and synthetic records. Prefer --no-daemon for lint on Windows to release generated JAR handles. The Android suite expects the PhysicsAI30 AVD at emulator-5562.
- In the app, Live manages consent, preview, scale and selection. CameraAnalysis owns the serial analyzer state. SensorSync only pairs compatible phone times. The journal stores Record JSON in Room v3. Include local frames defaults to off. Only Room may call encodeForStorage. Keep pixels out of public exports and logs. Unknown clocks and tracking loss must continue to abstain.

Use LabDatabase.open for disk databases. Keep the exported Room v1, v2 and v3 schemas available to MigrationTest. The local-only favorite flag must not reorder chronological studies. Run tools/check-packages.ps1 after assembling debug and release variants. The release APK and bundle are unsigned.

## Next engineering work

1. Field-test on a real phone with permission. Confirm matrix alignment, fixed-plane scale and error bounds, speed against independent ground truth, clock source and synchronization skew. The AVD cannot establish physical accuracy.
2. Live keeps interrupted tracks in LabModel until save or confirmed discard. Save on stop, draft checkpoints, image capture and short-gap return search are independent opt-ins. Field-test interruption, full storage and the system picker. Android Downloads content URIs and local files have automated coverage.
3. Disk-impulse/2 supports two to six disks. Retain legacy restrictions for disk-impulse/1. New data uses record schema 9 and the Room database is at version 3. Never put image data or phone readings in gap studies or dice trials.
4. The extended hidden lab uses schema 4 for optional, revealed follow-up coordinates. GapInput contains only the visible prefix. Never allow later coordinates to affect a prior calculation. Preserve planar-returns/1 ordering, rejection stops and the distinction between conditional sample spread and confidence. Test field identity before considering automatic tracking continuation.
5. New dice locks use cube-motion/2, with cube-slide/1 retained for older records. Track.marks is optional and synchronized to the center. Keep paired tracking separate from return search. Never infer depth from two marks. Validate with independently measured real outcomes before reporting accuracy. Keep practice out of measured scores. Preserve the transaction checks on source, unique lock and one outcome. Retain both ID order and strict reveal-time checks in DiceComparison.

6. Mechanics stores typed setup data in the schema 5 mechanics field and recomputes versioned results. Preserve units and solver behavior across updates. TrackAnalysis is retrospective. Keep estimates separate from camera forecasts and ensure changes to interval endpoints invalidate the result. Extend checks on sampling aliasing, friction assumptions and real apparatus. The nine models include a steady top and open tank. Treat the wheel, float and spectral gates as heuristics pending independent measurements.

7. Schema 6 adds LearningStudy for explicit snapshots. Only explicit actions can review a dataset or train. Preserve the chronological split, no-train-on-test invariant and strict example isolation. Saved studies retain their own derived rows. Do not claim physical accuracy from a synthetic run. Use TrialComparison only for eligible recordings started after study save time. Room checks both sources at lock. Keep optional scores paired and per version. Schema 7 adds conditions outside the model and a separate imported flag. Imported fits need user-initiated verification and a fresh local save time. Keep examples out of future forecast selection.

8. Schema 8 adds backward-only parent indices to TwinScene. Keep branch shifts and quarter turns atomic. Preserve v7 scene import. SurfaceTool and PlaneMap are independent of Calibration. Never apply the angled view to tracker velocities. Clear manual registration on interruption.
9. ResearchProvider receives a ResearchBrief with numerical context. Do not pass Record, arbitrary notes or pixels into provider code. LocalQuestions matches short topics. Keep all numerical what-if answers in validated solvers. Next work includes paraphrase evaluation, supported language choices and a separate consent design before any optional remote backend.
10. HorizonStudy must continue to use common prefix fits, real later sample times, an explicit comparison to holding still and clear retrospective labeling.

Include an executable test with every new feature and update the matrix and documentation. The user's priority is functioning software and scientifically defensible results.

For tracking comparisons, repeat the same timestamped sequence against both PointTracker implementations. Legacy stays the default. Change neither the stored tracker ID nor the experiment's tracking method mid-track.

Room v3 adds one opt-in draft slot. Keep camera checkpoint and save/discard writes ordered. Only the recovery payload may be reduced. Never silently remove opt-in frames or phone readings from the completed experiment. Recovered drafts must remain ineligible for dice locking.
