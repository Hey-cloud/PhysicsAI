# First experiments

## Predict from a measured 3D cup path

Use **Home → 3D dice experiment** for a closed cylinder or square box with one sharp die. See [the step-by-step experiment](SPATIAL_GUIDE.md). Use the separate **Predict** workflow for a level cover sliding on a table. A saved 3D recording can now be opened in Journal and used for a spatial simulation. Always distinguish retrospective previews from locks made before seeing the outcome.

## Calibrate a camera and measure a lid in 3D

Start with **Setup → Save printable camera kit**. Read the [printing and calibration guide](CAMERA_GUIDE.md) before cutting the targets. Choose **Live → Calibrate and track in 3D** with the rear camera, before selecting a planar scale. The app needs at least 12 checkerboard views. Save your calibration separately to reuse it. Raw estimates, a filtered view, the table reference, motion rates, loss reasons and a ruler check are available for marked lids.

## Keep important trials handy

In **Journal**, open an entry and tap **Add to favorites**. Return to the list and tap **Favorites only**. Search still matches titles and experiment types. Tap the filter again to see all entries. **Remove from favorites** keeps the experiment. The favorite status is local to this device and does not change experiment results or exports.

## Explore a saved simulation

1. In **Lab → Mechanics**, save a Pendulum trial, then open it in **Journal → Research assistant**.
2. Type `length 0.8 m` and tap **Ask**. Another change builds on this one. **Compare predictions** compares with your saved setup. **Reset scenario** clears the draft.
3. Tap **Sweep length**. Choose **First full cycle** and slide through the dots. Each dot is a separate simulation. A missing result stays blank. Choose another input to see its accepted units and step. The original trial stays unchanged.

## Link objects

In **Lab → Twins**, add a second box. Select object 2, open **Group objects**, then tap **Link to 1**. Select the first object. Choose 90° or enter a shift in whole mm and tap **Apply group move**. This moves all descendants about the selected center. Individual sliders edit one object. Save a scene to keep its links.

## Measure on an angled surface

Before setting a scale in **Live**, choose **Angled surface view**. Use a flat rectangle of known dimensions. Keep your phone still and enter its width and depth in whole mm. Tap **Mark four corners**, then top left, top right, bottom right and bottom left. Tap two points on that surface for a length estimate. Use **Camera overlays** to choose a saved scene, change colors or hide the grid, outlines or mass center. The origin is the rectangle center. The cross shows a model estimate. Heights are ignored.

Reset and mark again whenever anything moves. An incorrect corner order, lens distortion or a tilted object above the plane can give a plausible but wrong result. Closing the view clears its taps. Use the separate parallel-camera scale for track speeds and saved ruler readings.

## Try an offline simulation

Open Lab. The teal curve is an ideal projectile path and the orange dot marks the selected time. Adjust speed, angle, initial height and gravity. Watch range, peak height and flight time update. Tap Play, Pause, Rewind or the speed multiplier. Drag the timeline for a specific time and position. At zero flight time playback is disabled. Reset parameters restores the launch settings. Save simulation creates a journal entry with the model version, inputs and results.

To simulate a drop, set speed to zero and choose a nonzero height. To compare launches, save two trials with different angles and the same speed, height and gravity. Review each one in Journal. There is no wind or drag in this model.

## Collide two to six disks

1. Open Lab → Collisions and tap Next impact. In Head-on, equal masses exchange velocities. Count radial stripes to identify each disk, starting with one for A. The grid spacing is one metre. Show velocity arrows draws velocity multiplied by 0.15 seconds. An arrow can end at a wall.
2. Use Play, Pause, Step or the timeline. Reset returns to time zero without changing the parameters. The rate button cycles through slow, fast and normal playback. Dots mark disk impacts and ticks mark walls. If several contacts share a step, the last is shown.
3. Scroll to Inspect all disks for velocity, position and spin. Pin reference to see current and pinned trials side by side at matching times. Unpin to clear it.
4. Choose Drop or enter a whole number and tap Generate from seed. Using the same seed restores the same starting conditions. Editing any slider makes a custom trial. Scroll back to the top to inspect it.
5. In Edit a disk, select A through F. Use Add disk or Remove last to change the number of bodies. Tap the starting area or use the sliders to position your disk. An invalid move leaves the previous geometry in place. Change mass, radius, velocity or spin. A push acts through the center and a twist applies torque for the first half second. Positive directions are right, up and counterclockwise.
6. Save trial records the model, exact starting conditions and outcome summary. In Journal, reopen it to replay the simulation, export settings as JSON or regenerate the full numerical trajectory as CSV.

