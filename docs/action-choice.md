# How a villager chooses an action

## The shapes

    x          1 x 6   conditions: what is true now
    W[action]  6 x 4   one matrix per registered action
    change     1 x 4   attributes: what the action is predicted to change

    change = x . W[action]
    change[k] = sum over c of  x[c] * W[action][c][k]

Read a row of W as "when this condition is high", a column as "this attribute changes".

## Names

| Conditions (x) | Value now | Attribute? |
|---|---|---|
| bias | always 1 | no |
| positiveness, eagerness, security | mood / 5 | yes |
| hunger | (food level - 10) / 10 | yes |
| people_around | villagers + players within 16 blocks / 10, at most 1 | no |

All values are in -1..1. In code and saved data the names carry the mod id (`vrextensions:hunger`).

An **attribute** is something the villager wants to keep up: it is also a column of W (a predicted change), and has a
tier and a set value of its own per villager. Other perceptions are inputs only.

## Adding a perception

Register one line in `Learning/Perceptions`: a method from villager to a value in -1..1. For an attribute use
`attribute(tier, sense, set value roll)`. The shapes above grow by themselves, and weights and set values are saved by
name, so saved villagers keep what they had.

## Choosing

    deficit[k] = max(0, set value[k] - attribute[k])   then 0 outside the active tier
    score      = sum over k of  deficit[k] * change[k]
    pick       = softmax(scores, temperature 0.2)

### Set values

Rolled once per villager, the first time it decides, and saved (`Learning/SetValues`). Each is `top - G(shape, scale)`
with G gamma distributed, so most are high with a long low tail. All numbers are mocks.

| Attribute | Roll | Mean | Note |
|---|---|---|---|
| positiveness, eagerness, security (mood) | 5.5 - G(3, 0.5) | 4 | about 8% above 5 (never satisfied), 80% in 3..5 |
| hunger (food level) | 20 - G(6, 1) | 14 | about 59% in 12..16 |

### Tiers

| Tier | Attributes |
|---|---|
| 1 survival | hunger |
| 2 safety | security |
| 3 inner state | positiveness, eagerness |

Only the lowest tier with a deficit scores actions. Deficits are not rescaled, so a small one leaves the pick close to
random and a large one pushes hard. Learning covers all attributes whatever the tier.

## Example: eating, 4 of 20 food, neutral mood

x = bias 1, mood 0, hunger -0.6. Made-up weights; rows not shown are zero.

| condition \ change | positiveness | eagerness | security | hunger |
|---|---|---|---|---|
| bias | 0.1 | 0 | 0 | 0.2 |
| hunger | -0.2 | 0 | 0 | -0.5 |

    hunger change       = 1 * 0.2 + (-0.6) * (-0.5) = 0.50
    positiveness change = 1 * 0.1 + (-0.6) * (-0.2) = 0.22
    score               = 1.0 * 0.50 = 0.50    (set food level 14: deficit 0.4 - (-0.6); hunger is tier 1)

## Learning

    error = measured change - predicted change         (changes: mood / 5, food / 10, no offset)
    W[action][c][k] += rate * x[c] * error[k]          (kept in -1..1)      rate 0.2

In the example, if hunger really rose by 0.4: error = -0.1, so the bias weight goes 0.2 -> 0.18 and the hunger weight
-0.5 -> -0.488. The next prediction is 0.47.

`DecideActions` keeps x when it chooses, and measures when the run ends. It learns only from a run that finished by
itself (including giving up on the way), not one that timed out or was interrupted by sleep or leaving idle. A run can
also opt out (`ActionRun.teaches`): talking to a player does, as the mood moves only after the run is over. Each update
is logged as `<villager> learns from <action>: predicted, measured, error`, one number per attribute.

## Actions

| Action | Can start | Effect |
|---|---|---|
| talk | off cooldown, under the daily cap | conversation with a villager or player |
| eat | food below 20, carries food, no combat target | eats one item from hand, equipment inventory or vanilla inventory |

## Catching up (status on 2026-12-31)

The setting is a contextual bandit, one per villager: the context is x, the arms are the registered actions, and the
reward is the measured change of the attributes (a vector, not one number).

| Step | State | Where |
|---|---|---|
| Actions as a registry | done | `Actions/VillagerActions` |
| Perceptions as a registry | done | `Learning/Perceptions` |
| Per-villager W, saved by name | done | `Learning/ActionWeights`, `Utils/NamedTensor` |
| Predict, score by deficit, softmax | done | `Behaviors/DecideActions` |
| Learning update | done | `Behaviors/DecideActions`, `Learning/ActionWeights` |
| Second action (`eat`) | done | `Actions/EatAction` |

Partly checked in play: set values roll and learning from talk runs. With W all zero, the pick is uniform.

Open questions:

- **Changes from other causes:** hunger turns, damage or a player's dialogue during a run get credited to the action.
- **Set values:** random per villager; they might later depend on personality or change with events.
- **Tiers:** security is raised only by talking so far, so tier 3 may rarely be reached.
- **Learning rate and temperature:** both 0.2, untuned.
- **Exploring:** softmax is the only exploration. If an action's weights turn negative early, it is tried less often.

## Change log

Experimental; may be rolled back.

**2026-12-31, set values and tiers** (on top of the learning update)

- Before: every set value was 0 (neutral mood, food level 10) and all deficits counted together.
- After: set values are rolled per villager, and only the lowest tier with a deficit counts.
- Files: new `Learning/Attribute`, `Learning/SetValues`; changed `Learning/Perception`, `Learning/Perceptions`,
  `Features/VillagerAttachments` (new attachment `set_values`), this file.
- Snapshots are local stashes, not part of the branch. Snapshot from just before: the stash entry "before set values and tiers (learning update only)". To roll back while
  nothing else has changed since: `git stash push -u -m "set values and tiers"`, then `git stash apply` the snapshot's
  entry (see `git stash list`). The same two steps work for the snapshot below.

**2026-12-31, eat action** (on top of set values and tiers)

- Before: only talk; a testing-only tick ate held food instantly once food was 10 or lower.
- After: `eat` is an action; the testing-only eating is removed, so villagers eat only while idle and by choice.
- Files: new `Actions/EatAction`; changed `Actions/VillagerActions`, `Features/VillagerEating`,
  `Features/Mood/MoodEvents`, this file.
- Snapshots are local stashes, not part of the branch. Snapshot from just before: the stash entry "before eat action (learning, set values, tiers)". Stash numbers shift as
  entries are added, so pick snapshots by name from `git stash list`.

