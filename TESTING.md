# Test and verification guide

## 0.11.0 spatial verification

Final verification passed all 156 JVM tests, all 60 Android tests on PhysicsAI30 in 146.377 seconds, seven Python field tests and four Python pose tests. The synthetic motion, desktop study refit, field protocol and exported pose checks passed. The original app and instrumentation APKs, fresh debug and instrumentation APKs, unsigned release APK and release bundle built. Debug and release lint each found zero errors, ten dependency notices and one suggestion to use the KTX bitmap factory. Android package and archive checks, native libraries, v2 signature and comparison with 0.10.0 passed. No permission changes. The 156,667,595-byte debug installer (version code 13) has SHA-256 `41913C178933C2B5A84DFB0C35F70072D141DD55471945670183C91F50DD92EC`.

PipTest passed all six synthetic faces at both polarities with two projected shapes and contrast levels, plus empty, incorrect and low-contrast examples. The first UI scanner run attempted to scroll a fixed dialog action. Corrected the test to check visibility and tap it directly. The full suite included scanner opening, profile storage and deletion, paired integration, rejecting duplicate locks, separation of revealed-face controls and one-time scoring. The setup was inspected in portrait and landscape with light and dark themes and 130% text. Screen-reader, physical target, real dice, long camera throughput, arbitrary lighting and battery tests are still open.

Baseline 3504206 built successfully and passed the 53-case emulator suite. The initial spatial tests found a lateral drift of approximately 3.4 mm in a symmetric fall onto the side of a stationary rotated box. Handling a stationary horizontal four-corner impact with a single resultant normal impulse removed this drift. The test retains the 2 mm lateral tolerance. The prior level solver remains a resting-height and face regression reference. The JVM suite passed 155 tests including free fall, mount derivatives, quaternion interpolation, containment, failure accounting, seeded replay and rejection of missing motion.

The first interrupted-log Android check exposed missing serialization code for the header. Enabled Kotlin serialization in the app module. All ten focused cases then passed, including 2,001 synthetic frames spanning 60 s through the recovery file and Room, a truncated final line, the Home setup, prediction lock and one outcome, a tilted textured plane moving 9 mm followed by complete loss, low texture rejection and the original camera flows. Throughput on a physical camera is unknown.

## 0.10.0 camera regression checks on 2026-12-17

Final results were 149 JVM tests with no failures or skips, 53 Android instrumentation tests on PhysicsAI30 in 140.916 seconds, seven Python field tests and four Python pose tests. The desktop analysis, independent study refit, field attempt checker and synthetic motion CSV comparison passed. The camera layout test rotated the emulator with the wizard active and checked the preview and capture bounds. No automated test used a personal phone. Manual emulator checks covered portrait and landscape, light theme, dark theme and 130% text. The fixed landscape screen showed the title and capture button clear of the preview. Screen reader testing and physical camera qualification remain open.

The final debug installer, version 12 / 0.10.0, is 156,394,413 bytes with SHA-256 `762D924B2D03685318BE903E20A41CCEFF3A377EFD37D843C70F2EE737B68A1B`. The Android build also produced the instrumentation APK, unsigned release APK and release bundle. Debug and release lint each reported zero errors and ten dependency notices. The package check, v2 signature and comparison with 0.9.0 passed. OpenCV and the C++ runtime increase installer size. Gradle packaged their unstripped binaries. Both APKs and the AAB each contained 24 native libraries, with the 64-bit load segments aligned for 16 KiB. Runtime behavior on a 16 KiB device remains unverified.

The Pixel received an in-place update followed by the corrected layout build. Android briefly reported the system package update overlay. Verification found a resumed MainActivity, unchanged first installation time, preserved camera grant and the final installed APK hash above. The Pixel was used only for upgrade and launch. No physical camera or field trial was performed.

The initial 0.9.0 baseline built and passed 142 JVM tests. One of 44 emulator checks timed out waiting for Scene objects in CameraTest.angledSurfaceKeepsTapsOutOfTracking. Both CameraTest cases passed on immediate rerun. The new work initially exposed a Kotlin cross-module smart cast error. Using a nullable reference access resolved it. The first complete 52-case suite passed. A separate manual landscape check at large text exposed an oversized preview covering the title. The 3D screen now places the controls beside the preview on wide screens. The original planar preview also respects its aspect ratio. A landscape regression test checks geometry on rotation.

