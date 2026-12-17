# Privacy

PhysicsAI runs locally. There is no sign-in, advertising, telemetry, cloud inference, microphone access or application Internet permission. Camera permission is requested from Live. Declining leaves the other screens usable. Revoke it under Android Settings → Apps → PhysicsAI → Permissions → Camera.

A live preview temporarily processes image luminance. A tap or Track center starts a visible position recording. It ends at Stop, loss, interruption, 15 seconds or 600 samples. By default only numbers are retained. The optional accelerometer readout in Setup is transient and separate from tracking.

On compatible devices, Include accelerometer and Include gyroscope in Live allow short-term buffering of phone motion. Paired vectors, timestamps and sensor accuracy appear in saved tracks and exports. Both options default to off.

**Include local frames** defaults to off. If you enable it, the app samples the entire preview in grayscale at most twice per second during the track. Up to 31 images, each at most 128 pixels on the longest side, remain in memory until the track is saved or discarded. They can contain bystanders and other sensitive details. Only use this mode where appropriate. The app records no microphone audio or continuous video. Both JSON and CSV omit these images.

**Save on stop** defaults to off. Turning it on saves a track to Journal even on interruption and includes any enabled images. Otherwise an interrupted track remains in memory for review. Explicitly discard it in Live to release the draft. Images in saved tracks are deleted with their journal entries. The review UI hides them until you choose View camera frames.

**Track two lid marks** defaults to off. With this setting each valid frame contributes two positions and similarity scores to the saved track and exports. A dice study retains the derived turning angles and mean secondary similarity. The option requires no new permissions. Mechanics trials store the selected model and numeric inputs. Interval analysis does not create a separate record.

**Search after loss** defaults to off. If enabled, the camera can search for a similar mark for up to one second after tracking fails, within the recording limit. A saved track can include the possible return’s position, time and similarity score. The app does not retain frames during this search. A separate hidden-motion study stores its own numeric position history and any revealed return. It contains no camera images or phone sensor readings. Delete both journal entries to remove both copies.

Saving writes a title, notes, time and the chosen data to the private Room database. Theme choice is stored separately. Automatic app backup is disabled. Device transfer behavior can depend on the phone manufacturer. Delete an entry in Journal to remove it from the active database. Uninstalling normally removes the app's local data. Neither action securely wipes prior disk blocks or removes exported copies.

A locked dice study stores the setup, simulated counts, summary timeline, lock time and any outcome. For a recorded cup path it also stores a separate copy of relative calibrated coordinates, sample times, scale, mean patch similarity and source start time if available. It excludes camera images, notes from the source and phone motion readings. Delete the lock and its original observation separately to remove both copies. A deleted trial drops out of the summary.

Export writes unencrypted data to the provider you select. A cloud document provider may upload it under its own policy. Choose local storage for private work. Avoid entering sensitive identifying information in notes. No import or automatic backup is available yet.
