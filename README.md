# PhysicsAI

A native Kotlin and Jetpack Compose pocket laboratory for Android 8.0 and newer. Track one visible point, estimate its short-term motion, simulate an ideal projectile, and keep a private experiment journal. No account or online service is needed.

**On this PC** copy `C:\PhysicsAi\artifacts\PhysicsAI-0.1.0-debug.apk` to an Android phone and open it in Files. This local copy survives Gradle clean. Rebuilds go to `C:\PhysicsAi\app\build\outputs\apk\debug\app-debug.apk`. See [installation instructions](BUILD_INSTRUCTIONS.md).

For a first experiment open **Lab**, change the launch angle and tap **Play**. Save the simulation, then open **Journal** to replay it. To track an object, open **Live** and follow the [user guide](USER_GUIDE.md). A projection is conditional on recent steady motion. The application does not know the future or recover hidden objects.

## Development

From PowerShell in C:\PhysicsAi run `.\physicsai.bat` to test the core and assemble a debug APK. The Windows helper selects this workspace's build tools. The standard Gradle wrapper works with a separately configured SDK and JDK 17. The Android Studio project root contains settings.gradle.kts.

- [Master specification](MASTER_SPEC.md) and [persistent coding instructions](AGENTS.md)
- [Feature completion matrix](DEVELOPMENT_STATUS.md), [roadmap](ROADMAP.md), [known limitations](KNOWN_LIMITATIONS.md), [change log](CHANGELOG.md) and [handoff](HANDOFF.md)
- [Architecture](ARCHITECTURE.md), [model card](MODEL_CARD.md), [scientific validation](SCIENTIFIC_VALIDATION.md) and [testing](TESTING.md)
- [Data schema](DATA_SCHEMA.md), [synthetic example](examples/synthetic-track.json), [analysis script](examples/analyze.py), [privacy](PRIVACY.md) and [security](SECURITY.md)

The long-term specification describes a much larger application. This version delivers the foundation and selected measurement and simulation tools. The feature matrix records exactly what is available.
