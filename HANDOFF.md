# PhysicsAI handoff

Read AGENTS.md and MASTER_SPEC.md first. The specification is the user's original attachment, checked in verbatim with SHA-256 4EB1C5D3D8B44DA62E299252CD01E8E2DAD52387BEBD159F3B8B0C630728A9F4. The repository is local on main at C:\PhysicsAi. No remote or publishing step is required.

## Starting point

Milestone 3 passed 49 automated tests. Run the device suite via tools/test-emulator.bat with the dedicated AVD only. Future Gradle builds update the build directory only.

- See DEVELOPMENT_STATUS.md for the feature matrix, TESTING.md for verification, KNOWN_LIMITATIONS.md for open risks and ROADMAP.md for scope. Do not describe planned destinations as implemented.
- Project tools are untracked in .tools. Use physicsai.bat from PowerShell. Avoid the global Java 8 runtime. The local JDK 17, API 35, Gradle cache and PhysicsAI30 AVD are ready. The accepted Android SDK terms covered the standard packages used here. No new account, developer key or system configuration is needed to rebuild on this PC.
- The launcher is org.physicsai.lab/.MainActivity, min API 26. Build output is app/build/outputs/apk/debug/app-debug.apk. The debug key is private to this environment. See BUILD_INSTRUCTIONS.md for emulator, installation and Windows lock recovery. Never commit .tools, credentials or APKs.
- Core tests and the Python fixture require no camera. The Android suite uses a disposable virtual device. Prefer --no-daemon for lint on Windows to release generated JAR handles. Run the connected suite before the final standalone APK installation because instrumentation can remove the app.
- In the app, Live manages consent, preview, scale and selection. CameraAnalysis owns the serial analyzer state. SensorSync only pairs compatible phone times. The journal stores Record JSON in version 1 Room. Do not persist images without a separate recording design and explicit consent. Unknown clocks and tracking loss must continue to abstain.

## Next engineering work

1. Field-test on a real phone with permission. Confirm matrix alignment, fixed-plane scale and error bounds, speed against independent ground truth, clock source and synchronization skew. The AVD cannot establish physical accuracy.
2. Live now keeps interrupted tracks in LabModel until save or confirmed discard. Save on stop is opt-in. Consider crash-safe checkpoints and add storage-provider tests. Room table schema is still v1. The new record payload schema is 2, with old rows supported.
3. Extend the new DiskLab tests to simultaneous contacts and integrate a separate versioned solver if arbitrary geometries are required. Preserve the two-disk replay path. Measure forecast uncertainty on held-out tracks before expanding prediction claims.
4. Review the dependency updates flagged by online lint, expand API and accessibility coverage, and document empirical performance before release.

Include an executable test with every new feature and update the matrix and documentation. The user's priority is functioning software and scientifically defensible results.
