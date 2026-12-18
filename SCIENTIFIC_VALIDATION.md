# Scientific validation

## Observations

The camera analyzer tracks a single user-selected 17 × 17 luma patch. A fixed template and a ±16 analysis-pixel search per axis limit drift and cost. The initial patch must have population standard deviation at least 8 on the 8-bit brightness scale. Each candidate must have at least 4. A valid match requires normalized cross-correlation ≥ 0.82. An alternative more than four pixels from the best peak in either axis and less than 0.06 below it invalidates the match. The selection frame stores 1 for self-similarity. Later correlations describe visual similarity. They do not establish identity, ground truth or a success probability.

We end the measured path on a lost or ambiguous target, offscreen match, invalid time or frame gap over 200 ms. The optional search can report a separate candidate. Resuming measurement requires a new selection. Repetitive texture, motion blur, focus changes, rotation, scale change, camera shake and fast displacement may cause missed or false matches.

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

## Missing observations and possible returns

The planar-gap/1 filter considers one gap after a visible point track. It makes an explicit conditional estimate in preview pixels. Motion.fit checks the prefix, which ends at the selected observation. Speeds above twice the preview diagonal per second are rejected. Only timestamps can align a withheld sample, within 50 ms of the requested duration. Updating uses the exact elapsed time. No withheld positions enter propagation. A camera candidate at the end of a track supplies its own timestamp.

**Prior.** Four families start with equal sample counts. Motion either coasts, slows with velocity proportional to exp(−3t), or turns at ±1.8 rad/s. These are illustrative alternatives. Their initial masses are assumptions. Each point starts at the last observation plus independent Gaussian coordinate noise. The per-axis standard deviation σ is the larger of a user setting (1–12 px) and the fit RMS divided by √2. The initial velocity perturbation per axis uses σ√(12/n)/span as an approximate slope error for regularly spaced observations. This does not model systematic tracker bias or correlation between errors.

**Propagation.** Integrate each noiseless family analytically in steps no longer than 50 ms. At each step perturb both velocity components independently by Gaussian noise with standard deviation 0.016 × preview diagonal × √Δt in px/s, with Δt in seconds. The default open preview permits departures. Optional reflecting edges fold the point back across the rectangle and reverse the corresponding velocity component at step boundaries. Reflection during turning or slowing is approximate. A radius encloses the nearest 90% of samples about the pooled mean. Withhold the mean as a location if outside the image, fewer than 80% of particles are in view, or radius exceeds 6% of the diagonal. Above 20% label the spread especially broad. The plot keeps the competing paths visible. These are design thresholds without empirical coverage guarantees.