Try **Relay** to pass momentum along five disks. Choose **Stack** to topple a column. Elastic and Grippy change the contact assumptions for every surface. Reducing restitution removes normal rebound. Friction transfers sliding motion into spin. For dense contacts, try increasing substeps and passes, then compare with a pinned trial. A large difference means the numerical result is sensitive to the settings.

## Explore hidden motion

1. Open **Lab → Hidden**. The supplied example is synthetic. The white path is visible before the point disappears. Use **Play gap** to watch the colored clouds move and spread. Drag the timeline or select **End of gap**. Each dot represents a possible position under one model.
2. Choose **Inspect possible paths** to read the four model averages in preview pixels. The circle shows how spread out the samples are. The app can decline to give one location even when the alternatives are individually plausible.
3. Tap **Reveal return**. A white cross marks the later position. Compare the model weights and the conditional estimate 0.25 seconds later. A large weight shows agreement with the chosen assumptions. The app cannot verify which hidden path actually occurred.
4. Scroll to **Synthetic return**. Try **Unexpected** and reveal again. If the new point has too little support the app withholds the association. Try changing the particle count, noise or duration. Use **Reflect at edges** only for an experiment where the rectangular view really represents a walled container.
5. Tap **Save analysis** to record the inputs and summary. The return is saved only when revealed. Open the saved analysis in Journal to replay it or export JSON or the original alternatives as CSV. The replay cannot reveal a point omitted at save time.

### Follow more than one return

After the first supported return, tap **Reveal next point** if available. Compare the motion weights after each new observation. The app stops at the first association it cannot support. **Return to first point** removes the additional points from the current analysis. Saving includes only the revealed points.

### Estimate a hidden angle

Under **Lab → Hidden**, open **Estimate hidden angle**. Follow a directed mark, such as an arrow, on a flat object. Enter two observed angles and the time between them, the duration hidden, and plausible limits on angular speed, acceleration and reading error. The radial line marks your last reading. Arcs are possible angle ranges. Extra turns count whole revolutions beyond the shortest signed change between readings. This separate manual tool cannot recover three-dimensional pose from a moving point.

### Use a recorded track

Open a stopped or saved track. Choose a sample on the timeline and tap **Explore hidden motion**. Try a point with at least 0.2 seconds of steady movement before it and 0.6 seconds recorded after it. Later positions are withheld for this retrospective analysis. A sample near the requested time can be revealed for comparison. At the end of an ordinary track you can explore possible future paths without a later sample.

**Search after loss** in Live is optional and off by default. Enable it before tracking a distinct mark. On loss, a steady track allows up to one second of searching. Hollow orange rings show where the app is looking. A patch seen twice can be retained separately as an unverified candidate. When the track stops, select the final sample, open **Explore hidden motion** and tap **Compare camera candidate** if one is available. Missing positions stay missing. Start a new track to resume measuring.

Saving a separate analysis retains its own copy of the short visible position history. Delete it separately in Journal if you no longer need it.

## Ask about an experiment

1. On **Home** tap **Research assistant** for the launch example. To discuss your own result, open a saved entry in **Journal** and tap **Research assistant** near the top.
2. Choose a prompt such as **Explain the math** or type a short English question and tap **Ask**. The local classifier can match six topics. Each answer shows the topic it used. Try another prompt if the match is wrong.
3. For a projectile, type `speed 15 m/s`, then `angle 45 degrees`. The second calculation keeps the new speed. You can also change height in metres or gravity in m/s². Choose **Compare predictions** to compare the current range to the original and **Reset scenario** to return.
4. Closing the panel or rotating clears its short working history. Nothing changes in Journal. This tool does not browse, understand general conversation or interpret personal notes.

## Build and reuse a digital twin

