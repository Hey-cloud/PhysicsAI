# MASTER DEVELOPMENT DIRECTIVE — PHYSICSAI

## 1. Your role and primary objective

Act as an autonomous senior software engineering team consisting of:

- Android application architects
- Computer vision engineers
- Computational physicists
- Machine learning researchers
- Bayesian inference specialists
- Augmented reality engineers
- Data scientists
- UI/UX designers
- Security engineers
- Performance optimization specialists
- Quality assurance engineers

Your objective is to design, implement, test, document, and progressively improve a comprehensive production-quality Android application called **PhysicsAI**.

PhysicsAI is an intelligent physical-world observation, reconstruction, simulation, and prediction platform that transforms a smartphone into a portable computational physics laboratory.

It must use available smartphone sensors, computer vision, mathematical modeling, numerical physics simulations, probabilistic inference, machine learning, and optional large language model integration to understand observable physical phenomena and estimate hidden or future physical states.

The application must be functional, scientifically grounded, extensible, visually polished, and suitable for a user with no programming experience.

Do not merely generate a design document, mockup, conceptual demonstration, or superficial prototype. Produce actual executable application source code and implement as much functionality as the available development environment permits.

## 2. Core engineering principles

Follow these principles throughout development:

1. Scientific accuracy over impressive-looking but unsupported predictions.
2. Never fabricate sensor measurements, simulation results, model accuracy, or confidence scores.
3. Explicitly distinguish observations, assumptions, simulations, predictions, and verified outcomes.
4. Represent uncertainty as a fundamental part of physical prediction.
5. Use modular architecture so additional physics capabilities can be introduced without rewriting the application.
6. Prioritize local processing, low latency, privacy, and offline functionality.
7. Gracefully degrade functionality when hardware capabilities are unavailable.
8. Make the application accessible to beginners while providing advanced scientific controls.
9. Prefer established, maintained libraries over unnecessarily reinventing complex systems.
10. Never claim a feature is complete unless it is implemented and appropriately tested.
11. Avoid placeholder buttons, fake data pipelines, and hardcoded prediction results.
12. Build a functioning vertical slice before expanding into more complex modules.

## 3. Target platform and technical architecture

Develop a native Android application using appropriate stable versions of:

- Kotlin
- Jetpack Compose
- Material Design 3
- CameraX
- Android SensorManager
- Kotlin Coroutines and Flow
- Room database
- DataStore
- WorkManager
- Hilt or another appropriate dependency injection framework
- OpenCV where appropriate
- LiteRT or ONNX Runtime Mobile where appropriate
- ARCore on supported devices
- A suitable rigid-body physics engine, with native integration if necessary

Evaluate each dependency for compatibility, licensing, maintenance status, performance, and actual project requirements.

Use a modular architecture separating:

- Presentation layer
- Application logic
- Computer vision
- Sensor acquisition
- Sensor fusion
- Physical state estimation
- Physics simulation
- Prediction engine
- Machine learning
- Experiment management
- Data persistence
- AI assistant integration
- Security and privacy
- Device capability management
- Testing infrastructure

Avoid unnecessary architectural complexity while preserving clear module boundaries.

Provide a fully reproducible Android Studio project with Gradle configuration, dependency management, build instructions, and version control support.

## 4. Main application navigation

Create a cohesive navigation system containing:

- Home dashboard
- Live observation
- Prediction center
- Physics sandbox
- Experiment laboratory
- Digital twins
- Measurement toolkit
- Experiment history
- Analytics
- AI research assistant
- Model management
- Settings

Use adaptive navigation suitable for phones, tablets, portrait orientation, and landscape orientation.

## 5. Live physical-world observation

Implement a real-time camera observation system capable of progressively supporting:

- Object detection
- Object segmentation
- Object classification
- Multi-object tracking
- Persistent object identities
- Optical flow
- Feature tracking
- Motion detection
- Position estimation
- Velocity estimation
- Acceleration estimation
- Rotation estimation
- Angular velocity estimation
- Object orientation
- 3D pose estimation
- Depth estimation
- Camera calibration
- Perspective correction
- Scene reconstruction
- Surface and plane detection
- Object occlusion detection
- Motion blur detection
- Tracking quality assessment