The JVM suite covers camera validity, rejected geometry, coordinate transforms, analytical image-noise sensitivity, unequal camera times, angular wrapping, losses, raw and filtered CSV and encrypted recovery for a 240-frame paired-marker and table record. The Android tests exercise OpenCV on the emulator, including the PDF rasterized through Android, 48 detected checkerboard corners, IDs 0–3, synthetic radial distortion, bad fits, perspective-warped targets, padded Y rows, pause, bad times, altered zoom, moving table reference, wizard navigation, ruler comparison and Room review. The 12-image synthetic camera test supplies pixels only, fits both focal lengths within 15 px of 800 px, checks the held-out RMS below 0.8 px, and requires position error below 8 mm and roll error below 0.06 rad for the specified target. These are synthetic regression tolerances. Physical errors remain unmeasured.

Reproduce the four offline pose checks and the independent CSV calculation after running `:core:test`.

```powershell
python examples/test_pose.py
python examples/check_pose.py core/build/reports/example/synthetic-pose.csv 1 9 --mm 24 --degrees 4.583662361046586
```

The generated Kotlin fixture has nine samples with one rejected frame. The checker recovered 24 mm and a shortest rotation of 0.08 radians, about 4.584 degrees. See [the field steps](CAMERA_GUIDE.md) for a measured trial.

## 0.9.0 verification on 2026-12-17

The wrapper built the debug app and instrumentation APK, unsigned release APK and release bundle. Debug and release lint each found zero errors and ten dependency notices. Package checks, APK v2 signature, existing signer comparison, camera-only dangerous permission and version 11 / 0.9.0 checks passed. The 14,608,262-byte debug installer has SHA-256 `D071AD2D08F86493F7FE14669F38DDAABE97B0A480D029786546F3F101D67A5A`. The Pixel update succeeded in place. The first activity request met the Android update overlay. The subsequent check found a resumed MainActivity, matching installed bytes and unchanged camera grant. No tests or field measurements ran on the Pixel.

The core suite passed 142 tests. All 44 instrumentation cases passed on PhysicsAI30. The standard Python track and study refit checks passed. Seven Python field tests cover leakage, failed and missing observations, chronology, abstention, coverage, independent resampling units and tie behavior. The schema 9 Kotlin field fixture passed the desktop checker with one scored and one lost test attempt. These results use synthetic inputs only.

A pre-release instrumented run encountered a Compose SlotWriter exception at activity destruction during the hidden-motion test. Three isolated runs passed. Restored ownership of tab state to the lab, checked the selected tab on recreation and reran the full suite successfully. Further stress testing exposed a separate SnapshotStateObserver thread error on the fourth repetition while waiting for Hidden motion replay. Moved those replay and navigation test queries onto the UI thread. Five successive isolated repetitions and a second complete 44-case run passed. The second suite took 124.459 seconds and used the same app APK. No root cause has been established for the initial disposal exception.

Checked Home on the emulator in light portrait and in dark portrait and landscape with text at 130%. Reviewed the large-text single column, navigation rail and control labels. The task navigation test opens observation, prediction, note creation, learning, journal and the original projectile sandbox. Physical TalkBack operation and field capture remain untested.

## Final 0.8.0 verification on 2026-12-17

**128 JVM tests and 38 Android tests passed, zero failures or skips.** The API 30 suite passed twice after fixing the migration test to close Room explicitly. The second run used an explicit SQL bind array type to resolve a compiler warning. All Android automation ran on PhysicsAI30. Both Python fixture checks passed. Debug and release lint each reported zero errors and ten dependency update notices.

MigrationTest executes the archived v1 DDL in disposable files. It checks chronological tie breaking, identical old payloads, generated ids, persistent favorites and reopening. The 1,500-row synthetic journal used the expected history index. Under concurrent Gradle work one emulator run took 33.639 ms for migration plus first list and a median 4.672 ms for nine warm lists. Inspect the PhysicsAIBench log tag for subsequent measurements. Timings are indicative and machine-dependent.

Checked the assistant and twins on the emulator, including the dark 130% text layout and wide navigation. Slider values and favorite state have automated semantics checks. A human TalkBack session remains open.

The debug and unsigned release APKs passed tools/check-packages.ps1. The unsigned release bundle was generated. Verified v2 debug signature, matching signer, Pixel in-place update, resumed MainActivity and installed SHA-256 `056F4A18B491A0DAF4D4A484C8321CE7B48BD8AFD2A452361A457149EDEFDA01`. This check did not examine personal records or run physical experiments.

