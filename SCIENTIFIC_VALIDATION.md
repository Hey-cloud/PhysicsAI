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

## Evidence and next validation

Synthetic tests exercise exact and noisy linear motion, missing data, acceleration rejection, padded image buffers, brightness shifts, competing peaks, tracking loss and a reference triangle. Free fall from 20 m under 10 m/s² takes 2 s. A 10 m/s launch at 45° with g = 10 m/s² and h = 0 ranges 10 m and peaks at 2.5 m. Tests check energy across 1,900 time and angle combinations. These checks test implementation consistency.

For field evaluation, mount a phone facing a measured moving target. Film an independent timestamped reference, keep distance fixed, and vary speed, texture and lighting. Prespecify test conditions. Log every lost track and abstention. Compare forecasts made at frame t with independently annotated t + 250 ms points. Report sample counts, distribution of distance errors, coverage and false matches by condition. No physical accuracy or generalization claim has been established.