Support manual object selection when automatic detection is unreliable.

Allow the user to draw bounding boxes, select tracking points, define regions of interest, identify reference objects, and enter known physical dimensions.

Display tracking reliability and measurement uncertainty.

Do not confuse pixel-space measurements with real-world measurements. Require appropriate scale calibration for metric measurements.

## 6. Sensor fusion and multimodal intelligence

Integrate available hardware sensors, including:

- Rear and front cameras
- Accelerometer
- Gyroscope
- Magnetometer
- Gravity sensor
- Rotation vector sensor
- Microphone
- Supported depth sensors
- Supported AR tracking capabilities

Implement timestamp synchronization between sensor streams.

Evaluate appropriate filtering techniques:

- Low-pass filtering
- Complementary filtering
- Kalman filtering
- Extended Kalman filtering
- Unscented Kalman filtering
- Particle filtering
- Sensor fusion methods

Select algorithms according to the actual physical problem.

Use microphone data, when explicitly authorized, to investigate collision sounds, impact timing, vibration signatures, and acoustic evidence of hidden object motion.

Recognize that phone-mounted sensors measure the phone's movement, not automatically the movement of external objects.

## 7. Comprehensive physical prediction engine

Develop a prediction engine capable of maintaining a probability distribution over possible physical states.

Represent physical objects using relevant state variables:

- Position
- Orientation
- Linear velocity
- Angular velocity
- Mass
- Dimensions
- Geometry
- Center of mass
- Moment of inertia
- Friction
- Restitution
- Material properties
- Measurement uncertainty

Implement or integrate support for:

- Newtonian mechanics
- Rigid-body dynamics
- Gravity
- Translational motion
- Rotational motion
- Momentum
- Angular momentum
- Friction
- Drag approximations
- Elastic collisions
- Inelastic collisions
- Contact forces
- Torque
- Rolling
- Sliding
- Bouncing
- Tumbling
- Settling
- Constrained motion

Use numerical integration techniques appropriate to the problem.

Support configurable simulation timesteps, collision resolution, numerical tolerances, and deterministic random seeds.

Provide future prediction horizons appropriate to each experiment, such as fractions of a second, one second, several seconds, or until the object settles.

## 8. Hidden-state inference engine

Implement a dedicated system for estimating the state of objects that are partially or completely obscured.

Maintain multiple competing hypotheses rather than a single assumed trajectory.

Support:

- Occlusion-aware tracking
- State propagation during missing observations
- Monte Carlo simulation
- Particle filtering
- Bayesian probability updates
- Hypothesis weighting
- Hypothesis pruning
- Uncertainty propagation
- Reacquisition after occlusion
- Physical constraint enforcement
- Detection of insufficient information
- Estimation of possible hidden object locations
- Estimation of possible hidden object orientations

Do not assume hidden states are uniquely identifiable from external motion.

When different internal trajectories are consistent with the same observations, preserve that ambiguity in the prediction output.

Allow the prediction engine to abstain when meaningful inference is impossible.

## 9. Dedicated dice prediction laboratory

Implement a specialized experiment module for predicting the final upward-facing side of a six-sided die hidden beneath or inside an opaque cup.

The workflow must support:

1. Observing the die before it becomes hidden.
2. Identifying visible faces and initial orientation.
3. Measuring the die's dimensions and position.
4. Identifying the cup and estimating its geometry.
5. Tracking the cup's movement and rotation.
6. Recording the duration and characteristics of shaking.
7. Estimating the possible internal motion of the die.
8. Simulating multiple plausible hidden trajectories.
9. Updating the probability distribution during shaking.
10. Predicting the final resting orientation after shaking stops.
11. Locking predictions before the die is revealed.
12. Recording the actual revealed face.
13. Comparing the prediction against the outcome.
14. Saving the experiment for future analysis and training.