## Milestone 8 extension

128 JVM and 36 Android tests passed on the local JDK and the API 30 emulator. Both Python checks passed. Debug lint produced ten dependency notices and zero errors. A focused assistant UI check first matched both the background replay and the Arrival chip. Select the clickable chip to disambiguate. The full rerun passed including the new chart, group persistence and surface tests. Synthetic camera results establish geometry and UI behavior only.

## Final 0.7.1 verification on 2026-12-17

Both APKs assembled successfully. **120 JVM tests and 35 Android tests** passed without failures or skips. Lint reported zero errors and ten dependency update notices. Version code 9 keeps minimum API 26 and target API 35. The v2 signature matched the previous installer.

- The exact entry test applied a 51 mm cube with a manual mass of 17 g. Its calculated volume of 132.651 cm³ appeared as 132.7 cm³. The test also rejected width below 20 mm and mass above 20,000 g, verified that Cancel left the mass unchanged, and confirmed the single-object label.
- `C:\PhysicsAi\artifacts\PhysicsAI-0.7.1-debug.apk` is 13,764,975 bytes. SHA-256 `AFE3897AFE4B8E2FF28440785CD4EA91072FD716A8010D4495B65209A66535A2` matched the build, archived copy and installed Pixel base APK. Android confirmed the in-place update and resumed PhysicsAI. No automated experiments used the phone.

## Final 0.7.0 verification on 2026-12-17

The Gradle wrapper assembled both debug APKs. All **120 JVM tests and 34 Android instrumentation tests** passed without skips. Lint reported zero errors and ten GradleDependency notices. Android tests ran on the dedicated PhysicsAI30 Android 11 emulator. The two Python examples and relative documentation links were also checked.

- Package `org.physicsai.lab` uses version code 8, minimum API 26 and target API 35. The SDK verified a v2 signature matching 0.6.0. No additional device permissions were requested.
- The installer `C:\PhysicsAi\artifacts\PhysicsAI-0.7.0-debug.apk` is 14,272,326 bytes. Its SHA-256 is `CA2FD44440CE9A22C3D9D2847D0B28F9F6DEAEF936B1F30C20EC5CADD17E1B9F`. This matched the Gradle build and the Pixel's installed base APK. ADB performed an in-place update. The launch command initially showed the system package update activity, then Android confirmed the resumed PhysicsAI MainActivity with the same first installation time and camera grant. The Pixel was used for installation and launch only.
- Core geometry tests cover volumes, hollow tray mass accounting, mass-weighted centers, rotated reference alignment, upward screen axes, wireframe extents, fall timing, immutable edits, input bounds and scene JSON compatibility. The editor test covers changing shapes, duplicate and remove, drop playback, rotation, saving, loading a copy and reopening a journal template.
- Track comparison tests include stationary and moving references, staggered sample times, incomplete windows and a changed future measurement. Only earlier positions enter a fit. The Android test opens the time horizon comparison and checks all three results.
- The assistant tests cover each bundled topic, unmatched questions, unit checks, conditional follow-up inputs and comparisons to the unmodified launch. Saved result checks include synthetic learning reports, camera measurements, every Mechanics model and an edited twin. Emulator conversations cover questions, reset, closure and selecting a saved experiment. The examples do not measure natural language accuracy.
- A camera test timed out waiting for a scene inserted while Live was running. A temporary frame interruption could close overlay controls. Live now keeps the settings panel available during stalls while suppressing drawings. The test creates the template before entering Live, then selects and clears it. It also changes layers and color. This verifies operation with a virtual camera. It does not test alignment with physical objects.

The camera, hidden-motion and ramp tests passed together in two additional runs. A manual emulator review checked the offline assistant in light mode and the twin editor in portrait, dark mode, 130% text and landscape. The review found a plural label on a single object. Device settings were restored afterward.

## Milestone 7 extensions on 2026-12-17

109 JVM tests and 32 Android tests passed, both APKs assembled and lint reported zero errors. The Python checker independently reproduced the exported synthetic fit. Tests cover modified weights, malformed and oversized input, grouping, old schema 6 imports, isolation, explicit refitting via a private Android Downloads URI and saving without source notes. The picker itself and external document providers still need end-to-end testing.

An earlier run showed a Compose state observer race when polling for asynchronous hidden-motion panels. Those test waits now traverse the changing tree on the Android UI thread. A separate ramp test navigated while a save was still closing. The test now checks dialog dismissal and persistence before navigation. The full suite was run again.

