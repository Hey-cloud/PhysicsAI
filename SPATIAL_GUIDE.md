# Predicting from measured 3D motion

Start in **Home → 3D dice experiment**. This experimental path models a single sharp-edged die inside a rigid, closed cylinder or square box with a flat floor and lid. A separate **Home → Predict** workflow handles an inverted cover sliding on a stationary table. Never use the closed-container option for a loose cover, an open cup or a tapered vessel.

The app observes the outside. It estimates how a hidden die *might* move under stated assumptions. It has no signal about the die's actual hidden face. No physical predictive advantage has been established.

## Before recording

1. Allow camera access in Live when prompted. Secure the rear camera. Use bright even lighting. Follow the [camera instructions](CAMERA_GUIDE.md) to print the calibration board, verify the scale, and save a camera profile. The board is required even for markerless tracking. Previously saved profiles require a new check view.
2. Measure the inside width or diameter and the usable height from the inner floor to the underside of the lid. Measure wall thickness separately. The solver uses the internal measurements directly. It assumes a uniform die. Mass cancels in this prescribed-wall model.
3. Choose a lid target. The printed ID 0 square or paired strip is easiest to establish. The markerless option uses a flat rectangular design already on the lid. Choose a rectangle with sharp, distinctive detail throughout, including the corners. Measure its top and side lengths. Smooth plastic and an untextured circular rim do not provide this information.
4. With the design upright in front of you, measure from the target centre to the middle of the **inside floor**. Enter the sideways offsets in the target's axes. Right is positive X, down the design is positive Y and into the container is positive Z. For an aligned level print directly over the centre with a 2 mm lid and 60 mm inside height, the example is X = 0, Y = 0, Z = 62 mm. A print 10 mm left of centre needs X = +10 mm. Use your own measurements. A raised print, angled mounting or thick pad changes this geometry.
5. Enter mount corrections only if you know them. Zero assumes the design lies parallel to the floor with its first edge parallel to the container's rightward axis. The bottom edge faces the front. See [the coordinate convention](SCIENTIFIC_VALIDATION.md) for angles.
6. Check friction, restitution, uncertainty ranges and the starting die arrangement. Defaults are illustrative. A zero half range fixes that quantity across simulated starts. Camera corner noise controls a separate sensitivity calculation. It does not set the sample spread of every path point.

## Check the starting faces

Place the die near the middle of the flat floor before closing the lid. Align it with the cup axes. Record top, front and right. Front is the face toward the bottom of the design, right is the face toward its right edge. Adjacent faces must be distinct and opposites must add to seven. Align the lid the same way each time.

For optional **Scan initial top**, **Scan initial front** or **Scan initial right**, show one face at a time. Use a plain contrasting background, include all four corners and fill much of the preview. Tap **Count visible pips**. Check the result against the actual die before using it. Enter the number manually if the outline or pips are unclear. Do not change the die orientation between observing its faces and starting the trial. If you moved the phone, secure it again before calibration. The scanner reads a visible face and relies on you to identify which direction you showed.

To reuse settings, enter an equipment name and tap **Save new equipment profile**. Choose it on the first step next time. Check all values again, especially the starting faces. Use a new name for corrections. Removing a profile leaves the snapshots in locked trials intact.

## Record and predict

1. Confirm the setup, tap **Continue to camera**, and calibrate or recheck. Choose **Single**, **Strip**, or **Markerless · experimental**. The optional table reference uses printed ID 1. With no table marker the model requires a truly fixed camera and a level start. It cannot distinguish phone motion from container motion.
2. For markerless tracking enter the measured top and side lengths, hold the object still and tap **Freeze lid for selection**. On the frozen view tap top left, top right, bottom right and bottom left. Use **Undo lid corner** for mistakes. Tap **Follow texture**. The outline is estimated from tracked features. After any loss select the rectangle again for another run.
3. Select 7, 15, 30 or 60 seconds. This is a maximum, with a further safety limit of 7,200 analyzed frames. A measured frame rate refers to analyzed frames. It cannot count all camera exposures or hidden impacts. Optional recovery periodically saves numeric data locally. A recovered partial recording is for review only.
4. Start level, keep the die hidden, tap **Record 3D motion** and wait at least a quarter second. Move slowly enough to keep the entire target sharp and visible. Return the container upright and hold it still for at least a quarter second. Tap **Stop and review**. Automatic stopping is optional and waits for motion followed by sustained stillness. Interruptions or missing evidence can make the trial ineligible.
5. Home's guided workflow saves motion to Journal automatically. For a previously recorded track open **Journal → 3D cup track → Predict with 3D motion**. Reconstruct its actual equipment and starting setup. If you already saw the outcome, use the preview only. Never confirm an unseen outcome for a retrospective trial.
6. Tap **Simulate measured motion**. Review all six shares, unresolved runs and assumptions. **Compare integration rates** reuses the draws at another resolution before locking. Large changes are a warning. Similar results do not prove correctness. You can cancel a run.
7. While the die is still hidden, acknowledge this and choose **Lock 3D prediction** or **Lock abstention**. Only then reveal the die. Enter the actual face manually or use **Scan revealed top**, check it, and confirm once. The app records a Brier score and log loss when a distribution was issued. Earlier estimates cannot be edited after locking.
8. Use **Another experiment** for a new recording. Check the die faces again. Journal retains the original motion under its title and changes the category to **3D dice**. JSON includes the setup, derived result, any integration comparison and separate observation, generation, lock and reveal times. Motion CSV contains the measurements and diagnostics. Protect these files.

## Validate your apparatus

Start with a stationary trial and independent ruler and wedge measurements. Use [the ruler and angle instructions](CAMERA_GUIDE.md). Then collect blinded trials across separate sessions. Record losses, abstentions and failed attempts. Keep retrospective analyses separate from predictions made while the die was hidden. The earlier [field protocol](FIELD_PROTOCOL.md) describes evaluation principles. Its existing planar training and scoring tools do not ingest spatial locks.