**Return.** Assign zero weight to particles outside the image or farther than 4σ from the return. For others use likelihood exp(−distance²/(2σ²)), normalized across all particles. Reject a timestamp mismatch, invalid point, poor match, zero support or effective sample size 1/Σw² below 5. Report family weights before systematic resampling prunes unlikely paths. Propagate the resampled states a further 250 ms for a conditional continuation. The original pre-return estimate stays separate. See [Elfring, Torta and van de Molengraft on particle filtering](https://pmc.ncbi.nlm.nih.gov/articles/PMC7826670/) for the method. The movement alternatives, parameters and gates are specific to this app.

**Camera search.** With explicit opt-in and a usable motion fit, the camera tries to find a similar patch for up to one second after loss. It searches ±9 analysis pixels about each noiseless family projection, requires correlation ≥0.92, rejects competing peaks within 0.08 more than four pixels away and requires two consecutive matches displaced by at most 16 pixels per axis. A camera frame gap over 200 ms or a change of geometry terminates the search. A return is a separate unverified candidate. The search is already conditioned on the assumed motions, so its result cannot independently validate them. No bridged points are written to the measured track.

Tests vary the withheld location independently of the visible path. They check ambiguity, increasing spread, stationary evidence, turns, offscreen trajectories, physical boundaries, unsupported returns, deterministic seeds, duplicate patches and interrupted searches. Synthetic examples demonstrate behavior under a few motion choices. Field evaluation needs independent identity labels, occlusion timing, returning and nonreturning targets and unmodeled maneuvers. No claim is made about general prediction accuracy.

### Sequential returns and angle bounds

The optional planar-returns/1 extension propagates the resampled posterior to each next revealed timestamp with the original motion laws. It repeats the likelihood gate and resampling, stopping at the first rejection. Recorded returns are selected 200–400 ms apart, up to eight after the first. No later evidence is used to revise earlier predictions. Family extinction is possible and repeated observations from the same tracker may be correlated. The weights have no empirical calibration.

For two directed angles separated by T seconds, enumerate the shortest signed change plus each feasible whole-turn offset. The mean angular speed lies within the resulting change divided by T, expanded by 2ε/T for per-reading error ε and intersected with the user's speed bounds. With angular acceleration bounded in magnitude by A and a hidden interval h, the deviation from extrapolating the mean speed is bounded by Ah(T+h)/2. Include the last angle's reading error, cap travel by the speed limit and wrap each resulting arc modulo 360°. Separate intervals can overlap. This is conservative planar geometry, conditional on the supplied bounds.

### Synthetic acceleration challenge

The test `independentAccelerationSweepMeasuresSupportAndAbstention` starts with 13 noisy straight-line observations spaced 50 ms apart. It uses three horizontal speeds (100, 160 and 220 px/s), five noise seeds with independent coordinate jitter within ±1 px and five hidden vertical accelerations (−280, −140, 0, 140 and 280 px/s²). Those accelerations are withheld from the filter. Each of the 15 visible tracks per duration is reused for five continuations. The model sees the return only after propagation.

| Duration | Endpoints | Inside sample circle | Single location withheld | Return association withheld |
| --- | ---: | ---: | ---: | ---: |
| 0.20 s | 75 | 75 | 0 | 0 |
| 0.60 s | 75 | 55 | 50 | 50 |
| 1.00 s | 75 | 35 | 75 | 60 |

At 1 s the pooled mean was withheld in every case. Only 35 endpoints lay inside the circle containing 90% of the simulated points. A model can overlook plausible motions outside its assumptions. These deliberately constructed cases reuse prefixes and do not give population accuracy or an empirical confidence interval. A point can be inside the circle but between well-supported clusters, so the return gate uses individual particles.

## Covered die on a level table

**Inputs and scope.** cube-slide/1 represents a uniform solid cube with sharp corners under a square or cylindrical cover translating over a stationary table. Local +Z starts up, −Y toward the bottom of the image and +X to the right. The user supplies these face numbers and opposite faces must sum to seven. Center errors on x and y and an initial yaw error are drawn independently and uniformly about the declared pose, using a seeded generator. The cube starts at rest. It has no information about the actual outcome. In version 1 a calibrated track supplies the center translation only. The alternative practice path is generated analytically with an oscillatory horizontal motion that starts and ends at rest.

**Turning and closed containers.** cube-motion/2 adds an upright moving bottom and an optional second marker. Two patches share one timestamp. Compute the directed lid angle in the preview plane and unwrap successive changes into (−π, π]. Require initial separation ≥36 preview pixels, radius variation ≤10%, a change ≤25° and angular speed ≤10 rad/s. During the final 0.15 s require angles within 0.055 rad of the end and positions within 5 mm. These engineering gates cannot establish physical identity, eliminate aliasing or detect all tilt. The first square orientation is assumed aligned to the image. Single-point recordings assume zero rotation.

Rotate corners into the lid frame for square containment and normals back into the world for impulses. Contact velocity on a moving surface is center velocity plus the cross product of the vertical angular velocity with the offset from the cup axis. A fixed table stays stationary. The attached bottom follows the walls. Optional separate base friction and restitution apply only to lower contacts. Practice can prescribe vertical translation proportional to sin²(phase) for a closed vessel. Measured motion is strictly planar. Snapshot coordinates are in the container frame. No use of lid motion as a measurement of actual die orientation.

**Integration.** A normalized quaternion evolves by a first-order angular velocity step. Flight uses gravity 9.81 m/s². Interpolate the prescribed translation linearly between samples. Compute the world offsets r of all eight corners and project penetrated bounds into the cup. Four alternating contact passes process the floor, lid and side planes within 0.035 mm. At each corner use v + ω × r minus plane velocity as the relative velocity. Resolve only approaching normal motion using the impulse law for isotropic inertia I = ma²/6, where a is the edge length. The effective inverse mass in a unit direction u is 1/m + |r × u|²/I. Compute the tangential impulse opposing slip, bounded by friction times normal impulse. Use restitution only on first-pass approaches above 0.15 m/s. Mass cancels in the velocity updates and scales energy. See [rigid body contact impulse derivation](https://www.cs.umd.edu/class/fall2019/cmsc828X/LEC/rbd1.pdf#page=46).

For a cylindrical cup the solver confines each projected corner to the circular cross section. Alternating projections constrain the center to the intersection of the eight corresponding disks. Contact impulses use each corner's inward radial normal and the local velocity of that wall. A failed projection after 12 passes rejects that trajectory. Tests check the radial constraint over 1,440 steps, inward impulse, rest and a repeatable moving cover. The cylinder is idealized, with straight sides and no taper.

**Rest and abstention.** Use 720 or 1440 steps per second. After the recorded translation, hold the cover fixed for two seconds. Reject nonfinite states and trajectories moving at least half an edge or rotating at least 0.5 rad in one step. A recorded upper face requires at least 120 ms continuously near rest. Center height must be within 0.5 mm of the resting height, speed below 0.012 m/s, spin below 1 rad/s and the largest vertical component magnitude of a face normal at least 0.998. Interim orientation counts use only the nearest face normal. Contacts and rest thresholds are numerical approximations. A hard impulse count can include several corners of one collision.

**Forecast.** Withhold the distribution below 80% settled. Otherwise report (nᵢ + 0.5)/(Nsettled + 3) for each face and entropy −Σ pᵢ log₂ pᵢ in bits. Smoothing avoids zero probabilities from finite sampling. A unique leader means only the largest simulated share. No confidence calibration is implied. The fair-die comparator is exactly 1/6. Use the sum over all six squared differences from the one-hot outcome for Brier and −ln(p of the observed face) for log loss. The corresponding uniform scores are 5/6 and ln 6. See the [scoring definitions](https://scikit-learn.org/stable/modules/model_evaluation.html#brier-score-loss). Withheld outcomes and ties do not count as unique leader hits. Summaries cover the most recent 100 retained dice rows and exclude practice from recorded-track scoring. They are vulnerable to selection and reporting bias. Lock and outcome entry times cannot independently verify that the die stayed covered.

### Numerical checks

The test suite verifies all six stationary starting faces, four quarter turns in free flight, analytical energy and gravitational displacement, mass scaling, input rejection, seed reproducibility, and twelve motion/friction combinations of 32 trajectories each. Gentle motion can leave every die on the original face. The test for tumbling uses a stronger excitation.

A sensitivity example uses 128 trajectories with seed 42, a 16 mm cube of 5 g, an 80 × 80 × 60 mm square cover, friction 0.15, restitution 0.35, center uncertainty ±3 mm, yaw ±30°, initial top/front/right 1/2/3 and four practice cycles over two seconds at 80 mm scale.

| Steps/s | Face 1 | Face 2 | Face 3 | Face 4 | Face 5 | Face 6 |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 720 | 41 | 35 | 8 | 27 | 8 | 9 |
| 1440 | 47 | 41 | 11 | 16 | 11 | 2 |

The smoothed distributions differ by 0.1374 in total variation (half the sum of absolute differences). The stationary controls agree. This sensitivity is substantial. Neither time step establishes real-world performance. Independent, pre-registered physical trials covering different cups, dies and motion profiles are required before claiming a predictive advantage.

## Comparing recorded trials

DiceComparison computes two comparisons over the 100 newest retained locks. Practice never contributes. For every scored cup trial with at least one earlier completed cup observation, count each possible outcome among lower database IDs whose reveal time is strictly earlier than the current lock. Include observations even if their own model abstained. For counts nᵢ with total N, the frequency reference gives face i probability (nᵢ + 0.5)/(N + 3). Compare the mean Brier and log loss on exactly those matched trials. This avoids taking credit for a later revelation or using the test face to build its own reference. A single prior observation can give a very noisy reference.

On the subset whose simulations have a unique leading face, compare the number correct with simply choosing the original top face. A model can outperform uniform guessing on gentle slides while offering little beyond knowledge of the starting pose. Ties still contribute to the probability scores.

The comparison is recalculated from retained history. Deletion, changes of equipment, clock errors, repeated recordings, selection of which trials to lock and incomplete reporting can bias it. It provides descriptive evidence only. A separate, prospectively collected study with independent trials and fixed settings is still needed.

## Mechanics lab

These are conditional models with adjustable inputs. The diagrams use schematic scales. The plots and exports use computed coordinates.

- **Pendulum and spring.** A rigid rod of length L with a point bob follows θ″ = −g sin(θ)/L − γθ′. A horizontal mass follows x″ = −kx/m − cx′/m. Integrate with classical fourth-order Runge–Kutta at 480 Hz, retain 60 samples/s for 16 s. Report the first interval between two interpolated downward zero crossings while energy exceeds 10⁻⁸ of the initial value. A finite window can miss a cycle. The reference periods are 2π√(L/g) at small angle and 2π√(m/k) without drag. See [OpenStax on pendulums](https://openstax.org/books/university-physics-volume-1/pages/15-4-pendulums) and [damping](https://openstax.org/books/university-physics-volume-1/pages/15-5-damped-oscillations).
- **Bounce.** Enter heights above contact, h₀ and h₁. For a vertical drop from rest use e = √(h₁/h₀) in [0,1]. Upward speed after each impact is e times the incoming speed magnitude. First impulse is m(1 + e)√(2gh₀). Ignore rebounds under 0.1 mm and display at most 15 s. The sampled trace may miss exact impact times. The contact metrics are analytical.
- **Ramp.** For a solid sphere, solid cylinder or hoop, let k = I/(mr²) equal 0.4, 0.5 or 1. Rolling requires μs ≥ k tan(θ)/(1 + k). If satisfied, a = g sin(θ)/(1 + k) and α = a/r. Otherwise assume μk = 0.8μs, a = g(sin θ − μk cos θ), α = μk g cos θ/(kr). The 0.8 ratio is an explicit modeling assumption. See [OpenStax on rolling](https://openstax.org/books/university-physics-volume-1/pages/11-1-rolling-motion).
- **Slide.** Assume a level surface with constant friction. The reference speed and distance imply a braking magnitude v₀²/(2d) and friction coefficient a/g. Use that magnitude until the new speed reaches zero.
- **Rotor.** A central solid disk has I = mr²/2. Initial angular momentum is Iω. A constant opposing torque τ gives angular acceleration −τ/I until rest. Limit the trace to 12 s. See [OpenStax on torque](https://openstax.org/books/university-physics-volume-1/pages/10-7-newtons-second-law-for-rotation).
- **Stack.** Two uniform blocks of the same dimensions may have different masses. Project the combined mass center along gravity onto the base and the upper center onto the contact overlap. A projection reaching a downhill edge defines a tipping limit. Equal interface friction gives sliding at tan θ = μs. End the static sweep at the first limit or requested angle. No deformation or post-limit evolution is represented. See [OpenStax on static equilibrium](https://openstax.org/books/university-physics-volume-1/pages/12-2-examples-of-static-equilibrium).

### Tank and top

For an open tank with constant horizontal area A and a small hole of area a, integrate A dh/dt = −C a √(2gh). Here C is the discharge coefficient. The head follows h₀(1 − t/T)² until T = 2A√h₀/(Ca√(2g)). The jet sketch uses ideal exit speed √(2gh) and instantaneous range 2√(h × outlet drop). It treats the level as fixed during the short flight. The model does not resolve contraction geometry, splashes, viscosity, pressure vessels or flow around obstacles. See [University of Toronto notes on Torricelli’s law](https://www.math.toronto.edu/burbulla/lecturenotes187/Chapter8.pdf#page=37).

For a thin disk on a massless stem with fixed pivot, transverse inertia is I = mℓ² + mr²/4. Let L be the axial spin momentum and θ the constant lean. Steady precession Ω obeys I cos(θ)Ω² − LΩ + mgℓ = 0. Choose the smaller root using its rationalized form. The spin multiple is relative to the threshold where the discriminant vanishes. There is no nutation, friction or fall prediction. See [University of Rhode Island notes on the heavy symmetric top](https://phys.uri.edu/gerhard/PHY520/mln81.pdf#page=1).

## Selected track interval

Use timestamps in chronological order, regardless of selection direction. Reject gaps over 100 ms. Fits are retrospective and do not replace the saved forecast.

- Side-view free flight requires a planar scale, at least eight samples, at least 0.2 s and a predicted gravitational sag gT²/8 of at least eight pixels. Fit a line to x and to upward y corrected by +gt²/2 with g = 9.81 m/s². Accept only if joint RMS residual is at most 4 px and 16% of sag. The slopes estimate velocity at the start of the selected interval. Suppress the direction for speeds ≤0.01 m/s.
- For cycles, use at least 25 samples. Smooth one axis with a three-point average, require at least 16 px range and locate alternating extrema separated by at least 4 px and 10% of range. Require five extrema, periods within 15% of the mean, and at least eight worst-case sampling intervals per cycle. Estimate exponential amplitude decay from the negative slope of log peak-to-trough differences over time. Require a fitted decline of at least 0.12 log units and maximum residual below 0.10. Irregular sampling, multiple modes and drift can still mislead this method.
- Paired rotation uses the same geometric checks as cube-motion/2. Net angle is the signed sum. Total angular travel sums magnitudes and can exaggerate small jitter. A stationary end is required only for the die simulation.

### Additional interval estimates in planar-interval/2

- Level change is the signed upward displacement of a guided float. Require at least eight samples, 250 ms and 10 px vertical change. Sideways span must be at most the larger of 4 px and 10% of vertical change. Multiply by the entered horizontal vessel area and divide by duration for mean net flow.
- For a wheel, the apparent radius is mean mark spacing. Sum |Δx + RΔθ| over four subintervals and divide by absolute net horizontal travel. At most 10% is consistent with rolling, 25% or more suggests slip or marker error. Withhold classification between these engineering thresholds. Require a near-level path, at least 13 samples and travel of at least 60 px and 1.5 radii. Fast turns or a mark inside the rim invalidate the interpretation.
- For a spectrum, require at least 32 samples with each spacing within 10% of mean Δt. Remove a straight trend. Project onto sines and cosines at k/(NΔt) using actual times and a [Hann window](https://docs.scipy.org/doc/scipy/reference/generated/scipy.signal.windows.hann.html). Scale by twice the inverse window sum. Report up to three local peaks ≥4 px between two cycles per record and one quarter of mean sampling frequency. Peak magnitude and spacing are approximate. This does not remove aliasing.
- An upward flight fit now also reports rise vᵧ²/(2g) and return to the original height at 2vᵧ/g. This projection is conditional on continued ballistic motion.

## Learning and evaluation

A prospective comparison uses a saved study dated before the next capture. Check the cohort, vessel and source model combination, training speed and duration ranges and the forecast eligibility before including the second set of shares. Freeze both vectors at lock. Version scores use only paired outcomes revealed strictly after locking in the newest 100 dice entries. The participant chooses whether to compare, so selection bias remains possible. Device timestamps cannot prove the die stayed hidden.

The default pool examines up to the newest 500 retained dice entries in ascending database ID order. Exclude practice, unmatched outcomes, abstentions, unreadable records, reused capture times and impossible timing. A capture must start after the last accepted reveal. The lock must follow the nominal end of capture, and reveal entry must occur strictly later than the lock. Timestamps are local. This cannot detect an unreported early physical reveal or make related trials independent.

Choose a vessel subset before training. At least 30 eligible rows are required for this workflow. That minimum is for partitioning, not statistical power. Train on the earliest 60%, choose the regularization penalty by validation log loss on the next 20%, and score only the remaining chronological block. Boundaries round down. No refit uses the test labels. A regression test changes every held-out label and verifies unchanged weights, penalty, model identifier and validation losses. See [scikit-learn on leakage](https://scikit-learn.org/stable/common_pitfalls.html).

For each face i, start from log pᵢ for the locked share. Add an intercept specific to that face and a shared coefficient times log pᵢ/4. If the face started on top, add five further coefficients times 1, peak speed/2, duration/6, closed and round. Apply stable softmax. Minimize mean multiclass negative log likelihood plus half the penalty times the squared norm of all weights using 160 full-batch gradient steps of size 0.35 starting at zero. Compare penalties 0.01, 0.08 and 0.5. The resulting model can perform worse than its inputs. It is experimental.

All methods share the same held-out cases. The frequency reference uses training counts with 0.5 smoothing. Uniform guessing has expected top-one success of 1/6. An ambiguous leading face is excluded from top-one hit rates, with ties kept in the confusion matrix. Exclude top-three ties across the third/fourth boundary. All rows count toward Brier, natural-log loss and mean entropy in bits. The [Wilson interval](https://www.itl.nist.gov/div898/handbook/prc/section2/prc241.htm) approximates 95% coverage for independent unique top choices. Reliability uses five equally spaced top-probability bins. The weighted absolute gap compares average confidence with empirical hit fraction in each nonempty bin. See [probability calibration](https://scikit-learn.org/stable/modules/calibration.html).

Compare label frequencies via total variation. Flag unseen combinations of vessel and source model or speed or duration outside the training ranges. These are simple distribution checks. A small sample, repeated sessions, missing outcomes or choosing settings after viewing results can bias comparisons. No claims of significance, physical validation or improved prediction accuracy follow.

The separate example uses a fixed seed and generated scores with a speed-dependent preference for the starting face. Its labels are generated from that process. It is a software exercise with no camera data or physical accuracy evidence.

Diagnostics use two to five consecutive, nonoverlapping held-out blocks, each with at least three rows. Per-face residuals are mean predicted shares minus observed frequencies. Group summaries use descriptive cutoffs of 2 seconds for motion duration, 25 Hz for average sample frequency and 0.95 for mean patch similarity. These arbitrary splits are neither physical thresholds nor measures of device accuracy. Optional context never enters the feature vector. A study refit checks every coefficient and candidate loss within 1e-9 and requires the same chosen penalty. Agreement does not establish data provenance or generalization.

### Matched horizon analysis

For each prefix, use only its latest 600 ms, requiring five suitable samples and a span of at least 160 ms. Fit the same velocity model as Live. Require observations within 15 ms of 100, 250 and 500 ms and reject gaps over 200 ms. Evaluate the fitted line at the actual elapsed time of each matched position. Compare Euclidean error against the last observed position. The panel reports mean distance, root mean squared distance, mean delay and how many times motion was strictly closer. Matching on all horizons selects a subset of the recording. These correlated tracker samples cannot validate camera accuracy.

### Uniform solid scenes

Dimensions use mm. Multiply solid volume by 10⁻⁹ to convert to m³ before applying density. Assumed example densities in kg/m³ are 80, 600, 1100 and 2700. No material identification is performed. A capsule combines a cylinder with a sphere. For a tray subtract the inner prism and its first moment from the outer block. Combine individual centers by mass weighting. Entering a mass still assumes uniform distribution. Objects may overlap. Wireframes are orthographic and do not resolve hidden surfaces.

A vertical release from rest reaches the floor at √(2h/g) for bottom clearance h in metres and g = 9.81 m/s². The preview rounds positions to mm. Drag, torque, inter-object contacts and rebound are excluded. In Live the vector between reference endpoints defines scale and positive X. A perpendicular defines positive Y. Height is discarded. This registration cannot compensate for camera motion or perspective.

## Evidence and next validation

Synthetic tests exercise exact and noisy linear motion, missing data, acceleration rejection, padded image buffers, brightness shifts, competing peaks, tracking loss and a reference triangle. Free fall from 20 m under 10 m/s² takes 2 s. A 10 m/s launch at 45° with g = 10 m/s² and h = 0 ranges 10 m and peaks at 2.5 m. Tests check energy across 1,900 time and angle combinations. These checks test implementation consistency.

For field evaluation, mount a phone facing a measured moving target. Film an independent timestamped reference, keep distance fixed, and vary speed, texture and lighting. Prespecify test conditions. Log every lost track and abstention. Compare forecasts made at frame t with independently annotated t + 250 ms points. Report sample counts, distribution of distance errors, coverage and false matches by condition. No physical accuracy or generalization claim has been established.

## Four-corner estimates

The stationary pinhole approximation maps a centered rectangle to a clockwise image quadrilateral by a homography. Recover plane coordinates by solving the two linear equations at each selected pixel. Estimate Euclidean distance in the plane only. Reject non-convex or reversed order, edges below 32 px, adjacent cross products below 1024 px², angle sines below 0.12 and denominator ratios over eight. These guards limit degeneracy. They cannot identify a mislabeled rectangle or quantify tap uncertainty. Clip in scene space before division.

A synthetic receding plane checks 441 points in both directions plus a 30 by 40 mm displacement. The emulator checks a 200 mm span in a synthetic rectangle. The period sweep checks every small-angle output against 2π√(L/g). Missing stop time at zero torque stays absent. All are computational checks. Physical accuracy needs independent measurements.

## Prospective evaluation and new diagnostics

Use the [field protocol template](FIELD_PROTOCOL.md) before collecting outcomes. No prospective field validation has been performed. Top-two accuracy excludes ties within 1e−12 across ranks two and three. Coverage counts eligible rows over all held-out rows. The original probability losses still include ties.

The stop gate includes the sample at or just before 150 ms from the end and all subsequent samples. It checks sampled positions within 5 mm and headings within 0.055 rad of the endpoint. Excursions between samples can be missed. Speed and gap gates still apply. At 600 samples or 15 s Live automatically ends the track. For a lock, the user must stop first.

For each settled face count k out of S resolved samples, the reported 95% Wilson interval uses k/S before smoothing. It assumes independent simulated starts, conditional on resolution and the specified parameter model. It does not estimate field accuracy. With N total draws and U unresolved, raw all-start bounds are [k/N, (k+U)/N]. These per-face extrema cannot all hold jointly. If S/N is below 0.8, no distribution or sampling interval is shown.

Post-lock replay changes one of integration rate, draw count or nominal friction. Matching seeds preserve common initial-state draws. Report half the sum of absolute differences of the two smoothed distributions, conditional on both passing the gate. Budget changes also change the relative weight of smoothing. This is a sensitivity diagnostic only. It neither bounds error nor establishes solver convergence. No reveal enters the calculation.

## Camera geometry and the marked lid

`checker-8x6/1` uses the OpenCV [camera calibration method](https://docs.opencv.org/4.x/dc/dbb/tutorial_py_calibration.html). Use the supplied 20 mm square grid. Find and refine 48 interior corners in the original image buffer. Reject duplicate views including reversed indexing, grid spacing below 8 px, and corners within 6 px of a crop edge. Use 10–18 training views. Their combined axis-aligned bounds must span at least 12% of the full image area. Require at least two views with a ratio above 1.06 between opposing edges for each pair of sides. This is a perspective diversity heuristic. It does not measure parameter identifiability.

Fit focal lengths and principal point in pixels plus radial k1, k2 and tangential p1, p2. Fix skew and k3 to zero. Screen out implausible parameter values and nonmonotone radial mapping at sampled radii. Require training RMS at most 1 px overall and 1.6 px per view. Reserve the last two views, solve only their board poses, and require each reprojection RMS at most 1.5 px. RMS is the square root of mean squared 2D distance per corner. Reuse needs an identical stream key and a fresh tilted board with a bounding box covering at least 6% of the image and RMS at most 1.5 px. A single board pose can fit more than one set of camera parameters. Uniform printer scale errors, digital stabilization, autofocus and changes behind a logical camera ID may go undetected.

`lid-ippe/1` uses [ArUco detection](https://docs.opencv.org/4.x/d5/dae/tutorial_aruco_detection.html) with DICT_4X4_50 and subpixel refinement. Repeated IDs cannot establish identity. Use one 40 mm tag or both 30 mm tags on a common plane, 42 mm between centres. Solve the complete chosen geometry with [planar IPPE](https://docs.opencv.org/4.x/d5/d1f/calib3d_solvePnP.html). Evaluate two pose candidates using all observed corners and the distortion model. Require four pixels of crop clearance, shortest edge at least 24 px, positive depths, centre Z between 60 and 3000 mm, normal Z above 0.2 and best RMS at most 1.5 px. Withhold when the RMS advantage is under 0.25 px unless the alternatives differ by less than 2 mm and 5°. Acceptance is a heuristic. Neither error is a probability.

In camera coordinates the reported transform takes a point in the printed target frame to R p + t. For table ID 1 use inverse(table) composed with lid. Withhold on a missing or rejected reference, displacement over 15 mm or orientation change over 5° from the fixed reference established in the session. The setup cannot identify which object moved. A pose jump beyond 12 + 4000 Δt mm or 0.15 + 15 Δt rad within 150 ms rejects the new observation. This permits reacquisition after a loss. Independent rigid motion of the lid relative to its print invalidates all estimates.

`pose-quadratic/1` fits recent positions and shortest quaternion logarithms around the current pose in the parent axes. It uses up to 350 ms of actual camera times, at least seven observations and at least 160 ms. Break the fit for missing data, jumps, more than 150 ms between observations or a rotation beyond 1 rad relative to the current pose. Differentiate the fitted quadratic at the newest time for linear and local angular estimates. Withhold on poorly conditioned times, RMS above 6 mm or 0.065 rad, or speed above 4000 mm/s or 15 rad/s. The estimator may lag sudden motion. Angular acceleration is a local tangent-space approximation. Acceleration is particularly sensitive to noise.

`corner-linear/1` illustrates first-order sensitivity to independent 0.5 px standard deviation on each raw corner coordinate. This is an explicit scenario. Linearize distorted projection at the selected pose with central differences in translation (0.001 mm) and active rotation (0.000001 rad). Use [local least-squares covariance](https://ceres-solver.readthedocs.io/latest/nnls_covariance.html) σ²(JᵀJ)⁻¹ via Cholesky, omitting singular directions by withholding the result on a weak pivot. In table mode propagate both independent contributions, including the lever arm from table to lid, into the table axes. Show marginal standard deviations conditional on that pose branch, fixed calibration, correct timing and exact target dimensions. This describes a local least-squares model. Actual IPPE estimator errors, wrong branches, correlated localization errors and print geometry need independent study.

### Physical validation still required

Use [the camera guide](CAMERA_GUIDE.md) to evaluate distances and angles against independent instruments. Record the profile, printed dimensions and uncertainty, mounting offset, device settings, lighting, target, view angle, distance, time gaps and motion speed. Compare single and paired targets on the same sequence of stops. Include known stationary periods, translations along all three axes, rotations about each axis, combined motion, occlusions, deliberate camera shifts and blank scenes. Keep separate sessions for threshold selection and evaluation. Record all attempts and failures. Report signed bias, absolute and RMS position errors, quaternion geodesic angle errors, drift, rate errors against a separately timed trajectory, rejection fraction, gaps and false acceptances. Verify uncertainty coverage on new sessions before interpreting it as confidence. No physical success threshold has been established.
