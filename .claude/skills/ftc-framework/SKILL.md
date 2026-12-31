---
name: ftc-framework
description: How to change, test and ship FTC robot code built on ftc-framework. Use before planning or making any change in the ftc-framework template or a robot repo made from it, and when deciding whether a change belongs in one robot or in the framework for every year.
---

# FTC robot code on ftc-framework

Students may be young and new to code. Anything they see (Driver Station names, telemetry, errors, pages, READMEs) is plain language they can act on without a mentor.

## Work in the main checkout

**By default, make every change in the repo's main checkout**: the normal project folder, on a branch. **Not in a git worktree.** Students have that folder open and follow along in their editor as files change. A worktree is a hidden second copy, so they see nothing.

- Check before the first edit: `git worktree list` shows the main checkout first. For another repo (the framework, this season's other robots), use its main checkout next to this one (`../<repo>`), or clone it there if there is none.
- **Use a worktree only when the user asks for one, or when it's necessary**, for example when the main checkout has someone's unfinished work that can't be moved. Say why first, and where the files are.
- **Did this session start in a worktree?** Say so before editing, and suggest a new session with **worktree** turned off. If the user wants to go on here, commit often and bring each commit to a branch in the main checkout with `git merge --ff-only`, so it shows up there.

## Where a change goes

- `ftc-framework` is the template. It is the same every year: **no school, season, game or robot names** in its code, docs or skills. Say "this year's robot". Past seasons in `examples/ftc/seasons/` are fine.
- Each robot has its own repo, usually private, named `<Robot>-<year the season ends>` and made with **Use this template**. It belongs to the team's own GitHub account or organization: `git remote get-url origin` gives the owner, and `gh repo list <owner>` finds the team's other robots.
- The framework may belong to **another school**. `gh repo view --json templateRepository` in a robot's repo says which framework it came from. A robot's facts (hardware names, buttons, game) are in its own README and code.

| Change | Where |
|---|---|
| Hardware names, directions, tuned numbers, buttons, Autos, this year's game | That robot's repo only. **Never the framework** |
| New hardware support, sdk parts, simulators, tools, CI, general docs | The framework **and** every robot of this season |

Working in a robot's repo, ask of every change: would next year's robot want this? If part of it, split that part out. Unsure? Ask the user, and say which repos you would change.

### Keeping the repos in sync

They share no git history, so GitHub can't sync them and `git merge` conflicts on everything. Copy commits instead:

1. In the robot's repo, put the generic part in **its own commit**, with no robot or season names in it.
2. **Open a PR against the framework too**, in the same piece of work. If it is public or another school's, ask the user first: it shares their code. No write access? `gh repo fork` it and open the PR from the fork. In the framework's checkout (see "Shipping"), branch from `main`, fetch the robot's branch and `git cherry-pick -x <commit>`. Commands: the framework's README, "Share a change with every robot".
3. Do the same for this season's other robots. Link the PRs to each other.
4. READMEs usually conflict: keep the target's and redo the edit in its words. Never overwrite a robot's `Constants.java`, `Robot.java`, `twin/robot.xml`, `twin/robot.properties` or `twin/game/`.

A change that starts in the framework goes to this season's robots the same way.

## Use the sdk first

Before writing a mechanism, look in `sdk/README.md`. Build with its parts (`Lift`, `Arm`, `Roller`, `ServoPart`, `Flywheel`, `MotorPair`, `DriveControls`) and behaviors, not raw motors and hand-written PID. They are tested and work in the twin, and **Tune mechanisms** tunes the lifts, arms and flywheels.

Something missing? If any robot could use it, add it to the sdk with a test and send it to the framework. Don't leave a generic helper in one robot's `robot/subsystems/`.

## Change the class that owns it

Before adding a class, ask: could the class that already does this job do it with one more method or setting? If so, change that class, even when it's in the sdk and you're working in a robot's repo.

- **No new class, subclass or wrapper for a small addition.** It hides the feature from every other robot, and leaves two classes that do nearly the same thing.
- **A new class needs a job of its own**: its own hardware, its own state, and a name that says what it is, not how it differs from another class.
- **Leave the default as it was.** Robots that don't use the addition behave the same. Add a test for it, and send it to the framework ("Keeping the repos in sync").
- **Only this robot's numbers differ?** Pass them in from `Robot.java`. That needs no class either.
- **Fix it at the source.** Don't work around a missing feature or a bug in an OpMode, or copy a class to change a line of it.

**Example:** a robot's flywheel had to spin backward to clear a stuck ball.
- **Wrong:** `TwoWayFlywheel extends Flywheel` in `robot/subsystems/`, a whole class to add one method. It had to set the motor's power again after `Flywheel` had just set it, and no other robot could use it.
- **Right:** `runBackward(power)` in the sdk's `Flywheel`. Every robot has it, one place sets the power, `atSpeed()` stays correct, and tests cover it.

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
- Auto paths are drawn with **Plan a path** in the twin (`twin/README.md`). Add mechanisms in `routine()`; leave the part between the `path planner` marks to the page.
- A new Gradle task needs a button in `TOOLS` in `scripts/home/Home.java`.
- Robot behavior goes in the robot's code, never in the twin. Change the twin only to match the real robot or to make its page easier to use.

## Docs

Say each thing once and link to it. In the framework, setup steps live only in `docs/setup.md`. Its README links there first, then covers everyday work. A robot's README is about that robot. Update docs in the same PR as the code.

## Shipping

1. **Work in the main checkout**, not a worktree (see "Work in the main checkout").
2. **One local branch per piece of work.** If the checkout is on `main`, `git pull`, then `git switch -c <short-name>`. If it has uncommitted changes that aren't part of this work, or is on someone else's branch, ask before switching.
3. **Push early, keep it in sync.** Push the new branch and open a **draft** PR right away. Push after every commit, so GitHub always matches the computer. One PR per repo; the body says what changed, why, how it was tested, and what wasn't (for example "not run on a robot").
4. Test: read [references/testing.md](references/testing.md).
5. **Merge at the end of the day.** When the work runs and that repo's CI has passed, suggest merging, and merge only when the user says so: `gh pr ready <n> && gh pr merge <n> --merge --delete-branch`. Then `git switch main && git pull`. Don't leave a branch for days: the repos drift apart.

Installing on a Control Hub replaces its app: only the user does it, or you after asking. For deploy or Driver Station problems, read [references/robot.md](references/robot.md).
