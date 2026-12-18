# PhysicsAI

AI-powered Android physical-world observation, simulation, hidden-state inference, and probabilistic prediction platform.

A native Kotlin and Jetpack Compose pocket laboratory for Android 8.0 and newer. Measure lengths in a fixed plane, track a marked point, explore possible paths when it disappears, and simulate projectiles, collisions and a die in a level moving container. Keep a private experiment journal. No account or online service is needed.

**PhysicsAI 0.11.0** is a development build. Open **Home → 3D dice experiment** for measured, closed-container motion and an optional face scanner. Follow the [guided experiment](SPATIAL_GUIDE.md) and [camera instructions](CAMERA_GUIDE.md). The rear camera supports printed markers and experimental tracking of a measured textured rectangle. Physical measurement accuracy and prediction quality remain unverified.

Home also opens the regular planar tracker and prediction tools. The optional motion-guided tracker checks matches in both directions. Dice forecasts show unresolved runs, measurement details and sensitivity to assumptions. Real-world predictive accuracy remains unverified.

The [source audit](AUDIT_FINDINGS.md) lists remaining gaps. The [field protocol and offline checker](FIELD_PROTOCOL.md) explain how to separate sessions and count missing results. Recovery drafts and password-protected journal exports are optional.

To build, open the project in Android Studio or run `./gradlew :core:test :app:assembleDebug` with JDK 17 and Android SDK 35. On Windows use `.\physicsai.bat`. The output is `app/build/outputs/apk/debug/app-debug.apk`. See [installation instructions](BUILD_INSTRUCTIONS.md) and the [GitHub workflow](GITHUB_WORKFLOW.md). Private experiments, signing credentials and compiled installers are excluded from Git.

Try **Home → Research assistant**. Ask for an explanation or type `angle 45 degrees` to recalculate the launch. The same tool in a journal entry uses that experiment. It works offline.

For more experiments, try **Live → Angled surface view**, link objects in **Lab → Twins**, or save a Pendulum trial and ask its research assistant to `sweep length`. See the [step-by-step guide](USER_GUIDE.md).

In **Lab → Twins**, build a scene, change its viewpoint and inspect the mass center. Raise a body above the floor to try a slow-motion drop. Save the scene, mark a distance in **Live**, then open **Camera overlays** to compare its outline against the reference plane.

Open **Journal → Learning lab → Try synthetic example** and choose **Train and evaluate** to practice comparing forecasts on unseen outcomes. Training is local and optional. A separate workflow uses at least 30 eligible recorded trials. See the [guide](USER_GUIDE.md) for comparing saved versions on future recordings.

To reproduce training from the example on this PC, see the [verification guide](TESTING.md). The [Python checker](examples/check_study.py) needs no downloaded packages.

Try **Lab → Mechanics → Pendulum** and scroll to **Play**. Explore springs, bouncing, rolling, sliding, a braking disk, a stack, a draining tank or a spinning top. Save the inputs to replay or export a trace. In a stopped recording or Journal entry use **Analyze motion** to study free flight, repeated motion or a two-mark turn.

For the new dice experiment open **Lab → Dice**, leave **Practice** selected and scroll to **Simulate hidden die**. The first run uses generated motion. Use the [guide](USER_GUIDE.md) to record a calibrated cup slide and lock a forecast before checking the outcome. The simulated shares have no proven advantage over a fair-die reference.

For a first experiment open **Lab → Collisions** and tap **Next impact**. Watch how the two disks exchange velocities. Pin the result, change the mass of one disk and compare. Save a trial to replay it in **Journal**.

Open **Lab → Hidden** for a synthetic example. Tap **Reveal return** to compare a later point with four possible motions. Try **Unexpected** to see why the model can decline to make an association.

For a measurement, keep the phone fixed, open **Live** and mark a known length in the same plane as your object. Open a stopped track and choose **Explore hidden motion** to withhold later samples. A possible return always stays separate from the measured path. See the [user guide](USER_GUIDE.md).

## Development

Use **Journal → Add to favorites** inside any saved entry and **Favorites only** in the list to find it again. The database upgrade retains existing records and leaves them unmarked.

From PowerShell in C:\PhysicsAi run `.\physicsai.bat` to test the core and assemble a debug APK. The Windows helper selects this workspace's build tools. The standard Gradle wrapper works with a separately configured SDK and JDK 17. The Android Studio project root contains settings.gradle.kts.

- [Master specification](MASTER_SPEC.md) and [persistent coding instructions](AGENTS.md)
- [Feature completion matrix](DEVELOPMENT_STATUS.md), [roadmap](ROADMAP.md), [known limitations](KNOWN_LIMITATIONS.md), [change log](CHANGELOG.md) and [handoff](HANDOFF.md)
- [Architecture](ARCHITECTURE.md), [model card](MODEL_CARD.md), [scientific validation](SCIENTIFIC_VALIDATION.md) and [testing](TESTING.md)
- [Data schema](DATA_SCHEMA.md), [synthetic example](examples/synthetic-track.json), [analysis script](examples/analyze.py), [privacy](PRIVACY.md) and [security](SECURITY.md)

The long-term specification describes a much larger application. This version delivers the foundation and selected measurement and simulation tools. The feature matrix records exactly what is available.
