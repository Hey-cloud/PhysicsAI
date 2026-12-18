# Privacy

PhysicsAI runs locally. There is no sign-in, advertising, telemetry, cloud inference, microphone access or application Internet permission. Camera permission is requested from Live. Declining leaves the other screens usable. Revoke it under Android Settings → Apps → PhysicsAI → Permissions → Camera.

A live preview temporarily processes image luminance. A tap or Track center starts a visible position recording. It ends at Stop, loss, interruption, 15 seconds or 600 samples. By default only numbers are retained. The optional accelerometer readout in Setup is transient and separate from tracking.

On compatible devices, Include accelerometer and Include gyroscope in Live allow short-term buffering of phone motion. Paired vectors, timestamps and sensor accuracy appear in saved tracks and exports. Both options default to off.

**Include local frames** defaults to off. If you enable it, the app samples the entire preview in grayscale at most twice per second during the track. Up to 31 images, each at most 128 pixels on the longest side, remain in memory until the track is saved or discarded. They can contain bystanders and other sensitive details. Only use this mode where appropriate. The app records no microphone audio or continuous video. Both JSON and CSV omit these images.

**Save on stop** defaults to off. Turning it on saves a track to Journal even on interruption and includes any enabled images. Otherwise an interrupted track remains in memory for review. Explicitly discard it in Live to release the draft. Images in saved tracks are deleted with their journal entries. The review UI hides them until you choose View camera frames.

**Track two marks** defaults to off. With this setting each valid frame contributes two positions and similarity scores to the saved track and exports. A dice study retains the derived turning angles and mean secondary similarity. The option requires no new permissions. Mechanics trials store the selected model and numeric inputs. Interval analysis does not create a separate record.

**Search after loss** defaults to off. If enabled, the camera can search for a similar mark for up to one second after tracking fails, within the recording limit. A saved track can include the possible return’s position, time and similarity score. The app does not retain frames during this search. A separate hidden-motion study stores its own numeric position history and any revealed return. It contains no camera images or phone sensor readings. Delete both journal entries to remove both copies.

The research assistant runs on the device. It uses numerical findings and model context from the selected record. The provider receives no images, titles or notes. The last ten exchanges exist only in memory for the open panel. The app does not send questions to a server.

Digital twin templates store geometry and mass settings. A camera overlay uses their footprints in memory. The overlay does not capture a camera image or add data to the scene. Importing a scene reads the chosen JSON and asks before replacing the draft. Save it explicitly if you want a journal copy.

Saving writes a title, notes, time and the chosen data to the private Room database. Theme choice is stored separately. Automatic app backup is disabled. Device transfer behavior can depend on the phone manufacturer. Delete an entry in Journal to remove it from the active database. Uninstalling normally removes the app's local data. Neither action securely wipes prior disk blocks or removes exported copies.

A locked dice study stores the setup, simulated counts, summary timeline, lock time and any outcome. For a recorded cup path it also stores a separate copy of relative calibrated coordinates, sample times, scale, mean patch similarity and source start time if available. It excludes camera images, notes from the source and phone motion readings. Delete the lock and its original observation separately to remove both copies. A deleted trial drops out of the summary. New locks can additionally retain the first and last camera timestamps, viewport dimensions, tracker version, lens label, calibration taps and tolerances and generation time. Field analysis reads local JSON and an attempt ledger. Reports include group codes, so store these privately.

Learning lab reads up to 500 recent dice locks when you choose **Load recorded trials**. **Train and evaluate** fits a model from the selected rows. **Refit and verify** uses only the selected study file. No images, raw paths, phone readings, source notes or absolute capture timestamps enter a study. Saving makes an independent copy of derived numerical inputs, face labels, fitted coefficients, validation results and any study notes. Deleting an original lock does not erase its derived copy. Delete the saved study and any separate exports too.

The optional lighting label stays with a lock. Derived studies may retain that label, sample frequency and tracking similarity. An import reads the selected file and keeps the derived study in memory until you save or leave. It cannot restore images, original observations or private source notes. Use only files you trust.

Choosing a saved study for a new cup forecast copies the version identifier, save time, cohort, weights and predicted shares into the lock. The original training rows are excluded from that copy. Deleting the study prevents future use through the picker. Delete the lock and any exports separately to remove those predictions.

Standard JSON and CSV exports are unencrypted. Journal also offers an encrypted .paix copy for a single entry. Opening it under Setup previews metadata locally. Choosing Save unencrypted JSON creates a separate readable copy. All three formats exclude stored camera frames. Any selected cloud provider may upload files. Choose local storage and avoid identifying text.

The four-corner view keeps temporary screen positions and dimensions in memory. It cannot start a recording. Its taps, length estimates and scene alignment are discarded on exit. Mechanics changes and sweep results live only in the assistant session.

Motion guidance uses a temporary crop of up to 49 × 49 grayscale pixels for the backward check. Capture does not save this crop. A saved position includes aggregate brightness, extreme-pixel fraction and edge strength. Optional camera thumbnails remain a separate opt-in.

**Keep recovery draft** starts off. When enabled for a track, a single app-private Room row is replaced on the first accepted sample, at roughly one-second camera intervals and at stop. It contains the accepted positions and relative camera timing, device clock start, marker coordinates, image quality statistics, camera label, tracker, viewport and optional scale. It excludes camera images, accelerometer and gyroscope readings, forecasts, return candidates and revealed outcomes. It can survive process death. Open Live and save or discard to remove it. Saving the full original track can still include separately enabled private images and sensor readings. Deletion is logical and cannot guarantee forensic erasure.

## Camera calibration and marked lids

The optional 3D mode uses the rear camera locally. The app processes luminance frames in memory. It retains no calibration images or video. Saving a calibration stores optics, residuals, time, logical camera number and image geometry. A 3D track adds timestamps, detected corner coordinates for accepted targets, transforms and failure reasons. These numbers may describe private activity. They are included in JSON, with selected or computed columns in motion CSV. Use a trusted destination. Password-protected copies can be opened in Setup. Deleting a calibration leaves the independent snapshots in saved tracks. Delete those separately if needed. The printable kit contains only generic patterns and instructions.

## 0.11.0 equipment, recovery and face reading

Equipment names and entered assumptions stay in the local preferences store. Remove a saved profile on the last setup step after loading it. Existing locked experiments retain their own snapshot. The Home 3D workflow automatically saves motion to the local Journal. The optional recovery copy is a single numeric file in private storage written during recording. It is cleared after saving or discarding that pending recording. An interrupted file can remain until reviewed or replaced. Neither the temporary frozen lid image nor scanner frames are added to the Journal. The scanner analyzes a user-requested visible frame locally. Accepted face values and manual inputs are recorded in the setup and outcome. Large recordings support plaintext exports only. Use a private destination. Do not commit exported tracks, profiles, images or device data.
