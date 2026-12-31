# Astral Paradox — shared combat validation

The branch is deliberately not a version bump or automatic CurseForge publication. Both the
server and clients need the same test JAR (network protocol 3). The approved meshes, native
attack motions, skill charge costs, base damage, cooldowns and progression remain intact.

## CI
- Compile Forge 1.20.1 / Java 17.
- Run the pure targeting and effect-budget checks.
- Verify segmented colliders cover the held cutting meshes.
- Verify existing resource packaging and animation regressions.

## Runtime acceptance (manual; not claimed by CI)
1. Use Epic Fight 20.15.5 + Weapons of Miracles, and optionally EDP 2.5.6; inspect the server log for mixin or reflection errors.
2. Place 8+ enemies throughout the scythe blade's sweep, including at the blade root and tip. The shaft should not strike, local and shared Agony phases should cap at six. Counter and reversal must remain functional.
3. Place many enemies around Gungnir and test Napoleon, local finisher, dash, air and mount attacks, plus all eight skills. The cutting head must contact the enemy. Area skills must not have a low target-count ceiling; Serment requires 1000 weapon charge and retains 100 aggregate impacts within its visible cone.
4. Test hostile mobs, neutral mobs, allied players, an owned pet, an opposing player with server PvP on/off and targets behind a wall. Direct attacks can still hit non-allied neutral mobs for progression; area effects select hostile, provoked or PvP-eligible targets only.
5. For each delayed cast and projectile, change items, die, disconnect or change dimensions before contact. No stale damage/teleport should resolve. Test swapping between weapons during an ability and an innate.
6. Accumulate Echo charges/partial gauge; verify identical values before, during and after Eclipse. Use an innate at 10/10; the approved reversal must play only after the actual completed Echo cast.
7. Test Gungnir's lightning on basic hits, five-hit discharges, projectile and area attacks. Stand beside the target, swap weapons immediately, and test with another player's allies. The directed bolt is a visual attached to an already-authoritative damage event, not an independent vanilla lightning entity; only the fifth-hit +6 electric damage and existing mechanical damage are applied. No self/collateral damage or fire.
8. Check the HUD's cooldowns, level locks and native charge gauges on both weapons; ensure no stale overlay when swapping or disconnecting.
9. Stress-test crowded rooms and low FPS. Lightning scales separately from fracture, rings and sparks; a dropped decorative bolt never changes damage.
