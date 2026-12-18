# Model card

| Component | Version | Inputs | Outputs |
| --- | --- | --- | --- |
| Local assistant | question-retrieval/2 | Short English question and a derived record summary | One of six topics, bounded launch and Mechanics commands, parameter sweeps or abstention |
| Digital twin | uniform-solids/1 | Shape, dimensions, mass assumptions, translation, yaw | Volume, center of mass, isolated fall and calibrated plan outline |
| Horizon analysis | planar-velocity/1 replay | Shared eligible prefixes and later positions | Retrospective movement and stationary errors at 100, 250 and 500 ms |
| Patch tracker | zncc17/1 | Luminance, tap, prior match | Location, correlation or loss |
| Paired tracker | zncc17-pair/1 | Rear preview with two distinct patches | Two synchronized positions or loss |
| Mechanics | mechanics/1 | Module and bounded SI parameters with labeled exceptions | Dynamics traces or static sweep, energy, conditional thresholds |
| Interval analysis | planar-interval/2 | Selected timestamps, calibration and optional paired marks | Conditional flight, cycles, spectra, decay, rotation, wheel motion, guided liquid level or abstention |
| Velocity fit | planar-velocity/1 | Preview pixels and camera times | Velocity, 250 ms projection and residual, or abstention |
| Projectile | vacuum-projectile/1 | Speed, angle, launch height and gravity | Simulated position, time of flight, range and peak |
| Ruler | planar-ruler/1 | Coplanar reference and target taps, optional error limits | Length, projected bearing and conditional bounds |
| Motion review | local-quadratic/1 | Timestamped preview points around selected time | Retrospective velocity, acceleration, residual or abstention |
| Collision lab | disk-impulse/1 and /2 | Two original disks or up to six in v2, force, torque, contact constants, time step, gravity | Simulated positions, spin, velocities, energy and contact impulses |
| Hidden motion | planar-gap/1 | Recent positions, gap time, assumed noise, optional walls, seed and sample budget | Alternative locations, spread, abstention and conditional weights after a possible return |
| Multiple returns | planar-returns/1 | Original particles and timestamped later observations | Conditional path weights until rejection |
| Planar rotation | Directed angle bounds | Two manual angles and limits on reading error, speed and acceleration | Conservative arcs, including possible full turns |
| Die in a level container | cube-motion/2, legacy cube-slide/1 | One cube, fixed or moving base, marker translation and optional planar rotation, generated vertical practice motion | Simulated face shares, abstention, entropy and outcome scores |
| Learning lab | dice-correction/1 | Ordered derived trial features and recorded outcomes or a separate synthetic dataset | Regularized correction, validation losses and chronological test diagnostics |

The offline assistant vectorizes bundled example questions using inverse document frequencies and nearest-neighbor cosine similarity. It requires a score of at least 0.49 with separation of 0.055 from the runner-up topic. These are heuristic retrieval gates. A matched intent can be wrong. Responses use typed summaries and tested calculations. There is no general language model, remote endpoint, clinical or safety advice, or automatic training on questions.

Core simulations do not learn from stored outcomes. Optional learning studies use dice-correction/1 and only explicit training actions. They fit a regularized multiclass correction to original face shares using the starting face, shape, support, speed and duration. They do not use camera imagery, external training or network services. The selected version and coefficients are included in the saved JSON. Synthetic examples are separate exercises. See SCIENTIFIC_VALIDATION.md for data exclusions, limitations and evaluation procedures.

An optional second forecast is available for later cup recordings from an earlier recorded study. The app rejects examples, withheld forecasts, unsupported vessel and simulation combinations and values outside the training speed or duration range. These checks cannot detect every change of conditions. Version-specific Brier scores cover just the matched trials selected by the user.

The cube model requires known initial alignment and level motion. It ignores edge rounding, manufacturing bias, flex, air drag, tilt and error in the prescribed motion. Rotation uses pairs of lid marks or practice inputs. Vertical shaking uses synthetic practice inputs only. A finer time step materially changed the example distribution. There is no validated advantage over chance.

Changing an equation, threshold, units or sampling policy requires review of the model version and saved record compatibility. Preserve the original forecast alongside any future retrospective estimates.

## Extended cup model and sampling

