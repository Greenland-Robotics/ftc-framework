---
name: greenland-ftc
description: How Greenland Robotics changes, tests and ships its FTC code. Use before planning or making any change in the ftc-framework template or a robot repo made from it, and when deciding whether a change belongs in one robot or in the framework for every year.
---

# Greenland Robotics FTC

Students are in 5th and 6th grade. Anything they see (Driver Station names, telemetry, errors, pages, READMEs) is plain language they can act on without a mentor.

## Where a change goes

- `ftc-framework` is the template. It is the same every year: **no season, game or robot names** in its code, docs or skills. Say "this year's robot". Past seasons in `examples/ftc/seasons/` are fine.
- Each robot has its own repo in the `Greenland-Robotics` org, named `<Robot>-<year the season ends>`, made with **Use this template**. Find this year's with `gh repo list Greenland-Robotics`. A robot's facts (hardware names, buttons, game) are in its own README and code.

| Change | Where |
|---|---|
| Hardware names, directions, tuned numbers, buttons, Autos, this year's game | That robot's repo only |
| New hardware support, sdk parts, simulators, tools, CI, general docs | Useful every year: the robot first, then the framework |

Unsure? Ask, and say which repos you would change.

**Moving a change between repos:** they share no git history, so no merges. Give the shared part its own commit, then `git cherry-pick -x` it in a clone of the other repo (README, "Share a change with every robot"). READMEs usually conflict: keep the target's and redo the edit in its words. Never overwrite a robot's `Constants.java`, `Robot.java`, `twin/robot.xml`, `twin/robot.properties` or `twin/game/`.

## Where code goes

`robot → pedro → sdk → framework`. Each module's README documents its classes.

- `robot/`: the robot. `Robot.java` is the only place that uses the hardware map; fetch devices with `hw.motor("name")`. A new device also goes in `twin/robot.xml`.
- `pedro/`: `Constants.java`, the `Drive` subsystem.
- `sdk/`: ready-made parts. Only `sdk.ftc` may import the FTC SDK. New sdk code gets a test in `sdk/test`.
- `framework/`: behavior tree nodes. Plain Java, rarely changed.
- `examples/`: to copy from. Never built into the app.
- `FtcRobotController/`: never edit.

Rules:
- No `while` loops or `sleep()` in behaviors or `runLoop()`: use `delay`, `waitUntil` and behaviors.
- OpModes have `///@author <name>` above `@TeleOp` / `@Autonomous`.
- `driver` (gamepad 1) drives, `operator` (gamepad 2) runs mechanisms. Stick up is positive.
- A new Gradle task needs a button in `TOOLS` in `scripts/home/Home.java`.
- Robot behavior goes in the robot's code, never in the twin. Change the twin only to match the real robot or to make its page easier to use.

## Docs

Say each thing once and link to it. Setup steps live only in `docs/setup.md`. The README links there first, then covers everyday work. A robot's README is about that robot. Update docs in the same PR as the code.

## Shipping

1. Branch from an up-to-date `main`, in a worktree or a fresh clone. Leave the user's own checkout alone.
2. Test: read [references/testing.md](references/testing.md).
3. One PR per repo. The body says what changed, why, how it was tested, and what wasn't (for example "not run on a robot").
4. Merge only when the user asks and that repo's CI has passed: `gh pr merge <n> --merge --delete-branch`.

Installing on a Control Hub replaces its app: only the user does it, or you after asking. For deploy or Driver Station problems, read [references/robot.md](references/robot.md).