## Final 0.6.0 verification on 2026-12-17

All **106 JVM tests and 31 Android instrumentation tests** passed with zero failures or skips. Gradle assembled the debug and instrumentation APKs. Android lint reported zero errors and ten GradleDependency notices. The Python motion example and the relative documentation links also passed.

- Package `org.physicsai.lab` uses version code 7, minimum API 26 and target API 35. Android SDK verification confirmed the v2 signature and the same certificate as 0.5.0. No extra permissions were added.
- The archived installer `C:\PhysicsAi\artifacts\PhysicsAI-0.6.0-debug.apk` is 14,022,631 bytes. SHA-256 `A1D09A92A4429A2C99E72A8C0EDE2BA661D09D28759A2CB4C835BC6F07FB9A43` matched Gradle output, the archived installer and the Pixel's installed base APK.
- ADB updated the Pixel in place and preserved its first install time and existing camera grant. The launch command initially reported Android's package update activity. Two later checks found PhysicsAI MainActivity resumed with the same process ID. No automated tests, physical measurements or model training were run on the personal device.
- The dedicated Android 11 emulator exercised dataset selection, activity recreation, active controls, saved report replay, derived snapshots after source deletion, version selection and rollback, atomic paired locking, reveal and export. Light and dark screens were checked, including 130% type and landscape navigation. TalkBack testing and a full accessibility audit remain open.
- An initial dashboard test matched both the Uniform chart label and chip. It now checks the actionable chip and selected state. A hidden-motion timeline test intermittently reported concurrent Compose layout access during a direct progress action. It now taps the real slider and waits for layout. A version selection timed out inside nested scrolling. The picker now uses a dedicated dialog and the test requires a visible choice. After the full suite passed, both the timeline and model selection tests passed three further consecutive runs. These checks cannot rule out future intermittent failures.
- JVM tests exercise eligible records, exclusions, chronology, validation selection, unseen-label isolation, synthetic isolation, calibration bins, ties, intervals, confusion totals, input support, study serialization, per-version results, stored coefficient consistency and matching CSV losses. The schema still reads older records. There is no field accuracy claim.

### Independently reproduce the example

In PowerShell at `C:\PhysicsAi`, run the following commands. The JVM test generates an artificial example under the ignored build folder. The Python checker uses the standard library and reads files locally.

```powershell
.\physicsai.bat :core:test --rerun-tasks
python examples/check_study.py core/build/reports/example/study.json --csv core/build/reports/example/study.csv
```

The example has 108 training, 36 validation and 36 held-out cases. Python independently refitted all three candidates, chose 0.08 and checked the saved coefficients, validation losses, row assignments and all 180 fitted predictions and scores within 1e-9. Deliberate changes to coefficients, validation loss, example provenance and protocol were rejected in separate checks.

| Synthetic test set | Mean Brier loss | Mean log loss |
| --- | ---: | ---: |
| Original | 0.740536 | 1.593122 |
| Fitted | 0.756900 | 1.506274 |

Lower is better for both. The fit improved log loss and worsened Brier loss. This exercise verifies implementation consistency. Real-world improvement has not been established. To reproduce your own study, substitute the exported study JSON and optional matching CSV. Use only trusted files. The checker cannot authenticate the data or verify physical outcomes.

## Milestone 6 extensions on 2026-12-17

97 JVM tests and 28 Android tests passed. Both debug APKs assembled and lint found no errors. Added analytic checks of tank mass balance, jet range, top torque balance, directional flow sign, wheel motion and uncertainty, flight return and separated spectral peaks with timing rejection. The project emulator exercised both new modules, the added tools and their absent-calibration messages. No measurements from the personal phone were used.

## Final 0.5.0 verification on 2026-12-17

Gradle assembled the debug and test APKs. All **91 JVM tests and 28 Android instrumentation tests** passed. No failures or skips. Android lint reported zero errors and ten GradleDependency notices. The Python sample and local Markdown links were checked.