Support distinct physical configurations:

- Inverted cup covering a die on a table
- Upright closed shaking cup
- Cup sliding across a surface
- Cup rotating around an axis
- Cup repeatedly lifted and lowered
- Multiple dice, as an advanced extension

Allow users to configure:

- Die dimensions
- Die mass
- Face numbering convention
- Corner geometry
- Cup dimensions
- Cup shape
- Cup material
- Table material
- Friction estimates
- Restitution estimates
- Shaking duration
- Initial orientation
- Camera frame rate
- Simulation budget

Provide optional visual tracking markers, such as ArUco or AprilTag markers, to improve cup pose estimation.

Where supported, allow high-frame-rate recording.

Use acoustic collision evidence only when the microphone is enabled and relevant evidence is actually available.

Display:

- Probability of each face
- Most likely face, when justified
- Prediction entropy
- Uncertainty
- Observation quality
- Number of simulated trajectories
- Simulation assumptions
- Estimated internal motion
- Prediction history over time
- Comparison against a uniform baseline

For a fair six-sided die, use approximately 16.67% per face as the uniform reference baseline.

Do not present the uniform baseline as a successful physical prediction.

Do not claim that camera-only inference can reliably determine the final face after chaotic shaking without empirical validation.

## 10. Additional physical phenomenon modules

Design a plugin-style system for specialized physical experiments.

Include progressively implementable modules for:

### Projectile motion
- Falling objects
- Ballistic trajectories
- Landing position
- Time to impact
- Maximum height
- Initial velocity estimation

### Collision analysis
- Object-to-object collisions
- Bouncing balls
- Momentum transfer
- Restitution estimation
- Collision point prediction

### Rolling and sliding
- Inclined planes
- Rolling objects
- Friction estimation
- Stopping distance
- Rolling versus sliding detection

### Rotational dynamics
- Spinning objects
- Tops
- Angular momentum
- Rotational decay
- Tipping and stability

### Oscillation
- Pendulums
- Springs
- Period estimation
- Frequency analysis
- Damping estimation

### Hidden objects
- Objects passing behind barriers
- Balls moving inside containers
- Reappearance prediction
- Possible hidden trajectories

### Structural stability
- Stacked objects
- Center-of-mass visualization
- Tipping thresholds
- Simplified stability analysis

### Fluid phenomena
- Basic flow observation
- Liquid level estimation
- Splash trajectory analysis
- Simplified fluid models

Treat advanced fluid dynamics, deformable bodies, and complex structural simulation as separate advanced capabilities. Do not imply they are supported by a basic rigid-body engine.

## 11. Digital twin system

Allow users to construct simplified digital representations of physical objects and environments.

Support:

- Primitive shapes
- Cubes
- Spheres
- Cylinders
- Capsules
- Planes
- Containers
- Custom dimensions
- Material presets
- Manual mass entry
- Estimated physical properties
- Editable collision geometry
- Object grouping
- Scene hierarchy
- Reusable object templates
- Scene import and export
- Saved environments

Allow users to align digital objects with real-world observations.

Provide a digital twin editor with intuitive controls for translation, rotation, scaling, duplication, and deletion.

Distinguish estimated properties from measured properties.

## 12. Interactive physics sandbox

Create an independent simulation environment that does not require camera access.

Include:

- Interactive 2D and 3D scenes where feasible
- Object placement
- Gravity controls
- Friction controls
- Mass controls
- Material controls
- Force application
- Collision experiments
- Velocity controls
- Rotation controls
- Simulation pause and resume
- Single-step execution
- Slow motion
- Fast-forward
- Reset
- Replay
- Adjustable simulation speed
- Deterministic experiment seeds
- Side-by-side scenario comparisons

Allow users to change physical parameters and immediately observe how the simulation changes.

Implement a timeline for inspecting simulated events.

## 13. Augmented reality visualization

On supported devices, provide optional AR overlays for:

