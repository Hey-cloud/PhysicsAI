# Delivery roadmap

Follow MASTER_SPEC.md §29. Keep each increment runnable, scientific and independently testable.

1. **Foundation**. Preserve the current build, navigation, local journal and supported camera controls. Expand device coverage and test uninterrupted and interrupted real-world recordings.
2. **Measurement**. Check the fixed-plane scale, tap error bounds, tracking quality and synchronized phone readings against independent measurements on physical devices. Stress-test draft recovery. Add camera drift detection and allow calibration reuse only when the scene geometry matches.
3. **Simulation**. Extend the two-to-six-disk model's coupled-contact checks to frictional stacks, varied masses and dense scenes. Investigate energy drift, convergence and general rigid-body libraries before adding other shapes and 3D.
4. **Hidden state**. Evaluate sequential returns against independently annotated physical recordings including non-returns. Measure identity swaps, abstention and sensitivity to priors. Test image-based orientation measurements separately from manual bounds.
5. **Dice**. Compare measured two-marker pose and paired outcomes to independently observed physical rolls. Investigate timing, aliasing, contact sensitivity, rounded edges, tilt and measured lift. Test multi-die contact before adding multiple dice.
6. **Physical modules**. Validate nine Mechanics models, spectral peaks and paired wheel slip against independent observations. Extend the top to include nutation, measure jet contraction and drag, and compare float estimates with volume measurements.
7. **Learning and analytics**. Collect independent, consented chronological test sets for the offline dice workflow. Measure calibration and changes across devices, lighting, vessels and operators. Compare frozen versions on the same future trials. Investigate robust dataset import and additional model families after obtaining adequate evidence.
8. **AI and AR**. Field-test four-corner estimates under perspective, distortion, movement and tap noise. Evaluate question matching on consented paraphrases. World anchors, depth, group contact simulation and remote provider consent remain open.
9. **Release hardening**. Extend the tested Room v3 draft rollback and reopen coverage to hard power loss and disk exhaustion. Test TalkBack and thermal behavior on real hardware, audit dependencies and licenses, check current store requirements and prepare signing and distribution separately.

Implement planned destinations only with usable content. Update DEVELOPMENT_STATUS.md after verification.

## Next-generation work after 0.10.0

Use [the source audit](AUDIT_FINDINGS.md) and [camera validation gates](SCIENTIFIC_VALIDATION.md). Test the current checkerboard, single lid and paired strip with known distances, angles and rates. Compare ArUco and AprilTag families on the same optics. Measure marker rejection under blur, verify physical lens changes, rolling shutter, static drift, partial visibility, false locks, timestamp discontinuity, latency, battery and heat. Benchmark sensitivity coverage against independent measurements. Compare multi-feature tracking with the existing planar modes before enabling markerless pose or visible die recognition.

Run the [field protocol](FIELD_PROTOCOL.md) with independent sessions, failed-attempt records and blinded transparent reference measurements. Evaluate alternative contact engines and likelihoods against those observations. Require evidence before live hidden-state weighting, synchronized microphone capture, automated outcome labels or model promotion. Further work includes profiles, hands-free repeat trials, richer replay, accessible interface modes and recovery beyond position drafts.