- Package `org.physicsai.lab`, version code 6, minimum API 26 and target API 35. The Android SDK verified the v2 signature and matching 0.4.1 debug certificate. Stable copy `C:\PhysicsAi\artifacts\PhysicsAI-0.5.0-debug.apk`, 13,875,629 bytes.
- SHA-256 `829B6D450F2FFEF1FA880C94FAA8967483158AAC89991DF91041BEFD853B974F` matched Gradle output, archived installer and installed Pixel base APK. Android confirmed the update, unchanged first installation time, existing camera grant and resumed MainActivity. The phone was used for installation and launch only. Tests ran on the Windows host and the dedicated Android 11 emulator.
- Nine Mechanics tests check analytic spring motion, period variation, energy, damping, normal impulse, passive bounce limits, rolling and slip, stopping distance, rotor torque, stack thresholds, validation, deterministic replay and CSV. Five interval tests cover noisy free flight, missing or inconsistent observations, sampling, damped cycles, turn reversals and multiple rotations.
- Three Android tests cover the seven module screens, invalid heights, the static boundary, saved ramp settings through activity recreation, Journal replay, CSV export and selected interval estimates. A first run failed because a single-frame zero-tilt sweep offered a disabled Replay button while the test expected Play. It now explains the zero range and omits playback. The full rerun passed.
- Manual emulator checks included a light pendulum and stack, dark ramp at 130% text, and navigation in portrait and landscape. No field validation, screen-reader audit, or performance qualification on physical hardware is implied.

## Milestone 5 extension on 2026-12-17

Gradle built both APKs. All 77 JVM and 25 Android tests passed on the host and project AVD. Lint reported 0 errors and 10 dependency notices. New checks exercise motion at a rotating or translating base, separate base coefficients, rotated square containment, vertical lift, branch-cut unwrapping, incompatible tracks, legacy locks, marker CSV, and synchronized camera samples through the Android analyzer. Synthetic camera frames cover one missing marker and a turn of atan(0.2) radians. The camera UI test selects and cancels a center. The practice workflow confirms stored closed-cup settings. Physical cup tracking remains unvalidated.

## Final 0.4.1 verification on 2026-12-17

Gradle assembled both debug APKs. **All 71 JVM and 24 Android tests passed** with no skips or failures. Lint reported zero errors and ten GradleDependency notices about newer library versions. The Android suite ran only on the dedicated Android 11 emulator.

- Version code 5, minimum API 26, target API 35. Stable installer `C:\PhysicsAi\artifacts\PhysicsAI-0.4.1-debug.apk`, 13,371,759 bytes. The v2 signature and the same debug signer as 0.4.0 were verified.
- SHA-256 `431AE234407E539668C61369103CD3593F13B714C836479AACFCDDE560A4DCED` matched the build output, archived installer and installed Pixel base APK. The update preserved the original install time and camera grant. After Android's package update screen the app's MainActivity resumed. The phone check covered installation and launch only.
- Two new JVM tests check prior-only comparisons, delayed and simultaneous observations, backdated rows, practice exclusion, abstentions, ties and matched score denominators. A new Android test exercises the comparison panel using synthetic recorded-track fixtures.
- Two older Android tests initially attempted to scroll the tab strip after the layout switched to wrapping tabs. Both now assert that Dice is visible and click it directly. The full rerun passed. At 130% text in dark mode, the emulator displayed Dice on its own line in portrait and on the same line as all three other tabs in landscape. The selected screen survived rotation. Emulator settings were restored.
- Automated results describe numerical and application behavior. Physical dice outcomes, calibration and camera tracking on a real cup remain unverified.

## Final 0.4.0 verification on 2026-12-17

Gradle assembled the debug app and instrumentation APK. All 69 JVM tests and 23 Android tests passed without skips. Lint reported zero errors and ten GradleDependency notices. The Android 11 emulator ran the full suite. The SDK verified the APK v2 signature and the same debug certificate as 0.3.0.

- Package `org.physicsai.lab`, version code 4, minimum API 26, target 35. Stable copy `C:\PhysicsAi\artifacts\PhysicsAI-0.4.0-debug.apk`, 13,654,887 bytes.
- SHA-256 `2A033347DDEDD40EBAF675CF12FC99C8F927E89507F1969B704E31C88DC35C9E` matched the Gradle output, stable copy and installed Pixel base APK. The in-place update preserved first installation time and camera permission. Android first reported its update screen, then confirmed the app's MainActivity resumed. No tests ran on personal data.
- Cube tests include stationary orientation, curved-wall containment and impulse direction, repeatability, different time steps, 12 motion/friction combinations of 32 trajectories each, invalid evidence and scoring. See [numerical checks](SCIENTIFIC_VALIDATION.md). An early test incorrectly assumed a gentle slide must change the top face. The revised test allows it to stay unchanged and exercises stronger motion separately.
- Three Android tests cover practice with a round cover, a synthetic calibrated track, preserving the setup through Live, lock before reveal, cancel and confirm, recreation, CSV export and concurrent submissions. A horizontally scrolling face selector failed in an earlier run. Its replacement uses six or three columns. One earlier timeline test hit an intermittent Compose state observer error. It passed on subsequent full runs. Keep monitoring it.
- Manual emulator checks covered a light practice trial and dark setup at 130% text size. At enlarged text the horizontal tab strip partly clipped the Dice label until scrolled. No camera or physical dice accuracy claim follows from these checks.