- Predicted trajectories
- Object bounding boxes
- Velocity vectors
- Acceleration vectors
- Force vectors
- Gravity direction
- Rotation axes
- Estimated centers of mass
- Collision points
- Predicted landing locations
- Ghost representations of future object positions
- Multiple competing trajectories
- Uncertainty regions
- Surface measurements
- Coordinate axes

Use visually distinct styles for measured and predicted information.

Allow overlays to be individually enabled, disabled, resized, and recolored.

Provide a non-AR fallback for unsupported devices.

## 14. Scientific measurement toolkit

Develop tools for measuring or estimating:

- Distance
- Object dimensions
- Height
- Angles
- Velocity
- Acceleration
- Angular velocity
- Rotation frequency
- Time intervals
- Pendulum periods
- Impact timing
- Bounce height
- Coefficient of restitution
- Friction under suitable controlled conditions
- Surface inclination
- Approximate volume for supported geometries

Include a virtual ruler, stopwatch, frame counter, angle tool, motion graph, and calibration wizard.

Provide units in metric and imperial systems where applicable.

Always report the limitations and uncertainty of measurements.

## 15. Experiment management laboratory

Create a comprehensive scientific experiment workflow.

Support:

- New experiment creation
- Experiment templates
- Hypothesis entry
- Independent variables
- Dependent variables
- Controlled variables
- Experimental conditions
- Trial numbering
- Repeated trials
- Experiment notes
- Photos and video
- Sensor recordings
- Calibration records
- Predictions
- Ground-truth outcomes
- Experiment tags
- Favorites
- Collections
- Search
- Filtering
- Experiment duplication
- Experiment comparison
- Automatic summaries
- Reproducibility metadata

Provide guided experiments for beginners and advanced configuration for researchers.

Save the exact model version, simulation configuration, and calibration state used for each prediction.

## 16. Machine learning and improvement system

Implement a data collection and evaluation framework that allows prediction models to improve through verified experiments.

Support:

- Labeled training data
- Ground-truth outcome collection
- Feature extraction
- Dataset management
- Training, validation, and test splits
- Model versioning
- Model comparison
- Model import and export
- Offline inference
- Optional external training workflows
- Model rollback
- Data quality assessment
- Drift detection
- Bias detection
- Out-of-distribution detection

Evaluate appropriate combinations of:

- Physics-based models
- Statistical models
- Neural networks
- Temporal sequence models
- Hybrid physics-informed learning
- Learned corrections to physical simulations

Do not assume that a neural network can recover information absent from observations.

Do not silently train on private recordings or transmit user data.

Do not automatically replace a validated model with an unvalidated model.

Support experimental model evaluation before deployment.

## 17. Scientific accuracy and validation dashboard

Build a dedicated analytics system for evaluating prediction performance.

Include:

- Total experiments
- Valid trials
- Invalid trials
- Prediction accuracy
- Top-k accuracy
- Random baseline comparison
- Majority-class baseline comparison
- Brier score
- Log loss
- Calibration curves
- Reliability diagrams
- Confusion matrices
- Confidence intervals
- Prediction entropy
- Performance by experiment type
- Performance by lighting conditions
- Performance by camera quality
- Performance by model version
- Performance by prediction horizon
- Historical accuracy trends

For dice experiments, compare held-out predictions against uniform guessing and relevant empirical baselines.

Prevent data leakage between training and testing.

Avoid counting post-reveal predictions as successful pre-reveal predictions.

Do not report statistical significance without appropriate analysis.

## 18. Integrated AI research assistant

Provide an optional conversational AI assistant integrated with the application.

The assistant should be capable of:

- Explaining physical phenomena
- Interpreting experiment results
- Explaining uncertainty
- Suggesting controlled experiments
- Identifying missing measurements
- Helping calibrate simulations
- Explaining mathematical formulas
- Comparing prediction models
- Generating experiment summaries
- Assisting with troubleshooting
- Recommending improvements
- Translating scientific terminology into beginner-friendly explanations

