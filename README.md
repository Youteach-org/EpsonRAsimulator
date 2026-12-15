# Epson RA Simulator

Android-first educational simulator for learning Epson industrial robot motion, teaching points, end effectors and programming through an intuitive 3D interface.

> Project status: local Android training simulator. Direct connection from Epson RC+ to Android as an Epson controller is the required integration target and is **not implemented**. See [current compatibility findings](docs/superpowers/reports/2026-12-15-direct-controller.md).

## Vision

The app is not intended to clone Epson RC+. Its purpose is to make robot behavior easy to understand visually before a learner works with a real robot.

Core ideas:
- interactive 3D robot;
- direct touch manipulation of the TCP;
- joint and Cartesian jog modes;
- inverse kinematics (IK);
- ghost preview before simulated moves;
- teach points / point table;
- programmable simulated sequences;
- modular real-world tools and end effectors;
- learning exercises;
- required integration target: RC+ detects and controls Android directly as a robot controller, without changing the user's program. The discarded read-only desktop bridge experiment does not meet this target.

## Planned tool modules

- two-finger gripper;
- vacuum gripper;
- robotic hand;
- welding torch;
- custom tool definition;
- future sensor/process modules.

Tools are functional simulation modules, not decorative models. Each tool can define its own TCP, collision volume, state, commands and process behavior.

## Safety boundary

The first product is simulation-only. Any future control of physical equipment must be implemented as a separate, explicitly enabled subsystem with independent safety requirements. See [docs/SAFETY-BOUNDARY.md](docs/SAFETY-BOUNDARY.md).

## Documentation

- [Master plan](docs/MASTER-PLAN.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Accessory system](docs/ACCESSORIES.md)
- [Interaction model](docs/INTERACTION.md)
- [Development roadmap](docs/ROADMAP.md)
- [Project decisions](docs/DECISIONS.md)
- [Safety boundary](docs/SAFETY-BOUNDARY.md)

## Initial Android baseline

- Android / Kotlin
- Jetpack Compose
- Material 3
- SceneView + Filament for 3D
- modular simulation/domain layer independent of UI

The exact Epson robot model will be added as robot-definition data once identified.