## Extended Milestone 4 on 2026-12-17

59 JVM tests and 20 Android tests passed with zero lint errors. New tests cover multiple updates, deterministic prefix independence, stopping on an outlier, cancellation, duplicate time rejection, rotation wraparound, extra turns and bounded acceleration. The emulator exercised sequential reveals and the manual heading tool.

## Final 0.3.0 verification on 2026-12-17

The Gradle debug and instrumentation APK builds succeeded. 55 JVM tests and 19 Android tests passed. Zero tests failed or were skipped. Lint found zero errors and ten GradleDependency notices. The SDK verified the APK v2 signature and the same debug signing certificate as 0.2.0.

- Package `org.physicsai.lab`, version code 3, minimum API 26, target 35. Stable copy `C:\PhysicsAi\artifacts\PhysicsAI-0.3.0-debug.apk`, 13,460,452 bytes.
- SHA-256 `752B6109EA8F31D6437E9661383B5CF84BCD35CBCE113D94D72FC5ACB01C9973` matched the Gradle output and the installed Pixel base APK.
- On the Pixel the in-place update retained the original installation time. The first launch request was delivered during the Android package update transition. Two subsequent checks confirmed PhysicsAI MainActivity resumed and the app process running. The preexisting camera grant was unchanged. No personal journal contents were inspected and no automated tests ran on the Pixel.
- Android 11 emulator tests covered a moving point behind a synthetic gap, timeout, interruption, rejection of a missing match, separate candidate storage, hidden motion on an interrupted track, synthetic reveal and rejection, Activity recreation, journal replay, deletion and CSV export. The dedicated AVD also displayed the Hidden screen in portrait, dark mode with 130% text, and landscape with side navigation.
- An intermediate compile started before the new Compose screens were in place. After integration, one Android test initially triggered a Compose draw observer error while switching synthetic examples. The screen now keeps the prediction for identical visible inputs and resets the reveal when the later point changes. Two subsequent complete runs passed all 19 Android tests.
- The core suite adds 8 occlusion behavior and export checks plus a 225-case synthetic acceleration challenge. The original paths never use the later observation. See [scientific validation](SCIENTIFIC_VALIDATION.md) for the challenge design and shortfalls at longer horizons. Hardware tracking and identity accuracy remain unmeasured.

## Extended Milestone 3 on 2026-12-17

46 JVM tests and 16 Android tests passed. The new tests exercise a relay, stacked contacts, power applied for a bounded time, legacy configurations, 6-body export, editing a sixth disk, force, torque, velocity arrows and restoration. Lint reported no errors and ten dependency notices.

## Final 0.2.0 verification on 2026-12-17

The Gradle build produced the debug app and instrumentation APKs. All 41 JVM tests and 15 Android tests passed with zero failures or skips. Lint reported zero errors and ten GradleDependency update notices. Android Build Tools verified the debug APK signature using v2. Package `org.physicsai.lab`, version code 2, minimum API 26, target API 35.

- The verified copy at `C:\PhysicsAi\artifacts\PhysicsAI-0.2.0-debug.apk` is 13,270,476 bytes. SHA-256 is `9D9E69FD389AC59B578216CBDCC463E951E7891F0EF5C6668A842C1BF801BF77`. The final Gradle output matched the installed build byte for byte.
- The physical Pixel accepted the installer. Android reported version 0.2.0, successful launcher start and a resumed MainActivity. Camera permission was off. No phone instrumentation, camera use or sensor validation was performed.
- Android tests ran on the dedicated Android 11 emulator. The collision screen was also checked in dark mode with 130% text. Next impact showed the two disks exchanging speeds from 3.00 and 1.50 m/s to 1.50 and 3.00 m/s, with a normal impulse of 4.50 N·s.
- A regression test initially failed when Earlier frame selected the same picture while the cursor was between captures. The viewer now steps relative to the displayed picture. The test passed on rerun. The suite checks grayscale sampling, save on stop, journal replay and redaction. Exports were read back from cache files and from Android Downloads content URIs on the emulator. The latter test requires API 29 or newer. The system document picker UI and other providers remain untested.
- The numerical suite includes 50 first-impact comparisons at each of three output frequencies, spin transfer at three friction coefficients and smooth corner contact. See [scientific validation](SCIENTIFIC_VALIDATION.md) for results.

