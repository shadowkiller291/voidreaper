# VoidReaper animation rework

## Goal

Create a self-contained two-handed scythe moveset for Minecraft 1.20.1, Forge 47.4.x, Epic Fight 20.15.5 and EDP 2.5.6.

Weaponmaster / Weapons of Miracles is a reference source only. VoidReaper must not require WOM at runtime because the user's current WOM installation crashes Minecraft.

## Antitheus source inspection

The supplied Weapons of Miracles 2.0.171 JAR contains Antitheus animation resources under `assets/wom/animmodels/animations/biped/`.

The main animation JSON files contain three top-level sections:

- `vertices`: skinned mesh vertex data (positions, UVs, normals, indices and skin weights)
- `armature`: joint definitions and hierarchy
- `animation`: per-joint transform tracks

The Antitheus animation skeleton has 20 tracks/joints:

`Root, Thigh_R, Leg_R, Knee_R, Thigh_L, Leg_L, Knee_L, Torso, Chest, Head, Shoulder_R, Arm_R, Hand_R, Tool_R, Elbow_R, Shoulder_L, Arm_L, Hand_L, Tool_L, Elbow_L`.

| Source animation | Duration | Total keyframes |
| --- | ---: | ---: |
| antitheus_auto_1 | 2.50 s | 317 |
| antitheus_auto_2 | 2.00 s | 126 |
| antitheus_auto_3 | 1.90 s | 303 |
| antitheus_auto_4 | 1.90 s | 757 |
| antitheus_agression | 2.00 s | 215 |
| antitheus_guillotine | 2.00 s | 228 |
| antitheus_idle | 11.00 s | 334 |
| antitheus_walk | 0.80 s | 94 |
| antitheus_run | 0.5333 s | 108 |
| antitheus_ascended_deathfall | 1.50 s | 201 |

These counts and durations were read from the supplied JAR. They describe the source files, not a finished VoidReaper animation.

## Important compatibility finding

The Antitheus files are WOM animmodel resources, not Epic Fight's generic data-driven innate-skill JSON format. They include mesh/armature payloads in addition to keyframe transforms. Copying them into the VoidReaper namespace or renaming their resource IDs would not make them load without the WOM animation loader.

Therefore:

- Do not add a runtime dependency on `wom:`.
- Do not point VoidReaper's weapon capability or innate skill at `wom:` animation IDs.
- Do not package WOM's original animation JSON or Antitheus model assets in the released mod.
- Treat the supplied animations as motion references and recreate the choreography for Epic Fight 20.15.5 using an independently supported animation pipeline.

## VoidReaper choreography target

The intended combo is a new sequence, not a renamed Antitheus moveset:

1. Broad horizontal opening sweep.
2. Reversed rising cut.
3. Pivoting circular sweep with a clear recovery pose.
4. Heavy descending finisher.
5. A separate original innate skill with its own anticipation, active frames, impact and recovery.

The idle / walk / run weapon poses must also be authored or selected from Epic Fight-native resources. Hit windows, colliders, trails, and sound cues must be tuned separately from the animation poses.

## Current implementation status

- Source archive inspected; Antitheus animation structure and timing catalogued.
- No WOM animation resource has been copied into runtime assets.
- No new Epic Fight-native animation class or resource has been registered yet.
- The current weapon capability still contains WOM identifiers and must be migrated before the mod can be considered WOM-independent.
- The animation conversion path must be validated against Epic Fight 20.15.5 / EDP 2.5.6 before writing runtime resource IDs.
