# Prospective single-die field protocol, draft 1

This is a template for a preregistration. No physical trials, approved sample size, registered study or accuracy result are claimed. Freeze a dated copy, operator instructions and analysis code before collecting the final set. Store all records outside Git.

## 1. Define the experiment

- Test one numbered sharp cube and a level fixed-table cover or a closed, level moving-bottom container. Separate the two conditions. Exclude lift, tilt, open edges and unmeasured yaw from the supported model. Study those separately as stress cases with an expected abstention.
- Before acquisition, define session boundaries, numbers of operators, devices, surfaces and motion blocks, allowable calibration error, measurement method, intended independent session count, stopping rule and confidence level. Justify the number of sessions from an independent pilot and desired precision for paired mean Brier differences. The app's minimum fit count is a software guard.
- Assign session IDs before the first trial. Group all repeated captures, duplicates and derived tracks of one event together. Reserve whole future sessions for final evaluation. Separate apparatus and operators across splits if claiming transfer. Train on earlier training sessions only. Tune on separate validation sessions. Freeze the solver, tracker, seed policy, priors, model digest, trial budget, rejection rules and scoring code before any test reveal. The in-app chronological report alone cannot enforce these splits.

## 2. Calibrate and blind

1. Mount the phone securely overhead. Record the camera, resolution, orientation, plane height and illumination. Place a measured scale at lid height. Check an independent ruler at the center and corners and compare tracked displacements with known stops. Repeat after movement. Check two-marker yaw against a protractor. Document misses, bias, RMS, worst error, timing gaps and reference tolerances.
2. Independently measure internal dimensions, mass and die edge. Use separate sliding and bounce calibrations for material estimates. Document method, surface and uncertainty. Do not infer coefficients by fitting final test faces.
3. For transparent-container validation, mask the die from the prediction camera and operator. Use opaque backing around exterior markers and a separately positioned reference camera with a clear view inside. Check that no die pixels, reflections or reveal annotations enter either tracker patch. If masking cannot be verified, label the run exploratory. Use independent sync events before and after the trial to estimate offset and drift. Keep the reference stream inaccessible until locking.
4. Use a second observer to annotate internal position, visible orientation, collision times and face from the reference stream. Mark uncertain frames missing. Check inter-observer agreement on a predefined subset. Compare only identifiable quantities in common coordinates and time intervals. Never treat the first simulated path as observed truth.

## 3. Run and retain every attempt

Create a local field note **before** each attempt. Give it a pseudonymous session and trial number and assign its condition from a pre-randomized schedule. Include device group, apparatus, surface, light, operator group, calibration, planned intensity, starting faces and eligibility. Include stationary controls, translations, measured turns, and safe low, moderate and high intensity blocks. Keep unsafe or unsupported conditions out of confirmatory forecasts.

Track the center, optionally a second mark, stop after holding still and save. Record source and lock references, model, settings and timing. Keep the die covered until the saved lock is visible. Then reveal once, record the actual face and resolve discrepancies using the blinded independent record. Append corrections with original label, reason, reviewer and time. Preserve original locks. Use a new linked note for every failed, abandoned, duplicate, late, ambiguous, unsupported or missing-outcome trial. Do not replace trials to reach a desired score. Phone clocks and manual acknowledgements cannot prove concealment.

## 4. Analyze once

- Primary comparison is the paired difference in mean multiclass Brier loss against uniform on common eligible prospective outcomes. Report scheduled, attempted, failed, unsupported, abandoned, withheld, locked, revealed and scored totals. Report both coverage over attempts and accuracy conditional on eligibility. Show sensitivity to missing outcomes and differing coverage.
- Compare uniform, training-only smoothed frequency, first-face persistence, frozen physics versions and any frozen learning-only or hybrid candidate on the same rows. Persistence is a top-one comparator unless a full probability rule was registered. Never substitute a rolling history that includes test outcomes for a frozen frequency baseline.
- Also report log loss, prediction entropy, top-one and top-two with boundary ties excluded and denominators shown, reliability by confidence bin, calibration error, confusion matrices with ambiguous predictions retained and coverage curves at prespecified thresholds. Break down by session, device, apparatus, operator, lighting and motion. Use session-cluster resampling for intervals when enough independent sessions exist. Per-draw Wilson intervals describe simulation sampling only.
- Record rate, ensemble and material sensitivity replays separately. Do not pick the best setting after reveal. Publish all prespecified comparisons, null results, exclusions and deviations. A good synthetic replay or a favorable single session does not establish predictive skill.
