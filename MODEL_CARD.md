# Model card

| Component | Version | Inputs | Outputs |
| --- | --- | --- | --- |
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

Core simulations do not learn from stored outcomes. Optional learning studies use dice-correction/1 and only explicit training actions. They fit a regularized multiclass correction to original face shares using the starting face, shape, support, speed and duration. They do not use camera imagery, external training or network services. The selected version and coefficients are included in the saved JSON. Synthetic examples are separate exercises. See SCIENTIFIC_VALIDATION.md for data exclusions, limitations and evaluation procedures.

An optional second forecast is available for later cup recordings from an earlier recorded study. The app rejects examples, withheld forecasts, unsupported vessel and simulation combinations and values outside the training speed or duration range. These checks cannot detect every change of conditions. Version-specific Brier scores cover just the matched trials selected by the user.

The cube model requires known initial alignment and level motion. It ignores edge rounding, manufacturing bias, flex, air drag, tilt and error in the prescribed motion. Rotation uses pairs of lid marks or practice inputs. Vertical shaking uses synthetic practice inputs only. A finer time step materially changed the example distribution. There is no validated advantage over chance.

Changing an equation, threshold, units or sampling policy requires review of the model version and saved record compatibility. Preserve the original forecast alongside any future retrospective estimates.