## Milestone 3 on 2026-12-17

37 JVM and 12 emulator tests passed. DiskLabTest includes 45 seeded stress trials across all time steps, deterministic replay and simulation CSV. Android tests covered switching between experiments, first impact, single-step, pinning, seeding, activity recreation, saving and replaying the collision trial, deleting it, and saving an interrupted track. The emulator was explicitly selected even with a physical phone attached.

## Milestone 2 on 2026-12-17

26 JVM tests and 10 Android tests passed. Camera UI coverage includes ruler selection, cancellation and camera recovery. The suite also verifies pending track review through Activity recreation and discard confirmation. Added synthetic timing, bounds, interval, curve fitting, future-data isolation, gyroscope serialization and legacy schema tests. Python examples produced 0.1500 m and 20.000 px/s. Android lint reported zero errors and ten library update notices.

## Earlier 0.1.0 run on 2026-12-17

Gradle 8.11.1, Windows 11 Home x64, JDK 17, Android 11 API 30 x86_64 emulator PhysicsAI30. Final build succeeded. The 20 core tests and nine Android tests passed with no failures or skips. Online Android lint reported zero errors and ten newer-library notices. The Python example returned 20.000 px/s. A separate ADB install succeeded, the launcher cold-started and the home screen was resumed with camera permission initially denied. Earlier manual checks covered permission denial and grant, preview, tracking loss and landscape navigation.

The verified APK is 12,996,706 bytes. Its SHA-256 is `55ED664C88F47C91EB0508574D5E887C2D13D030F7192BE451828F561B2377B7`. Android Build Tools verified the v2 signature. This digest identifies this particular debug build. Other machines or signing identities can produce different bytes.

## Reproduce the checks

Use PowerShell in C:\PhysicsAi. The wrapper uses the local SDK and JDK through physicsai.bat. New machines need the setup in BUILD_INSTRUCTIONS.md.

```powershell
.\physicsai.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest
.\physicsai.bat :app:lintDebug --no-daemon
.\.tools\sdk\platform-tools\adb.exe devices -l
.\tools\test-emulator.bat
```

Use a disposable virtual device for the connected suite. It installs test packages and grants camera permission for the camera test. Do not target a phone containing personal experiments. Android tests can remove the debug app after execution. Reinstall the APK to inspect it. Windows may hold JARs open after lint. Before a clean rebuild, run `.\physicsai.bat --stop` followed by `.\physicsai.bat clean --no-daemon`. Running clean removes prior APKs and reports.

## Automated coverage

- Core PhysicsTest covers least squares, large clock offsets, residuals, rejection of invalid and irregular data, calibration, projectile solutions and energy.
- TrackerTest uses synthetic images, row padding, intensity offsets, occlusion, edge cases, invalid buffers and ambiguous peaks.
- RecordTest checks serialization, schema validation, high precision elapsed times, empty sensor cells and CSV column alignment. SensorSyncTest verifies shared clocks, skew thresholds, ties, invalid values and buffer reset.
- Android AnalysisTest feeds synthetic frames through the actual analyzer and Android matrices. Tests verify stationary and moving projections, missing targets, invalid timestamps, phone sample pairing and frame closure.
- CameraTest requests camera access on the test device, waits for mapped frames, sets a scale and checks that the selection has a visible outcome. A camera without texture can legitimately abstain. This check alone does not prove sustained tracking.
- LabTests exercises journal creation, recreation, deletion, in-memory Room, themes, capability UI, parameter changes and simulation replay. Android-dependent tests live in androidTest. The host-side tests are all in :core.
- Python fixture check runs `python examples/analyze.py examples/synthetic-track.json`. The labeled synthetic example has five points in 0.2 seconds and 20 px/s sampled path speed.

## Reports

Open core/build/reports/tests/test/index.html, app/build/reports/emulator-test.txt and app/build/reports/lint-results-debug.html. The batch launcher checks the AVD name on port 5562 and targets only that emulator. It does not run tests on a connected personal phone. Build folders are ignored by Git. Check totals and skips before recording a result.

## Manual acceptance

