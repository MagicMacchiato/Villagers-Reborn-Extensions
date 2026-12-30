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

An **attribute** is something the villager wants to keep up: it is also a column of W (a predicted change) and can have
a deficit. Other perceptions are inputs only.

## Adding a perception

Register one line in `Learning/Perceptions`: a method from villager to a value in -1..1. Wrap it in
`Perception.attribute` if it is an attribute. The shapes above grow by themselves, and weights are saved by name, so
saved villagers keep what they had.

## Choosing

    deficit[k] = max(0, set value - attribute[k])      set value: 0 for all (mock)
    score      = sum over k of  deficit[k] * change[k]
    pick       = softmax(scores, temperature 0.2)

## Example: eating, 4 of 20 food, neutral mood

x = bias 1, mood 0, hunger -0.6. Made-up weights; rows not shown are zero.

| condition \ change | positiveness | eagerness | security | hunger |
|---|---|---|---|---|
| bias | 0.1 | 0 | 0 | 0.2 |
| hunger | -0.2 | 0 | 0 | -0.5 |

    hunger change       = 1 * 0.2 + (-0.6) * (-0.5) = 0.50
    positiveness change = 1 * 0.1 + (-0.6) * (-0.2) = 0.22
    score               = 0.6 * 0.50 = 0.30    (only hunger has a deficit)

## Learning (not built yet)

    error = measured change - predicted change         (changes: mood / 5, food / 10, no offset)
    W[action][c][k] += rate * x[c] * error[k]          (kept in -1..1)

In the example, if hunger really rose by 0.4: error = -0.1, and with rate 0.5 the bias weight goes 0.2 -> 0.15 and the
hunger weight -0.5 -> -0.47. The next prediction is 0.43.

## Catching up (status on 2026-12-30)

The setting is a contextual bandit, one per villager: the context is x, the arms are the registered actions, and the
reward is the measured change of the attributes (a vector, not one number).

| Step | State | Where |
|---|---|---|
| Actions as a registry | done | `Actions/VillagerActions` |
| Perceptions as a registry | done | `Learning/Perceptions` |
| Per-villager W, saved by name | done | `Learning/ActionWeights`, `Utils/NamedTensor` |
| Predict, score by deficit, softmax | done | `Behaviors/DecideActions` |
| Learning update | **not built** | `NamedTensor.addOuter` is ready but unused |
| Second action (`eat`) | **next feature** | |

Nothing here has been checked in play. With W all zero, the pick is uniform.

To build the learning update:

1. When a run starts, keep x, the action and the prediction.
2. When it ends, measure the attributes again: change = after - before, on the normalised scale.
3. Apply the update above to that action only.

Open questions:

- **Interrupted runs:** proposal is to learn nothing from them. `ActionRun.stop` does not say why a run ended yet.
- **Changes from other causes:** hunger turns, damage or a player's dialogue during a run get credited to the action.
- **Set values:** 0 for every attribute is a placeholder; they might differ by personality.
- **Learning rate and temperature:** 0.5 (example only) and 0.2 are untuned.
- **Exploring:** softmax is the only exploration. If an action's weights turn negative early, it is tried less often.
