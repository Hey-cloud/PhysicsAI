# Security and release boundaries

- Only the launcher activity is intentionally exported by application code. The app accepts limited data imports. It never loads plugin code or executes commands from a file. It has no custom network client. Keep cleartext traffic and backups disabled.
- StudyExchange accepts a picker-provided content URI and caps input at 512 KiB and ten nesting levels. Decode only typed derived study data. The user must request a refit. Check the penalty, weights and validation losses before offering to save. Ignore original titles, notes and timestamps. File contents and source claims are untrusted even after numerical verification. Never merge imported rows with local training cases.
- Scene import uses the same file size and nesting limits as study import. Reject unknown geometry models, invalid dimensions and scenes outside the body count limit. Never use file-provided code, locations or permissions. The offline assistant selects predefined experiment tools and accepts bounded launch and Mechanics commands. Every group parent must refer to an earlier body. It has no command execution, remote provider or credential store.
- App-private data uses the Android sandbox. This build has no additional database encryption. Use a device lock and protect unencrypted exports. A debug APK is for testing and can be inspected by a permitted debugger.
- Dice locks are local journal records protected against duplicate outcome writes by a Room transaction and a conditional update. Timestamps use the device clock. They are unsuitable as tamper-proof proof of reveal order. The user may delete any lock.
- Small optional camera frames are private data. Only Room may use the storage encoder. Do not copy raw payloads to external destinations or logs. Retain export redaction tests and separate consent for image retention.
- The Gradle wrapper checks the distribution SHA-256. Dependencies are pinned in the build files. Review licenses, transitive dependencies, security updates and native library alignment before release. Dependency verification for every Maven artifact is pending.
- Never check in signing materials, SDK folders, local.properties, credentials, personal experiments or diagnostic dumps. Do not use an embedded service API key. Any future paid service needs an explicit consent flow and protected backend.
- Reproduce issues using synthetic cases. Share only redacted diagnostics. For schema changes, test both migration and recovery. Do not use destructive Room fallback.
- Generate a separate release signing key through Android Studio, keep an offline backup and store passwords outside this repository. Never distribute debug-signed builds as production releases.

## Single-entry protected export

PAIX v1 stores 4 ASCII magic bytes PAIX, byte 1, 16 random salt bytes and 12 random IV bytes. All 33 header bytes are authenticated as additional data. The remainder is AES-256-GCM ciphertext over the public, redacted UTF-8 record JSON with a 16-byte tag. Derive 256 bits via PBKDF2-HMAC-SHA256, 600,000 iterations. See [Android cryptography](https://developer.android.com/privacy-and-security/cryptography) and [OWASP work factors](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html). Never reuse a header. No external key service or password reset.

The picker may send data to an external provider. File size, timing and chosen filename remain visible. The 512 KiB plaintext cap also applies on decode. Reject unsupported formats and authentication errors without previewing plaintext. The preview checks selected metadata and never invokes training or writes a journal row. Authentication cannot establish the author or truth of a shared file. Mutable password and key buffers are cleared where possible. Immutable strings and provider or keyboard buffers may persist in memory. No independent audit has been performed.

## 0.11.0 measurement files

Automatic saves during guided experiments and optional recovery use private app storage. The single recovery log contains numeric calibration and frame data and has frame and file-size guards on recovery. The frozen lid and visible face images are transient. No microphone, network, file-management or new dangerous permission is needed. The earlier encrypted copy size limit remains in place. Use trusted providers for plaintext export. The private equipment store retains named settings until user removal.

## Camera mode in 0.10.0

The Android OpenCV 4.12.0 library adds native code for on-device processing. The camera path uses live Y planes, bounded frame counts, matrix cleanup and local numeric data. It has no remote model download or image import feature. Treat verifications as package and regression checks. Native code security, transitive notices and production distribution still require separate review. The [native library check](tools/check_native.py) examines load segment alignment in 64-bit ELF files and the expected OpenCV libraries for all four ABIs in each build artifact.

Both APKs passed the manifest checks with camera and the app-specific receiver permission only. The debug build uses the same certificate as 0.9.0. No network or microphone permission was added. The local release outputs are unsigned. The portable installer and printed kit stay outside source control.

## Package review for 0.9.0

The checked APKs passed the package script. The debug signature matches 0.8.0 and uses Android APK signature scheme v2. The app requests CAMERA and its own signature-protected dynamic receiver permission. No microphone or network permission was added. The release APK and bundle remain unsigned. Never publish debug builds for production distribution.

## Package review for 0.8.0

The packaged permission list contains CAMERA and the app's AndroidX signature permission. The exported components are the launcher and AndroidX ProfileInstallReceiver protected by android.permission.DUMP. The unused Compose test manifest has been removed. Both builds disable backup and cleartext traffic. tools/check-packages.ps1 checks those properties, APK archive alignment and debug signing. It does not certify native ELF alignment, dependencies, key custody or store eligibility.
