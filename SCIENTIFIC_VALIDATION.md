# Scientific validation

## Observations

The camera analyzer tracks a single user-selected 17 × 17 luma patch. A fixed template and a ±16 analysis-pixel search per axis limit drift and cost. The initial patch must have population standard deviation at least 8 on the 8-bit brightness scale. Each candidate must have at least 4. A valid match requires normalized cross-correlation ≥ 0.82. An alternative more than four pixels from the best peak in either axis and less than 0.06 below it invalidates the match. The selection frame stores 1 for self-similarity. Later correlations describe visual similarity. They do not establish identity, ground truth or a success probability.

We reject a lost or ambiguous target, offscreen match, invalid time or frame gap over 200 ms. Reacquisition requires a new selection. Failure to find the object does not reveal what happened behind an occluder. Repetitive texture, motion blur, focus changes, rotation, scale change, camera shake and fast displacement may cause missed or false matches.

## Short forecast

Use the most recent 0.6 seconds. Require at least five consecutive accepted observations spanning at least 0.16 seconds. With times in seconds relative to the final image, fit x and y separately by ordinary least squares.

- v = Σ((t − mean(t)) × (p − mean(p))) / Σ((t − mean(t))²)
- fitted position at t = mean(p) + v × (t − mean(t))
- RMS = √mean(||observed − fitted||²) in preview px

Project to t = 0.25 s only when the result is finite and RMS ≤ 6 preview pixels. These are heuristic gates. They vary in effect with display resolution and are not learned from field trials. RMS describes past residuals. It cannot bound errors from future acceleration, camera movement, depth changes or identity swaps. The last accepted fit can be saved at a deliberate stop or capacity limit. Loss and interruption suppress the final forecast.

Optional scale is a known reference length in metres divided by the separation of two taps in preview pixels. Endpoints must be ≥ 24 px apart and length must be 0.001–1000 m. Multiplying fitted pixel speed by this scale gives a planar estimate. Fix camera, framing and distance. The reference and target motion must occupy the same plane parallel to the image sensor. Perspective, lens distortion, endpoint precision and timing error are unquantified. The app does not estimate depth. Never use the result for safety-critical decisions.

## Optional phone sensor association

