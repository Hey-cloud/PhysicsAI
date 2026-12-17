# Delivery roadmap

Follow MASTER_SPEC.md §29. Keep each increment runnable, scientific and independently testable.

1. **Foundation**. Preserve the current build, navigation, local journal and supported camera controls. Expand device coverage and test uninterrupted and interrupted real-world recordings.
2. **Measurement**. Check the fixed-plane scale, tap error bounds and synchronized phone readings against independent measurements on physical devices. Add drift detection, crash recovery and calibration reuse only when scene geometry matches.
3. **Simulation**. Extend the two-to-six-disk model's coupled-contact checks to frictional stacks, varied masses and dense scenes. Investigate energy drift, convergence and general rigid-body libraries before adding other shapes and 3D.
4. **Hidden state**. Evaluate sequential returns against independently annotated physical recordings including non-returns. Measure identity swaps, abstention and sensitivity to priors. Test image-based orientation measurements separately from manual bounds.
5. **Dice**. Validate the sliding square and round covers with synchronized, independently observed physical rolls. Evaluate numerical convergence, centered starting poses, shape and contact uncertainty, and scoring completeness. Add measured cup rotation, rounded edges, lift, tapered containers or multiple dice only with an appropriate solver, pose evidence and regression tests.
6. **Physical modules**. Extend the projectile work with bounce, rolling, pendulum, rotation and stability modules. Give each a domain of validity and analytical regression suite.
7. **Learning and analytics**. Version datasets, split by independent trial, compare baselines, check for leakage and retain model rollback. No private data leaves the device by default.
8. **AI and AR**. Evaluate hardware and consented provider designs independently. Keep mathematical results in tested code. Digital twins and overlays require calibrated geometry.
9. **Release hardening**. Add tested migrations and recovery, accessible large-text and TalkBack checks, thermal and battery benchmarks, security and license review, modern Android compatibility tests, signing and release automation.

Implement planned destinations only with usable content. Update DEVELOPMENT_STATUS.md after verification.