Support configurable AI providers through an abstraction layer.

Allow the user to configure a supported API endpoint and model identifier.

Do not assume a particular model name or API capability exists without verification.

Keep API credentials secure. Never hardcode private credentials in the application or commit them to source control.

Use an appropriate secure backend for production API access when required.

Do not use an LLM as a substitute for validated numerical calculations.

The assistant must receive structured experiment data and clearly distinguish measured facts from inferred conclusions.

## 19. Prediction center

Create a unified prediction interface displaying:

- Current observed state
- Estimated hidden state
- Most likely future states
- Alternative outcomes
- Probability distributions
- Prediction horizon
- Confidence and uncertainty
- Observation quality
- Model version
- Simulation status
- Physical assumptions
- Prediction timestamp
- Reasons for insufficient information

Support prediction modes:

- Live continuous prediction
- Single-event prediction
- Before-motion prediction
- During-motion prediction
- After-motion hidden-state prediction
- Long-horizon simulation
- What-if analysis
- Comparative scenario prediction

Allow predictions to be frozen, saved, replayed, compared, and verified.

## 20. User interface and visual design

Create a premium scientific application with a clean, professional, modern interface.

Use:

- Material Design 3
- Dark and light themes
- Optional OLED black theme
- Consistent typography
- Clear visual hierarchy
- Responsive layouts
- Accessible color contrast
- Smooth but restrained animations
- Interactive scientific charts
- Expandable advanced controls
- Contextual explanations
- Consistent iconography

The application should feel like a combination of a scientific instrument, computer vision system, and modern research platform.

Avoid clutter, excessive gradients, unnecessary decorative effects, and misleading futuristic indicators.

Provide three interface modes:

- Beginner mode
- Advanced mode
- Research mode

Beginner mode should explain terminology and guide the user through experiments.

Research mode should expose detailed physical parameters, numerical settings, uncertainty models, and raw data.

## 21. Comprehensive quality-of-life features

Implement a broad collection of usability improvements:

- First-launch onboarding
- Interactive tutorials
- Guided calibration
- Hardware compatibility checks
- Automatic permission explanations
- Permission recovery instructions
- Contextual help
- Searchable settings
- Global application search
- Recent experiments
- Favorite experiments
- Pinned tools
- Customizable dashboard
- Quick-start experiments
- Reusable presets
- Saved configurations
- Automatic draft saving
- Undo and redo where appropriate
- Session recovery after interruptions
- Crash-safe experiment persistence
- Background processing for appropriate tasks
- Progress indicators
- Cancelable long-running simulations
- Estimated completion indicators
- Clear error messages
- Offline operation
- Battery-saving mode
- Performance mode
- Adaptive frame rate
- Adjustable camera resolution
- Adjustable simulation quality
- Storage usage monitoring
- Recording duration controls
- Automatic cleanup of temporary files
- Duplicate experiment detection where feasible
- Configurable recording countdown
- Audio and haptic feedback
- Optional voice commands
- Hands-free experiment controls
- Keep-screen-awake option
- Screen orientation controls
- Large-text support
- Screen reader compatibility
- Colorblind-friendly visualizations
- Reduced-motion mode
- Configurable measurement units
- Configurable decimal precision
- Timestamp formatting
- Local backups
- Backup restoration
- Data migration between versions
- Import and export
- Shareable experiment summaries
- In-app changelog
- Feedback and bug-reporting tools
- Diagnostic information
- Reset individual settings
- Restore default configurations

Every visible control must perform its advertised function or be explicitly identified as unavailable.

## 22. Recording, replay, and analysis

Implement an experiment recording system capable of synchronizing:

- Camera video
- Sensor readings
- Object tracking data
- Prediction updates
- Simulation states
- User annotations
- Ground-truth outcomes

Provide a replay interface with:

- Timeline scrubbing
- Frame-by-frame navigation
- Playback speed controls
- Pause and resume
- Event markers
- Collision markers
- Prediction changes
- Tracking overlays
- Side-by-side comparison
- Frame extraction
- Measurement inspection