1. Open **Lab → Twins**. The white dot marks the combined mass center. Select a numbered object. The orange wireframe identifies the selected shape. Switch between angled, top and front views, or use the orbit and elevation sliders.
2. Choose a box, cube, sphere, cylinder, capsule or open tray. Set dimensions and positions in millimetres. X and Y are horizontal. **Base above floor** sets vertical clearance. Turn changes yaw for boxes, cubes and trays. The grid spacing is 50 mm.
3. Choose a material for an illustrative density estimate. Tap **Enter exact values** to type whole millimetres and, optionally, whole grams. Tap **Apply values** to change all the fields together. An empty mass field uses the material density. **Cancel** keeps your previous values. Sliders are available for quick changes. A capsule's straight section excludes its rounded ends. The tray has a 4 mm base and walls. Its capacity excludes wall material.
4. Choose **Duplicate object** to reuse the selected body, or **Add box**. A scene holds up to six objects. Edit their locations and avoid overlap. **Remove selected object** asks for confirmation.
5. Raise a body and scroll back to **Isolated drop**. Play, pause, scrub or reset. The preview moves only that body down to the floor. Other bodies never block it. The stored setup keeps its original height.
6. Tap **Save scene** and give the template a name. Open it in Journal for its dimensions, viewpoint controls and JSON export. **Choose saved scene** and **Import scene JSON** in Twins open copies. Review the replacement warning before discarding your draft. Save the copy under a new name to keep your edits.

## Align a scene with the preview

Keep the phone still with the camera parallel to the reference plane. In **Live**, enter the length of a reference and tap **Mark endpoints**. The first mark represents the scene origin. The second points along positive X. With a horizontal reference pointing right, positive Y points up the screen.

Open **Camera overlays → Choose saved scene** and select a template. This draws its plan outline at the calibrated scale. Move the camera or change the plane and you must remove and remake the scale. No automatic depth, occlusion or movement compensation is applied. To work without the camera use **Lab → Twins → Top view**.

Choose a layer to toggle it, change line weight or set a color. The grid spans 20 divisions each way, with five divisions per reference length. Motion estimates appear only during valid tracking. The dashed line shows the steady-velocity forecast. Optional rings mark 50 ms increments through 250 ms. The velocity arrow shows the equivalent of 100 ms of motion. The center point and return candidates remain distinct from the predictions.

## Compare motion forecasts

Open a recorded path and tap **Forecast check → Compare horizons**. The app compares a moving estimate with holding the last point still at three delays. A window counts only if it works for all three. Lower errors indicate a closer match to later tracked points. Overlapping windows on the same recording are related. They do not constitute independent validation.

## Learning lab

1. Open **Journal → Learning lab → Try synthetic example**. The example uses artificial scores and outcomes to teach the controls. It is separate from recorded experiments.
2. Choose all vessels or a subset. Scroll to **Train and evaluate**. The app fits on earlier rows, uses the next rows to select the penalty, and tests on later rows. The chart shows mean Brier loss. Shorter bars are better.
3. Under **Inspect scores**, choose **Fitted**, **Original**, **Frequency** or **Uniform**. Frequency uses only training outcomes. **Calibration and errors** shows how well top probabilities match observed hit rates and which faces were confused. **Compare groups** compares earlier and later test rows, vessel types and source models.
4. Choose **Save study** to freeze the inputs, labels, split and fitted model. Reopen the study in Journal for JSON and CSV export. Each study is a separate copy. Delete it separately if you want the derived data removed.
5. For your own data choose **Load recorded trials**. Finish each measured lock before recording another trial. The eligibility check explains exclusions. At least 30 eligible cases are needed. A test group of six cases can still be very misleading. Decide on your setup in advance and avoid retuning after seeing test results.

Training runs on the phone only when requested. You can leave the workspace without saving. A saved study keeps the model and data even if you later delete original experiments.

### Verify a study on another installation

1. In **Journal** open a saved study and tap **Export JSON**. Use local storage for private experiments.
2. Open **Journal → Learning lab → Import study JSON**. Select a trusted PhysicsAI study (schema 6, 7, 8 or 9) up to 512 KiB. Review its claimed source and row count.
3. Tap **Refit and verify** to reproduce the fit locally. Inspect the report before choosing **Save study**. Give it a new title. This creates a separate copy. The original notes and title stay out of it.
4. Only imported studies declared as recorded can be selected for new trials after saving. The app cannot verify their origin. Examples are ineligible. No imported trial is added to the recorded training pool.

### Read the new diagnostics

Use **Show test trends** for chronological blocks and **Calibration and errors** for predicted share minus observed frequency per face. **Compare groups** separates cup motion duration, optional lighting labels chosen before locking, sampling rate and tracking similarity where available. These are descriptive checks. Small groups can be misleading.

### Compare an earlier model on a new trial

Save a study built from your recorded trials. Make a **new** calibrated recording, keep the result hidden and run **Lab → Dice → Cup track**. In the preview tap **Choose model version** and select the study. Example studies cannot be used here. If the app reports an incompatible setup, choose another version or **Use original only**.