Enable pairing only when the active camera reports [REALTIME timestamps](https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics#SENSOR_INFO_TIMESTAMP_SOURCE), comparable to [sensor event times](https://developer.android.com/reference/android/hardware/SensorEvent#timestamp). A bounded buffer retains up to 64 valid phone accelerometer samples. Reject nonfinite values, unreliable accuracy, negative times and reordered samples. Select the nearest available reading within ±25 ms of the frame, preferring the earlier one on ties. There is no interpolation or guarantee of unique matches. A missing match stays null. The reported offset is sensor time minus frame time. This is temporal association alone. The phone vector never alters target velocity or the forecast.

## Planar measurements and retrospective analysis

For a stationary scene, let R be marked reference distance in pixels and L its known length in metres. Optional user bounds are the per-tap radial error d and reference-length error e. Scale lies between (L − e)/(R + 2d) and (L + e)/(R − 2d) under those assumptions. For a measured span P use max(0, P − 2d) and P + 2d with those scale limits. These are deterministic sensitivity bounds. They exclude lens distortion, motion, depth, tracker error and human errors beyond the supplied limits. Image angle is measured counterclockwise from the rightward horizontal.

Interval measurements sum consecutive point distances for sampled path length and use endpoint separation for displacement. Chronological velocity components are signed displacement divided by elapsed camera time. Reject discontinuities over 200 ms. Camera coordinates increase downwards. The acceleration estimate uses independent least-squares quadratics for x and y, with centered times and orthogonalized squared time, within ±300 ms of the inspected frame. Evaluate first and second derivatives at that frame. Require seven positions across 240 ms, at least two on each side, valid timestamps, adequate conditioning and RMS at most 6 px. The fit may still smooth real impacts or amplify tracking noise.

Forecast check reconstructs the steady-speed forecast using only the prefix through each eligible time. Compare against a later tracked position within 15 ms of the requested 250 ms horizon. Report counts and Euclidean error over comparable fits. A timing mismatch can itself cause error. These overlapping windows share observations, so treat them as descriptive checks only. No real-world validation or confidence distribution is implied.

Gyroscope readings use the same clock and nearest-sample gate as the accelerometer. Each sensor has a separate buffer. Phone angular speed is the norm of the three gyro axes and does not measure the external target.

## Simulation

Launch uses x(t) = v cos(θ)t and y(t) = h + v sin(θ)t − gt²/2. The nonnegative landing time is (vy + √(vy² + 2gh)) / g. Peak height is h + vy²/(2g). The timeline evaluates these equations directly. No integration error accumulates between frames. Playback speed changes presentation time only. Assumptions include no drag, no spin, uniform gravity, horizontal ground and a point mass.

## Disk contact model

The arena uses two to six uniform rigid disks with moment of inertia m r²/2, positive counterclockwise spin and y increasing upward. Free flight uses constant acceleration. In disk-impulse/2, an optional center force and independent torque act during the first half second. Translation includes F/m and rotation includes torque divided by inertia. This pulse ends on an exact output boundary at all three rates. External work changes the energy of the disks.

Each 1/60, 1/120 or 1/240 second output interval is split into 4–128 substeps based on speed and minimum radius. The user can raise the minimum to 8 or 16. Up to 8, 16 or 32 sequential passes resolve all disk pairs in index order, then all walls per substep. Position correction is proportional to inverse mass. Stationary walls have zero inverse mass. The legacy two-body path retains its minimum of four and maximum of eight passes per substep.

The normal impulse on approach is −(1+e) times relative normal speed divided by summed inverse mass. Disk radii align with the contact normal. Tangential impulse opposes relative contact slip including spin. Its effective inverse mass includes r²/I for each participating disk and the impulse magnitude is capped by friction times normal impulse. See the [rigid-body impulse derivation by David Baraff](https://www.cs.cmu.edu/afs/cs.cmu.edu/user/baraff/www/pbm/rigid2.pdf#page=14) and [Cornell collision notes](https://www.cs.cornell.edu/courses/cs5643/2023sp/notes/collsys.pdf).

Under gravity, approaching normal speeds below 0.20 m/s receive zero restitution and are omitted from counted impacts. This avoids perpetual micro-bounces but affects slow collisions. Impacts are detected at substep boundaries. Position correction can perturb potential energy. Simultaneous contacts are order-dependent and approach speeds are finite, so compare step sizes and check energy changes before interpreting a result. No air drag, rolling resistance, deformation or general 3D body solver is present.

Tests cover analytical velocity exchange, different masses, partially and fully inelastic contact, two-axis momentum, a glancing impact, spin transfer with and without slip, simultaneous contact with perpendicular smooth walls, free fall, rebound impulse, spin-up to rolling, settling, invalid inputs, deterministic replays, cancellation and 45 seeded runs across three integration rates. The stress suite checks for gross numerical instability within the tested range.

The multi-body suite checks momentum and kinetic energy throughout an elastic five-body relay, a stationary column and a toppling column, a constant push and torque with an analytical cutoff at 0.5 s, six-body CSV and deterministic replay, and an earlier two-disk record. Contact impulses in dense scenes can include several solver passes for one physical event. The reported count is a count of resolved impulses. It may differ from the number of distinct physical impacts.

### First-impact timing experiment

The JVM test `firstImpactTimingConvergesForFiftyDropHeights` drops a disk from rest with 0.1 to 5.0 m of clearance in 0.1 m increments, at g = 10 m/s² and restitution 0.5. The other disk stays on the far side of the floor. For each drop the test compares the first recorded impact time to √(2h/g) and its impulse to m(1 + e)√(2gh). It checks that timing error is at most one maximum substep, within floating-point tolerance, and mean absolute timing error decreases as the output rate increases.

| Output rate | Drops | Mean absolute error | Largest absolute error |
| --- | ---: | ---: | ---: |
| 60 Hz | 50 | 1.655 ms | 4.167 ms |
| 120 Hz | 50 | 0.946 ms | 2.083 ms |
| 240 Hz | 50 | 0.488 ms | 1.042 ms |

Results from the 0.2.0 JVM run are rounded to 0.001 ms. The event time is the end of the first substep detecting contact. The frame cursor can be later because it displays the enclosing output step. This test measures numerical error for isolated vertical drops only. It cannot establish camera accuracy or the accuracy of coupled contacts.

## Evidence and next validation

Synthetic tests exercise exact and noisy linear motion, missing data, acceleration rejection, padded image buffers, brightness shifts, competing peaks, tracking loss and a reference triangle. Free fall from 20 m under 10 m/s² takes 2 s. A 10 m/s launch at 45° with g = 10 m/s² and h = 0 ranges 10 m and peaks at 2.5 m. Tests check energy across 1,900 time and angle combinations. These checks test implementation consistency.

For field evaluation, mount a phone facing a measured moving target. Film an independent timestamped reference, keep distance fixed, and vary speed, texture and lighting. Prespecify test conditions. Log every lost track and abstention. Compare forecasts made at frame t with independently annotated t + 250 ms points. Report sample counts, distribution of distance errors, coverage and false matches by condition. No physical accuracy or generalization claim has been established.