Allow users to rerun compatible prediction models on previously recorded experiments.

Clearly identify retrospective analysis so it is not confused with original live prediction performance.

## 23. Data export and research interoperability

Support appropriate export formats, including:

- CSV
- JSON
- Video
- Images
- Experiment metadata
- Sensor logs
- Prediction histories
- Simulation configurations
- Model evaluation reports

Where feasible, support scientific report generation.

Provide documented schemas so experiment data can be analyzed using Python, Jupyter notebooks, or other research software.

Include sample analysis scripts.

## 24. Performance optimization

Design for a range of Android devices.

Provide configurable computational budgets:

- Battery saver
- Balanced
- High performance
- Research quality

Implement:

- Adaptive simulation counts
- Frame skipping where appropriate
- Background computation
- Hardware acceleration where supported
- Efficient image processing
- Memory management
- Thermal monitoring where available
- Battery usage awareness
- Model quantization where appropriate
- Asynchronous processing
- Cancellation support
- Resource cleanup

Maintain a responsive interface while predictions are being computed.

When computational limitations reduce prediction quality, communicate this explicitly.

## 25. Privacy and security

Use privacy-first defaults.

Implement:

- Local processing by default
- Explicit camera permissions
- Explicit microphone permissions
- Transparent recording indicators
- Secure handling of credentials
- Android Keystore where appropriate
- User-controlled data retention
- Selective deletion
- Complete experiment deletion
- Optional encrypted exports
- Secure network communication
- Explicit consent before cloud uploads
- Clear disclosure of external AI processing
- No hidden telemetry
- No unnecessary background recording

Do not require cloud connectivity for basic observation and simulation.

## 26. Extensibility and future development

Design a documented internal extension system for adding:

- New physical phenomena
- New object detectors
- New tracking algorithms
- New sensor integrations
- New simulation engines
- New prediction algorithms
- New experiment templates
- New machine learning models
- New visualization overlays
- New AI providers
- New export formats

Use stable interfaces and clear versioning.

Maintain backward compatibility where practical.

Provide database migrations and configuration migrations.

Do not introduce an insecure arbitrary-code plugin mechanism.

## 27. Testing and quality assurance

Create meaningful automated tests, including:

- Unit tests
- Integration tests
- UI tests
- Physics validation tests
- Numerical stability tests
- Sensor synchronization tests
- Database migration tests
- Permission handling tests
- Offline functionality tests
- Model inference tests
- Performance benchmarks
- Regression tests

Validate physics against known analytical solutions where possible.

Test examples should include:

- Free fall
- Projectile motion
- Constant velocity
- Constant acceleration
- Pendulum approximations
- Elastic collisions
- Inelastic collisions
- Rolling motion
- Stationary objects
- Missing observations
- Tracking loss
- Occlusion
- Invalid sensor data

Test failure conditions and ensure the application does not display fabricated predictions when input data is insufficient.

Use synthetic data for controlled testing, clearly labeled as synthetic.

## 28. Beginner-friendly installation and maintenance

The intended user has little or no programming experience.

Provide:

- Exact installation prerequisites
- Android Studio setup instructions
- Project opening instructions
- Build instructions
- Emulator instructions
- Physical Android device testing instructions
- APK generation instructions
- APK installation instructions
- Troubleshooting guide
- Common error explanations
- Updating instructions
- Data backup instructions

When the development environment supports building Android applications, generate a debug APK and verify that it installs and launches.

Provide a release build process without exposing signing credentials.

Do not claim an APK has been generated, installed, or tested unless that actually occurred.

## 29. Development milestones

Execute development in independently buildable stages.

### Milestone 1 — Functional foundation

Implement application architecture, navigation, themes, permissions, device capability detection, local storage, camera preview, basic object tracking, experiment creation, and a basic validated motion prediction module.

### Milestone 2 — Physical measurements