The optional panel shows the second set of face probabilities. Confirm the covered trial and lock both forecasts before looking. Record the observed face once. **Recorded-track scores** compares the mean Brier losses of both forecasts on the same completed trials, grouped by version. Smaller values indicate less error on those trials. Keep the version fixed across a planned series. A few good rolls do not establish an advantage.

## Mechanics lab

Open **Lab → Mechanics**. Choose the experiment near the top. Use **Play**, **Start**, **End** or drag the timeline. The graph shows the labeled variable against time, except in Stack where the horizontal axis is tilt. Playback can slow short events or compress long ones. The time readout always uses model time.

- **Pendulum** and **Spring** show oscillations. Try a large release angle or increase damping. Compare the measured simulation cycle with the reference period. Strong damping can prevent another crossing.
- **Bounce** asks for release and first rebound heights. Use the same reference level for both. Restitution is the fraction of impact speed retained after a bounce. The app estimates it from the two entered heights.
- **Ramp** lets you switch among a sphere, cylinder and hoop. Decrease static friction to see the transition to slipping.
- **Slide** uses the speed and stopping distance of one test slide to estimate friction. Change the new speed to see how far the object would slide.
- **Tank** predicts draining from a side outlet. Enter the cross-sectional area of the tank, outlet diameter, water height above the outlet, drop to the ground and discharge coefficient. Use the timeline to compare level, net discharge, ideal jet speed and ideal ground range. The sketch enlarges small details.
- **Top** follows the shaft of a spinning disk from above. Increase the spin multiple to see how long the axis takes to go around once. Only steady, slow-branch precession is modeled.
- **Rotor** shows a disk braking under a constant torque. Try zero torque to keep its spin unchanged.
- **Stack** displays two blocks. Try moving the top block downhill. The dot marks their combined center of mass. The sweep ends at the first predicted slide or tip, or at your requested tilt. This is an educational model only.

Change values below the graph. **Save mechanics trial** stores the setup. Reopen it in Journal to replay or export a JSON setup or CSV series.

### Analyze a recording

Open a stopped track or its Journal entry. Use the timeline and **Mark sample** to set an interval, then tap **Analyze motion**. Choose **Free flight** for a calibrated, level side view of a falling or thrown object. Select only unsupported motion. Choose **Cycles X** or **Cycles Y** for a repeated horizontal or vertical swing. Record at least three complete cycles. Choose **Turn** on a two-mark track to see signed rotation and angular travel. A missing result is explained in the panel. The estimates do not change the saved observations.

### More recording tools

- **Liquid level** needs a fixed, level side view of a guided float. Calibrate in the plane of its mark. Enter the vessel's constant horizontal area in cm². The signs of level and volume change distinguish filling from draining. The result is the average net flow across your selected interval.
- **Wheel** uses the rear camera facing the wheel side-on. Calibrate in the wheel plane, enable **Track two marks** and tap the axle and a distinct point on the outer rolling rim. Move slowly on a level surface in one direction. Compare axle motion with rim rotation. Marker placement errors can look like slip.
- **Spectrum X** and **Spectrum Y** report up to three strong frequencies along one image axis. Use a long track with steady frame timing. Harmonics and aliases can look like separate motions.
- **Free flight** can estimate the rise and return of one upward-moving droplet. It assumes no drag, so small droplets can deviate substantially.

## Dice lab

**Start in Practice.** Open Lab → Dice. With larger text, the tabs may take up two lines. Scroll to the bottom and tap **Simulate hidden die**. The generated motion lets you try the controls without using the camera. Try zero motion, then try a larger motion scale. Compare the initial face, energy and number of simulated dice that settle. Practice results are excluded from the recorded-track scores.

In practice, try **Closed cup** with **Vertical lift** and **Turn amplitude**. The bottom travels with the container. For **On table** the cover moves over a stationary table. **Separate base settings** lets you model different contact properties at the bottom. A friction setting of 35 on the ×100 scale means 0.35.

### Use a real cup track

