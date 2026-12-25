# VoidReaper - animation handoff

This folder contains the custom Epic Fight animation resources for the Void Scythe.

## Design rules

- The Void Scythe must have its own moveset. Do not copy Antitheus animation files or identifiers.
- Epic Fight is the combat foundation. Weapons of Miracles is a study/reference only and must not become a required runtime dependency.
- Keep the scythe mesh as the weapon model. Animate the Epic Fight biped/player rig; do not build a second character rig for the weapon.
- The model is considered approved. Do not remodel the scythe as part of animation work unless the project owner explicitly asks.
- Preserve clean anticipation, impact and recovery phases. Combo transitions must not snap or teleport the arms/body.

## Required holding pose

The idle/holding pose is a defining part of the weapon:

- Hold the scythe behind the character, not upright in front like a sword.
- The blade points upward.
- The shaft angles backward behind the shoulder/body.
- The grip must look deliberate and stable, with both hands used if the final Epic Fight weapon style requires it.
- The weapon must remain aligned with the hands during idle, walk and run.
- Do not solve this only by changing the inventory icon. The in-world third-person holding pose is required; first-person positioning is a separate pass.

## Planned animation set

Suggested resource IDs (final file format and JSON schema must match the installed Epic Fight 20.15.5 / EDP 2.5.6 versions):

### Locomotion
- `voidscythe:biped/living/void_idle`
- `voidscythe:biped/living/void_walk`
- `voidscythe:biped/living/void_run`

### Basic attacks
- `voidscythe:biped/combat/void_attack_1` - opening horizontal sweep
- `voidscythe:biped/combat/void_attack_2` - reverse sweep
- `voidscythe:biped/combat/void_attack_3` - full-body rotational sweep
- `voidscythe:biped/combat/void_attack_4` - heavy descending strike
- `voidscythe:biped/combat/void_attack_5` - wide finishing sweep
- `voidscythe:biped/combat/void_dash_attack`
- `voidscythe:biped/combat/void_air_attack`

### Skills
- `voidscythe:biped/skill/void_soul_reap`
- `voidscythe:biped/skill/void_abyssal_lunge`
- `voidscythe:biped/skill/void_singularity`
- `voidscythe:biped/skill/void_eclipse`

### Defense
- `voidscythe:biped/combat/void_guard`
- `voidscythe:biped/combat/void_guard_break`

## Integration constraints

- Do not invent animation JSON fields or copy a schema from a different Epic Fight release.
- Before adding animation resources, validate the exact loader format against Epic Fight 20.15.5 and EDP 2.5.6.
- Keep animation identifiers, weapon capability references and skill-builder references consistent.
- Damage/hit windows must be synchronized to actual blade contact frames.
- Avoid duplicate hit handling between Epic Fight and the legacy Java combat handlers.
- Preserve the existing Void progression, attributes, keybinds, cooldowns and skill unlock levels during the combat refactor.

## Review checklist

- [ ] Holding pose: behind the body, blade up.
- [ ] Idle, walk and run keep the weapon attached to the hands.
- [ ] Five-hit combo transitions are smooth and recover cleanly.
- [ ] Dash and aerial attacks have appropriate movement and hit windows.
- [ ] Each skill has a readable startup, impact and recovery.
- [ ] No mandatory WOM dependency.
- [ ] JSON/resource validation and Gradle build pass.
- [ ] In-game test with Epic Fight 20.15.5 and EDP 2.5.6.