`cup-planar/2` gates new measured paths. `cube-motion/3` extends the supported duration, draw budget and optional coefficient spread. Ordinary settings retain `cube-motion/2`. The colliding bodies, timestep choices, solver, threshold and half-count smoothing are unchanged. Each run samples one uniform contact friction coefficient per trajectory within the user-specified symmetric range. The draw stays fixed and shared across all surfaces unless a separate base coefficient is supplied. A second seeded random stream leaves XY and yaw draws unchanged. A common coefficient is an assumption, not a calibrated material distribution.

No measured lift, tilt, audio, impact likelihood, automatic face recognition or trusted clock is implied. Unknown priors, scale error, aliasing and solver error can dominate. The new model ID is an out-of-support condition for models trained without it. The feature normalization remains duration divided by six for reproducibility. The default learning model has not been replaced.

## Single-point image tracking

Live defaults to `zncc17/1`. The opt-in `zncc17-guided/1` uses the same anchor and ambiguity thresholds. It searches the union of the original window and a projected window based on the two most recent accepted positions, scaled by frame intervals. Cap the interval ratio at two and center offset at 32 analysis pixels per axis. A new candidate must match back to within 1.5 pixels of the prior location in a bounded grayscale crop. Store the lower of forward and reverse scores. Failure stops measured acquisition. Optional return search remains separate. Motion guidance is disabled in two-mark mode.

Uniform patches, extreme lighting, repeating texture, rotation, occlusion, abrupt acceleration and a moving phone can still defeat either tracker. This is a local correlation tracker with a motion prior. No general optical flow, object segmentation, depth or object recognition is claimed. Test physical motion and power costs before promoting it.

## Experimental calibrated lid pose

The [camera guide](CAMERA_GUIDE.md) and [validation notes](SCIENTIFIC_VALIDATION.md) describe `checker-8x6/1`, `lid-ippe/1`, `pose-quadratic/1` and `corner-linear/1`. These deterministic geometry and signal processing models have no learned weights. Inputs are rear camera pixels, board and tag dimensions and timestamps. Outputs include raw detected corners, conditional rigid transforms, motion estimates, residuals and a local image-noise sensitivity example. The unit quaternion is authoritative at Euler singularities.

Use on a flat, rigid lid under even illumination. A larger paired target can provide more corners and a longer span but needs both codes. The single tag fits a smaller lid. The current print and test set covers ArUco 4×4 only. AprilTag family evaluation on the same hardware, partial-board estimation and markerless 3D remain open. Reprojection and local sensitivity cannot certify distance, confidence or velocity. Motion blur, incorrect scale, focus changes, camera motion and occlusion can defeat this model. No field outcomes, training data or predictive claims follow from the synthetic tests. The planar dice forecast is separate.

## 0.11.0 natural tracking, visible pips and spatial simulation

`texture-lk-ippe/1` tracks a user-measured rectangular region on a rigid lid. It uses manual corner registration, a feature mask, two-way optical flow, consensus geometry, calibrated pose candidates and a reference appearance check. A planar patch is required. Appearance correlation is a rejection diagnostic. Loss requires a new registration and a new recording. No metric result is available from an arbitrary unknown silhouette. The printed-marker sensitivity calculation does not apply to a projected outline.

`visible-pips/1` suggests counts for individually shown faces using grayscale contrast, projected quadrilaterals and a standard pip grid. It retains multiple candidate values if found. A person assigns the top, front and right faces, checks the arrangement and confirms the outcome. It cannot infer occluded sides or resolve die handedness by itself. Its classification fixtures are synthetic.

`cube-spatial/1` advances a population of plausible hidden die states in a closed straight-walled container following `cup-spatial/1`. It assumes a level stationary start, a fixed camera or stable table, rigid attachment, a flat base and a uniform sharp die. Alternative materials, geometry, start states, scale and placement are scenarios with user-selected ranges. The UI reports conditional regularized shares when at least 80% settle. Unknown calibration biases and observation errors may dominate. Sampling intervals do not cover contact-law errors. A second integration resolution is a diagnostic, never a basis for selecting a post-reveal answer.

Read [the guided protocol](SPATIAL_GUIDE.md) and [model validation](SCIENTIFIC_VALIDATION.md). The current engine uses prescribed motion. It neither observes a hidden face nor learns an empirical likelihood from the cup trajectory. No performance advantage, camera throughput or calibrated real-world confidence has been demonstrated.
