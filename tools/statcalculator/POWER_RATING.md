# Power rating simulation

Printed by `PowerRatingSimulation.java`. Don't edit. Only swords are covered, without strength or critical damage from armor.

## Sword damage

| Level | Today's combat skill | Planned | Upgrade over the last one |
|---|---|---|---|
| 2 | 18 | 20 | +0% |
| 3 | 18 | 21 | +4% |
| 4 | 18 | 22 | +4% |
| 5 | 18 | 23 | +4% |
| 6 | 18 | 24 | +4% |
| 7 | 19 | 25 | +4% |
| 10 | 19 | 29 | +14% |
| 11 | 19 | 31 | +6% |
| 12 | 20 | 32 | +3% |
| 13 | 20 | 33 | +3% |
| 15 | 20 | 37 | +11% |
| 18 | 21 | 41 | +10% |
| 24 | 23 | 53 | +28% |
| 30 | 26 | 66 | +24% |
| 40 | 30 | 94 | +42% |
| 45 | 33 | 110 | +17% |
| 60 | 43 | 170 | |
| 75 | 54 | 244 | |
| 100 | 75 | 381 | |

## Combat skill

| | Damage at 10 | Damage at 100 | Weapon growth, 1 to 10 | Smallest upgrade per level | Only skills, compared to only gear |
|---|---|---|---|---|---|
| Today | 1.8x | 51.0x | 1.04x | 0.2% | 8.15x |
| Planned | 1.3x | 10.5x | 1.42x | 3.0% | 1.01x |

## Fights

Players stop at level 100. Hits are averages, and the last columns are the share of fights won without moving or healing.

| Mob | Player | Hits to kill | With jump attacks | Hits to die | vs 1 | vs 3 | vs 5 | vs 5, shared invulnerability |
|---|---|---|---|---|---|---|---|---|
| 1 | 1 | 4.0 | 2.3 | 18.0 | 100% | 78% | 0% | 40% |
| 5 | 5 | 4.0 | 2.2 | 23.3 | 100% | 100% | 0% | 93% |
| 10 | 10 | 4.0 | 2.2 | 26.2 | 100% | 100% | 0% | 99% |
| 25 | 25 | 4.0 | 2.2 | 22.8 | 100% | 100% | 0% | 98% |
| 50 | 50 | 4.0 | 2.4 | 18.0 | 100% | 72% | 0% | 51% |
| 75 | 75 | 4.0 | 2.9 | 18.0 | 100% | 93% | 0% | 69% |
| 100 | 100 | 4.0 | 3.5 | 18.0 | 100% | 75% | 0% | 38% |
| 110 | 100 | 6.5 | 5.6 | 11.2 | 100% | 0% | 0% | 0% |
| 120 | 100 | 10.9 | 9.4 | 6.9 | 75% | 0% | 0% | 0% |

## Raid boss at level 100

The boss has 250x the health of a normal mob, like live ones, and players attack 75% of the time. It enrages after 5:00 and dooms everyone after 7:00. The limit on single hits, 5% of its health, is far out of reach.

| Boss level | Health | 1 player | 4 players | Boss hits to kill a player |
|---|---|---|---|---|
| 100 | 12.2M | 13:53 | 3:28 | 10 to 16 |
| 105 | 14.9M | 17:29 | 4:22 | 8 to 13 |
| 110 | 18.1M | 22:32 | 5:38 | 6 to 10 |
| 115 | 22.2M | 29:06 | 7:16 | 5 to 8 |

## Skill pace

Assumes one on-level kill every 10 seconds. The last column is what other skills must earn to keep up with combat.

| Level | Kills to get here | Hours | XP per hour |
|---|---|---|---|
| 10 | 523 | 1 | 7,200 |
| 25 | 3,733 | 10 | 18,000 |
| 50 | 24,455 | 68 | 36,000 |
| 75 | 77,976 | 217 | 54,000 |
| 100 | 179,928 | 500 | 72,000 |

## Checks

- PASS: weapons carry a real share of early damage growth
- PASS: every sword up to level 45 adds at least 2.5% damage per level
- PASS: skills alone never beat gear alone by more than 2%
- PASS: an on-level mob takes 4 average hits at every level
- PASS: an on-level mob needs at least 18 hits at every level
- PASS: four level 100 players deal enough damage to defeat a level 110 boss in time
- PASS: one level 100 player doesn't
