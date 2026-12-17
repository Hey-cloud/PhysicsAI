# PhysicsAI handoff

Read AGENTS.md and MASTER_SPEC.md first. The specification is the user's original attachment, checked in verbatim with SHA-256 4EB1C5D3D8B44DA62E299252CD01E8E2DAD52387BEBD159F3B8B0C630728A9F4. The repository is local on main at C:\PhysicsAi. No remote or publishing step is required.

## Starting point

PhysicsAI 0.2.0 debug passed 56 automated tests. The verified installer is `C:\PhysicsAi\artifacts\PhysicsAI-0.2.0-debug.apk`. The Pixel check covered installation and launch only, with camera access off. Do not use personal phones for automation. Run the Android suite via tools/test-emulator.bat with the dedicated AVD. Future builds update the Gradle output only.

- See DEVELOPMENT_STATUS.md for the feature matrix, TESTING.md for verification, KNOWN_LIMITATIONS.md for open risks and ROADMAP.md for scope. Do not describe planned destinations as implemented.
- Project tools are untracked in .tools. Use physicsai.bat from PowerShell. Avoid the global Java 8 runtime. The local JDK 17, API 35, Gradle cache and PhysicsAI30 AVD are ready. The accepted Android SDK terms covered the standard packages used here. No new account, developer key or system configuration is needed to rebuild on this PC.
- The launcher is org.physicsai.lab/.MainActivity, min API 26. Build output is app/build/outputs/apk/debug/app-debug.apk. The debug key is private to this environment. See BUILD_INSTRUCTIONS.md for emulator, installation and Windows lock recovery. Never commit .tools, credentials or APKs.
- Core tests and the Python fixture require no camera. The Android tests use a disposable virtual device and synthetic records. Prefer --no-daemon for lint on Windows to release generated JAR handles. The Android suite expects the PhysicsAI30 AVD at emulator-5562.
- In the app, Live manages consent, preview, scale and selection. CameraAnalysis owns the serial analyzer state. SensorSync only pairs compatible phone times. The journal stores Record JSON in Room v1. Include local frames defaults to off. Only Room may call encodeForStorage. Keep pixels out of public exports and logs. Unknown clocks and tracking loss must continue to abstain.

## Next engineering work

1. Field-test on a real phone with permission. Confirm matrix alignment, fixed-plane scale and error bounds, speed against independent ground truth, clock source and synchronization skew. The AVD cannot establish physical accuracy.
2. Live keeps interrupted tracks in LabModel until save or confirmed discard. Save on stop and snapshot capture are separate opt-ins. Add crash-safe checkpoints and test the system document picker. Android Downloads content URIs and local files have automated coverage. The payload schema is 2, with old rows supported.
3. Extend disk validation beyond the current 150 isolated drops, spin transfer and smooth corner tests. Study coupled contacts such as leaning or stacked disks under gravity. Preserve disk-impulse/1 for replay if solver behavior changes. Measure forecast uncertainty on held-out tracks before expanding prediction claims.
4. Review the dependency updates flagged by online lint, expand API and accessibility coverage, and document empirical performance before release.

Include an executable test with every new feature and update the matrix and documentation. The user's priority is functioning software and scientifically defensible results.