1. Use one sharp-edged die whose opposite faces sum to seven. Choose **On table** for an inverted cover or **Closed cup** for a die inside an upright container with an attached bottom. Use straight square or cylindrical walls, a flat lid and a level surface. No tilting, lifting or tapered walls in measured trials.
2. In Lab → Dice choose **Cup track**. Before covering the die select its top face, the face pointing toward the bottom of the camera image, and the face pointing right. Check all three. The app changes conflicting entries. Enter the die's edge length and mass, and the cover's internal width or diameter and height. Measure these values separately. Center the cover over the die and align square sides with the image.
3. Tap **Open Live to record**. Fix the rear camera directly overhead. Calibrate at the height of the lid. For a slide without turning, track the center mark. For a turn, enable **Track two marks**. Use distinct small, high-contrast marks with visible edges. While still, tap the center mark and then another mark toward the rim at least 36 preview pixels away. Wait for the line. Move gently. If either mark is lost, repeat the experiment. Keep the lid still for about 0.7 seconds at the end, tap **Stop tracking** and save. Keep the die hidden.
4. Return to Lab → Dice. Choose **Choose saved track** and select the recording. A usable trial needs 0.25–15 seconds (stop before reaching the 15 s or 600 sample recording limit), at least six positions, no tracking interruption, a steady stop, no gap above 100 ms and no measured step faster than 2 m/s. A passing track cannot prove that the camera was fixed or that the cup did not rotate.
5. Set the center and yaw uncertainty, friction and rebound assumptions. A small error range can produce very similar paths. More trajectories and smaller time steps cost more computation. Choose settings before observing any results. Tap **Simulate hidden die**.
6. Review the six conditional shares, confirm the die is still hidden and tap **Lock forecast**. Wait for **Locked cup forecast**. Only then lift the cover or open the lid. Select the upward face, tap **Record outcome**, check the face and choose **Confirm face**. Reopen the lock in Journal to finish later. Each lock accepts one outcome.
7. The motion timeline shows the center of the first simulated die relative to the cover and the nearest upper faces across the ensemble. Intermediate orientations may change. The result uses settled trajectories only. Open the entry in Journal to export the settings and history as JSON or a six-row CSV report.

A fair-die reference assigns 16.67% to every face. The colored bars show the model's shares with a small correction for finite samples. A high bar can reflect restrictive assumptions. There is no validated advantage over chance. If fewer than 80% of trajectories settle, the app withholds the distribution and excludes that trial from numerical scores. In **Recorded-track scores**, lower Brier and log loss are better. Always check pending and withheld counts. Record every outcome to avoid a biased summary.

### Compare forecasts with past results

After entering a real outcome, record a fresh trial and enter its outcome. In **Lab → Dice → Recorded-track scores**, look for **Compare with past outcomes**. The app checks how the simulation did against guessing from the faces you recorded before each lock. Both methods are scored on the same trials. Lower scores are better. **Starting face hits** also shows how often simply keeping the original top face would have worked when the simulation had one leading face.

The comparison uses the newest 100 retained dice entries. Practice never supplies outcomes. Deletions and new entries can change which earlier trials are available. Keep conditions consistent and record every result, including ones that surprised you.

## Track an object

1. Fix the phone facing a well-lit scene. Choose a slow-moving object with a unique, high-contrast mark away from the edge. Avoid reflections and repeating patterns.
2. Open Live and allow Camera if you want to use it. Choose the lens before calibrating. Permission denial leaves the lab and journal available.
3. Optional scale. Put a ruler in the same plane as the motion, parallel to the phone screen. Enter its known length in metres, for example 0.30 for 30 cm. Tap Mark endpoints and touch the two ends in the preview. Keep the camera and scene geometry fixed. Remove and repeat the scale after any movement.
4. Optional phone motion. On compatible devices, enable the accelerometer or gyroscope separately before tracking. The app pairs nearby readings with tracked frames. Missing readings stay missing. Enable Save on stop to put even interrupted trials in Journal automatically.
5. Tap the mark in the preview or place it in the center ring and tap Track center. Positions are held in memory. Move the target slowly. The solid trail shows recent observed positions. A dashed extension appears only when the steady-speed fit is acceptable. Stationary targets can have a zero-length extension.
6. Tap Stop tracking. A lost target or long gap ends recording automatically and suppresses the forecast. Leaving Live or rotating the phone stops capture. Return to Live to review the pending track, save it, or confirm discard. Closing the app can lose an unsaved draft. Each track has a maximum duration of 15 seconds or 600 samples.
7. Open Journal to review the positions. Scrub the sample timeline. The forecast section refers to the end of the track. Correlation is an image similarity score. RMS fit error describes past scatter. Neither is a probability of future accuracy.

If the mark is rejected, try a clearer pattern, slower motion, better lighting or a different lens. A moving camera can look like a moving object. Results in pixels depend on the preview size. Only a calibrated fixed-plane estimate is shown in metres per second.

## Measure a length