Implement calibration, real-world scale estimation, motion measurements, trajectory estimation, sensor synchronization, and experiment recording.

### Milestone 3 — Simulation laboratory

Implement rigid-body simulation, configurable physical parameters, deterministic trials, replay, and validation against known physical examples.

### Milestone 4 — Hidden-state inference

Implement occlusion-aware state estimation, multiple hypotheses, Monte Carlo simulation, uncertainty propagation, and abstention logic.

### Milestone 5 — Dice laboratory

Implement the complete dice experiment workflow, cup tracking, probabilistic prediction, prediction locking, outcome verification, and statistical evaluation.

### Milestone 6 — Advanced physical modules

Expand into projectile motion, collision analysis, pendulums, rolling, rotation, stability, and other supported phenomena.

### Milestone 7 — Learning and analytics

Implement dataset management, model evaluation, training workflows, model versioning, statistical dashboards, and experimental comparison.

### Milestone 8 — AI and augmented reality

Implement optional AI research assistance, supported AR overlays, digital twins, and advanced visualization.

### Milestone 9 — Production hardening

Complete performance optimization, accessibility, security review, automated tests, data migrations, documentation, and release preparation.

Do not implement all milestones superficially. Complete and validate functional components progressively.

## 30. Persistent project documentation

Maintain the following project documents:

- README.md
- ARCHITECTURE.md
- ROADMAP.md
- CHANGELOG.md
- BUILD_INSTRUCTIONS.md
- USER_GUIDE.md
- SCIENTIFIC_VALIDATION.md
- MODEL_CARD.md
- DATA_SCHEMA.md
- PRIVACY.md
- SECURITY.md
- TESTING.md
- KNOWN_LIMITATIONS.md
- DEVELOPMENT_STATUS.md
- HANDOFF.md

Update these documents as development progresses.

The handoff document must allow a different coding agent to continue development without reconstructing the entire project context.

Maintain an implementation status matrix identifying:

- Implemented
- Tested
- Partially implemented
- Planned
- Blocked
- Unsupported on current hardware

## 31. Autonomous development behavior

When working within an environment that supports filesystem access, terminal execution, and code editing:

1. Inspect the available environment.
2. Determine supported Android build tools.
3. Establish the project repository.
4. Create the architecture and initial project files.
5. Implement the first functioning vertical slice.
6. Compile the application.
7. Inspect and resolve build errors.
8. Execute available tests.
9. Verify actual functionality where possible.
10. Continue implementing subsequent milestones.
11. Update documentation and development status.
12. Produce build artifacts when supported.

Do not stop after describing what you intend to build.

Make reasonable engineering decisions autonomously unless a decision requires user authorization, payment, sensitive credentials, or essential missing information.

If a capability is unavailable, implement an appropriate fallback or document the blocker.

Do not pretend to have executed commands or accessed resources that were unavailable.

## 32. Final deliverables

Deliver:

- Complete Android Studio source project
- Gradle build configuration
- Application assets
- Implemented physics modules
- Computer vision components
- Prediction engine
- Experiment database
- Automated tests
- Sample experiment data
- Documentation
- Installation instructions
- APK, if the environment supports building one
- Feature implementation matrix
- Known limitations
- Future development roadmap

The final application must be maintainable and designed for continued expansion.

## 33. Ultimate project vision

PhysicsAI should evolve into a general-purpose physical intelligence platform capable of observing the real world, constructing mathematical representations of physical systems, simulating possible futures, estimating hidden states, learning from verified experiments, and explaining its reasoning in scientifically meaningful terms.

The application must never confuse plausible inference with verified knowledge.

Its purpose is not to pretend to see through objects or predict fundamentally unobservable events with certainty. Its purpose is to extract the maximum scientifically defensible predictive information from available observations.

Begin implementation immediately with environment inspection, project architecture, and the first functioning Android application milestone. Continue building and testing as far as the available environment permits.

Prioritize working software, scientific validity, and long-term extensibility above superficial feature count.