1. Verify the APK with Android Build Tools apksigner verify --verbose. Install with adb and use am start -W. Check the resumed activity and the home UI.
2. Start without camera permission. Deny the request in Live, check recovery instructions and confirm Lab and Journal still work. Grant access and check the live preview.
3. Rotate the phone, test scrolling, themes, screen reader actions, large text, airplane mode, screen lock and permission revocation.
4. Save known physical tracks and compare to independent ground truth following SCIENTIFIC_VALIDATION.md. Test a real shared-clock camera before accepting sensor synchronization. Cover slow devices, partial visibility, repeated markings and fast changes.
5. Export both file formats and validate on multiple storage providers. Test on the minimum supported SDK, current SDK and different hardware before release.

The initial emulator run caught a LabModel constructor mismatch. The fix accepts the Application type expected by Android. An emulator image-file camera returned negative timestamps. A regression test protects the visible rejection. Windows JAR locks during clean were resolved by stopping the project Gradle daemons. A replay test using a wall-time wait timed out. The revised test drives Compose frame time and asserts both Pause and Replay. A subsequent run missed the delete confirmation. The app now dismisses old save notifications on navigation and the test waits for the confirmation dialog. The complete touch sequence passed on rerun.

## Baseline and protected export

Rebuilt the public 4acb8a4 checkout with JDK 17 and the wrapper. All 128 JVM and 38 API 30 instrumentation tests passed. With encrypted export enabled, debug app and test APKs built and 132 JVM and 39 emulator tests passed. ProtectedExportTest checks randomized ciphertext, corruption, size, wrong passwords, cancellation, buffer clearing and an independent Node crypto vector. LabTests checks the same vector and an encrypted image-free round trip through a pending Downloads URI, failure and cleanup. The journal test checks passphrase confirmation and recreation. Manual file-picker interaction and third-party providers remain untested.

## Extended dice checks

ForecastAuditTest covers an eight-second, 201-observation synthetic path with a 101-sample simulation history, exact 15 s acceptance, oversize rejection, timing gaps, departure, insufficient stop span, 256 draws, seeded material variation, identical legacy replay at zero spread, all count categories, missing bounds, Wilson arithmetic, chronology, tie handling and immutable sensitivity comparisons. JVM passed 138 tests. The independent study script reproduced the synthetic scores. Debug build and lint passed after adding the missing DiceObservation import. The first extended build passed 39 emulator tests.

The additional sensitivity test initially timed out twice. The comparison was still set to rate after a simulated tap near the bottom of the screen. The test now waits for the temporary lock confirmation to leave before tapping and asserts the new selection. All four DiceLabTest cases then passed with the replay panel, including unchanged Room data after comparison. No physical accuracy conclusions follow.

## Guided tracking

141 JVM and 40 API 30 tests passed. TrackerTest verifies a 35-pixel step over 80 ms after 12 pixels in 40 ms, where standard search misses the target. It tests alternative peaks, duplicate/late timestamps, a forward-only false match, loss, edge strength and luminance warnings. AnalysisTest drives the real CameraAnalysis adapter with synthetic ImageProxy data, checks mapped coordinates and closure, and round-trips the tracker ID and quality without frames. These data cannot establish field accuracy or throughput. Lint raised a thermal constant compatibility warning in addition to dependency notices. The next build explicitly guards the API 29 constant.

## Recovery migration

Exercised recovery on API 30 using synthetic data. Verified opt-in checkpoint cadence, independent lists, close and reopen, latest draft restoration in a new ViewModel, discard ordering, image and IMU exclusion, atomic insert and cleanup, and retention on a failed duplicate-key insertion. The first 43-test suite had two failures in the migration test reader because v1 omits the indices array. Changed the test to treat its absence as an empty array. All three migration tests then passed. Production migrations use the real database schema and no destructive fallback. Physical power loss and full-disk injection remain untested.

## Calibration and pose baseline

At 46d1786 the baseline compiled. The API 30 angled-surface case timed out waiting for Scene objects. Both CameraTest cases passed on immediate rerun without changing the app. The first independent calibration fixture had near-duplicate images and was correctly rejected. Added in-plane roll diversity to the second half of that fixture. The calibration core build passed 146 JVM tests and the focused API 30 OpticsTest suite passed three tests. The tests fit 730 px focal length and radial k1 of −0.08, reject corrupted check views, render both Android PDF pages, inspect the pitch and marker dimensions, and recover known projected targets. No physical accuracy follows from a synthetic projection.
