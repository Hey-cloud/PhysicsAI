# Delivery roadmap

Follow MASTER_SPEC.md §29. Keep each increment runnable, scientific and independently testable.

1. **Foundation**. Preserve the current build, navigation, local journal and supported camera controls. Expand device coverage and test uninterrupted and interrupted real-world recordings.
2. **Measurement**. Validate camera scale and aligned phone readings on multiple devices. Report timing and calibration error bounds. Add reference checks, drift detection, controlled recording, calibration reuse only when geometry matches, and explicit units.
3. **Simulation**. The analytical projectile and two-disk collision model support replay. Improve simultaneous-contact stability, add convergence studies and compare candidate rigid-body engines before integrating new shapes or 3D.
4. **Hidden state**. Design an occlusion benchmark. Propagate multiple hypotheses, quantify uncertainty and preserve the option to abstain. Do not reuse the single-template match score as a probability.
5. **Dice**. Implement pre-reveal locking, outcome entry and held-out scoring before evaluating motion-based inference. A fair die's one-sixth per face is a reference distribution only.
6. **Physical modules**. Extend the projectile work with bounce, rolling, pendulum, rotation and stability modules. Give each a domain of validity and analytical regression suite.
7. **Learning and analytics**. Version datasets, split by independent trial, compare baselines, check for leakage and retain model rollback. No private data leaves the device by default.
8. **AI and AR**. Evaluate hardware and consented provider designs independently. Keep mathematical results in tested code. Digital twins and overlays require calibrated geometry.
9. **Release hardening**. Add tested migrations and recovery, accessible large-text and TalkBack checks, thermal and battery benchmarks, security and license review, modern Android compatibility tests, signing and release automation.

Implement planned destinations only with usable content. Update DEVELOPMENT_STATUS.md after verification.