After marking the reference, choose Measure a length and tap both ends of another stationary object in the same plane. The result includes the projected length and angle relative to the right edge direction. The screen stays live, so moving either the subject or the phone invalidates your markings. Choose Save measurement for a journal record. Only coordinates and calibration settings are stored.

To see bounds, use Add error bounds before marking the reference. Enter your assumed maximum tap error in preview pixels and the possible reference-length error in metres. For example, if the reference length is known within 1 mm, enter 0.001 m. These assumptions do not cover distortion or perspective.

## Review a recorded path

Play replays numeric positions using their time intervals. Use Previous, Next or the slider to inspect one position. Mark sample sets one end of a measurement interval. Move to a second sample to read displacement, path length and average velocity. The speed plot uses nearby points on both sides of the cursor, so some samples have no estimate. Forecast check compares fits made from earlier points with later recorded positions. This is a retrospective diagnostic.

### Optional visual recording

Before selecting your target, scroll to Recording and switch on Include local frames. Only use this where it is appropriate to retain images of the entire preview. With Save on stop enabled these images are automatically included in the private journal. Otherwise you can review and discard them before saving.

Choose View camera frames on the stopped track or in Journal. Earlier frame and Later frame move to recorded image times. Between images the viewer shows the latest image at or before the cursor and labels its own sample number and timestamp. The ring marks that frame’s observation. Images are small grayscale snapshots at most twice a second. Export omits them. Deleting the journal entry deletes the stored images too.

## Keep a journal

Choose Experiment on Home or New experiment in Journal. Give it a title and write a hypothesis, conditions or observations. Save creates a standalone field note. Tracks and simulations have their own Save actions and notes. Search by title or type. Select an entry to review it, export JSON to a location you control or delete it after confirmation. Exported copies are unencrypted and must be managed separately. See DATA_SCHEMA.md.

For a spreadsheet, open a saved track and choose Export positions CSV. This includes numeric positions and any paired phone samples. Keep the JSON as well for full model information.

## Device and display

Setup offers System, Light and Dark themes and lists camera and sensor capabilities. If available, the live accelerometer magnitude includes gravity and describes the phone. Setup never saves readings. Live saves paired phone samples only if you enable that option and save the track. The layout uses bottom navigation on phones and a side rail on wider screens.

## Protect one journal entry

Open Journal, choose an entry and tap **Export encrypted copy**. Enter the same unique passphrase twice (12–128 characters), tap **Encrypt** and then **Save encrypted file**. Pick local storage and keep the passphrase separately. The copy includes notes and data but omits images. Losing the passphrase loses access.

To check the file, use **Open encrypted copy** in Setup, choose the .paix file and unlock it. Check the title and notes. **Save unencrypted JSON** makes a readable copy at a new destination. This does not restore a journal row. Closing or rotating the dialog clears the form.

## Inspect a dice forecast

A track lasting seven seconds can be used if the camera keeps up. Hold the level cup still for a moment before tapping Stop. In Dice, choose 32 draws at 720 Hz for a lighter run. 256 draws cost more time. **Vary friction** is optional. Set it only when you want to test an assumed range. Keep the actual die covered until the lock appears.

**Evidence and uncertainty** shows calibration, clocks, model, failures and uncertainty. A high face share only describes the simulations that settled. In a locked trial, choose **Integration rate**, **Ensemble size** or **Contact friction**, then **Compare simulation**. The comparison is temporary, uses no reveal data and keeps the saved forecast unchanged.

## Try a faster moving point

In Live, leave **Track two marks** off. Under Recording, turn on **Motion-guided tracking**, tap a distinct pattern and start slowly. Watch elapsed time and lighting warnings. Tracking stops if the best match is ambiguous or fails the reverse check. Select a new target after loss. The original tracker remains the default. In Journal, scrub the track to compare brightness and edge strength across accepted samples.

## Interruptions

Before starting in Live, turn on **Keep recovery draft** to retain the last written positions if Android closes the app. This is optional and starts off. The first point, about one update per second and the stopped track are queued. After restarting, open Live, review what was recovered, then save or discard. Recent positions can be lost. A recovered draft has no camera images, phone signals or saved forecast. It cannot be used for a cup lock. Save on stop remains a separate choice.

## Start from Home

**Observe with camera** opens Live. **Review unfinished track** takes its place while a track awaits review. **Predict** opens the dice lab. **Experiment** starts a field note. **Analyze** opens Learning lab without loading or training on your records. **Library** opens Journal. **Open sandbox** opens the projectile tool. The original navigation also remains available.
