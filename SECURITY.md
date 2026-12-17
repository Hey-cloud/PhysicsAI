# Security and release boundaries

- Only the launcher activity is intentionally exported by application code. The app accepts no arbitrary experiment files, plugin code or external commands. It has no custom network client. Keep cleartext traffic and backups disabled.
- App-private data uses the Android sandbox. This build has no additional database encryption. Use a device lock and protect unencrypted exports. A debug APK is for testing and can be inspected by a permitted debugger.
- Dice locks are local journal records protected against duplicate outcome writes by a Room transaction and a conditional update. Timestamps use the device clock. They are unsuitable as tamper-proof proof of reveal order. The user may delete any lock.
- Small optional camera frames are private data. Only Room may use the storage encoder. Do not copy raw payloads to external destinations or logs. Retain export redaction tests and separate consent for image retention.
- The Gradle wrapper checks the distribution SHA-256. Dependencies are pinned in the build files. Review licenses, transitive dependencies, security updates and native library alignment before release. Dependency verification for every Maven artifact is pending.
- Never check in signing materials, SDK folders, local.properties, credentials, personal experiments or diagnostic dumps. Do not use an embedded service API key. Any future paid service needs an explicit consent flow and protected backend.
- Reproduce issues using synthetic cases. Share only redacted diagnostics. For schema changes, test both migration and recovery. Do not use destructive Room fallback.
- Generate a separate release signing key through Android Studio, keep an offline backup and store passwords outside this repository. Never distribute debug-signed builds as production releases.
