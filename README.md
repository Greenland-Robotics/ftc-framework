# FTC Framework

A template for FIRST Tech Challenge robots. Build Autos and TeleOps as **behavior trees**: small building blocks ("drive this path", "collect a sample", "try this, otherwise that") combined into routines, instead of long `while` loops. Each mechanism is a **subsystem** that owns its hardware, and the **sdk** has ready-made ones for what most games need (lifts, arms, intakes, claws, flywheels, an Auto menu, a camera). [Pedro Pathing](https://pedropathing.com) handles driving and path following.

> **New computer? [Set it up first](docs/setup.md).** You do that once, with Android Studio **or** VS Code, not both. Then come back here.

> **Writing code for this year's robot? Do it in that robot's own repository, not here.** Each robot gets its own copy of this framework: see [Make this year's robot](#make-this-years-robot).

**The game:** [this year's FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual) · [web version](https://ftc-resources.firstinspires.org/ftc/game/cm-html) · [team updates and field drawings](https://ftc-resources.firstinspires.org/ftc/game) · [every past game](https://ftc-resources.firstinspires.org/ftc/archive)

![Get started in five steps: set up your computer, open the home page, try your code on the pretend robot, send it to the real robot, drive](docs/images/getting-started.svg)

**Once**

1. [Set up your computer](docs/setup.md): [Android Studio](docs/setup.md#android-studio-windows-or-mac) **or** [VS Code](docs/setup.md#vs-code)

**Every time you work**

2. [Open the home page](#open-the-home-page): [with Android Studio](#with-android-studio) **or** [with VS Code](#with-vs-code)
3. [Try your code without the robot](#try-your-code-without-the-robot), and [plan an Auto's path](#plan-an-autos-path)
4. [Send code to the robot](#send-code-to-the-robot)
5. [Drive with Generic TeleOp](#drive-with-generic-teleop)
6. [Save your work](#save-your-work): your own branch all day, merged into `main` at the end

**When you need it**

- [Make this year's robot](#make-this-years-robot): a mentor does this once for each new robot
- [Use this at your school](#use-this-at-your-school)
- [Where do I...](#where-do-i) find, add or change something
- [Share a change with every robot](#share-a-change-with-every-robot)

## Open the home page

The home page has a button for everything: try your code on a pretend robot, send it to the real one, play, and check your work.

### With Android Studio

1. In the drop-down next to the green ▶ at the top, pick **Home page** and press ▶. It opens in your browser.
2. Leave it running while you work. Press the red ■ when you're done.

**Page gone?** Run **Home page** again.

### With VS Code

1. Start the project:
   - **Mac or Linux:** in the **Terminal** app, go to the project's folder and run `./open-workspace`.
   - **Windows:** run `adb devices` in **Windows PowerShell** (not VS Code's terminal), then reopen the project in its container.
2. Go to **http://localhost:8800**.

**Page gone?** **Terminal → Run Task… → Open the home page**, then go to http://localhost:8800.

### What the buttons do

The robot's name is at the top: check that it's yours. Under it, a box says which code is on the robot: **✓ The robot has your code**, or **⚠ Your code has changes the robot doesn't have yet**. It needs the robot plugged in or on Wi-Fi.

| Press | What it does |
|---|---|
| **Try my code** | Drives a pretend robot with your real code. No robot needed |
| **Send code to the robot** | Puts your code on the real robot |
| Anything under **Play and learn** | Press **Start**, wait, then press **Open it** |
| **Check my code** | Looks for mistakes and shows the file and line. Sends nothing |
| **Run the tests** | Checks that the robot's building blocks still work |
| **Something's not working** | More buttons, for fixing problems |

A big button says **Starting...**? Wait until that goes away. The very first time, the pretend robot needs a few minutes and internet. To get back from another page, press **← Home page** at the top or bottom of it.

## Try your code without the robot

1. On the home page, press **Try my code**.
2. Pick an OpMode (start with **Generic TeleOp**), press **INIT**, then **▶ Start**. Drive with **W A S D**, turn with **Q** and **E**, and hold the left **Shift** key for slow.
3. Change your code and save it. The pretend robot runs the new code by itself.

![The digital twin running Generic TeleOp: the OpMode picker at the top, the robot on the field, and the Driver Station text on the right](docs/images/twin-generic-teleop.png)

Measured something on the real robot? Press **Robot settings** there, type it in and save. Then commit `twin/robot.properties`. [More about the digital twin](twin/README.md).

### Plan an Auto's path

1. Press **Plan a path** there, and click the field where the robot should drive.
2. Type a name and press **Save as an Auto**. Then press **INIT** and **▶ Start** to watch it drive.

![Plan a path: four numbered points on the field joined by a line](docs/images/plan-a-path.png)

The same Auto runs on the real robot. [All the steps, for the pretend robot and the real one](twin/README.md#plan-a-path).

## Send code to the robot

1. Turn the robot on and plug a USB cable from your computer into the Control Hub's **USB-C port**.
2. On the [home page](#open-the-home-page), press **Send code to the robot**.
3. Press **Send my code to the robot**.
4. On the Driver Station, pick your OpMode, press **INIT**, then **▶**.

The page and the home page then say **✓ The robot has your code**. Change a file and they say **⚠ Your code has changes the robot doesn't have yet**, with the commit and branch that are on the robot. That works whichever way the code was sent, Android Studio's ▶ included.

| If you see... | Do this |
|---|---|
| **Can't tell which code is on the robot** | The robot has code from before this check existed, or its app hasn't started yet. Send your code once. |
| **Can't find** the robot | Follow the steps on the page. Often it's a charge-only cable: try another. |
| **Your code has a mistake in it** | Fix the file and line it shows, then send again. |
| No page | [Open the home page](#open-the-home-page) again. |
| The wrong robot's name at the top | That page belongs to another project. Close it, and open the page from this one. |

No cable? Join the robot's Wi-Fi and press **Connect over Wi-Fi** on the page. More help: [sending code from the dev container](docs/setup.md#sending-code-from-the-dev-container).

## Save your work

Everyone works on a **branch**: your own copy of the code, so `main` always has code that works on the robot. You work right in the project's folder, so every change shows up at once: in VS Code, the **Source Control** view (the branch icon on the left) lists each changed file, and clicking one shows the old and new lines side by side. Android Studio has the same in its **Commit** window.

**Start of the day.** Get the newest `main` and start a branch named after you and what you're doing:
```bash
git switch main && git pull
```
```bash
git switch -c sam-intake && git push -u origin HEAD
```
Then open a pull request for it on GitHub (it offers a button for the branch you just pushed), and mark it **Draft** until you're done.

**While you work.** Save a step that works with a commit, and push it, so GitHub has the same as your computer:
```bash
git commit -am "Intake runs backwards on B" && git push
```

**End of the day.** If the code works on the robot (or the [pretend one](#try-your-code-without-the-robot)), press **Ready for review** on the pull request, wait for the green check, then press **Merge**. Then:
```bash
git switch main && git pull
```
Not done yet? Push anyway, and merge tomorrow. Try not to leave a branch unmerged for more than a day or two: the longer it waits, the harder it is to merge.

**Using Claude Code?** Ask it to *"start a branch for the new intake"*, *"commit and push"*, or *"merge my pull request"*. It works in this folder too, on your branch, so you see its changes in Source Control as it makes them. In the Claude desktop app, turn off **worktree** when you start a session: a worktree is a hidden copy of the project, and its changes don't show in your editor.

## Drive with Generic TeleOp

**Generic TeleOp** is ready to drive a mecanum robot. No code to write.

![Gamepad 1: the left stick drives, the right stick turns, and holding the right bumper is slow](docs/images/generic-teleop-controls.svg)

1. **New robot?** First [set its motor names and check that the wheels turn the right way](pedro/README.md#tuning-a-new-robot).
2. On the Driver Station, pick **Generic TeleOp** and press **INIT**.
3. Press **START + A** on the gamepad (**OPTIONS + ✕** on PlayStation), so it's gamepad 1.
4. Press **▶** and drive. Small stick movements are gentle, and the robot speeds up smoothly.

**Add your own buttons** (in your robot's repository): add a part in [`Robot.java`](robot/src/robot/Robot.java), then give it a button in [`GenericTeleOp.java`](robot/src/robot/opmode/GenericTeleOp.java). Both files have lines to start from: take away the `//`.

## Make this year's robot

![The framework is copied once to make each robot's repository. Robot code is written there. Changes that help every year are cherry-picked back to the framework](docs/images/framework-and-robots.svg)

This framework is the starting point for every robot, every year. **It isn't the place for a robot's code.** Do this once for each new robot:

1. On the framework's GitHub page, press **Use this template → Create a new repository**.
2. Pick your team's account or organization as the **Owner**, name it after the robot and the year the season ends, and choose **Private** so other teams can't see your robot's code.
3. [Set up your computer](docs/setup.md) with **that new repository's** address, and make all your changes there.
4. Set the drive motor names and odometry in [`Constants.java`](pedro/src/pedro/Constants.java), send the code, then [check and tune the driving](pedro/README.md#tuning-a-new-robot).
5. Add each mechanism to [`Robot.java`](robot/src/robot/Robot.java): usually one line with an [sdk part](sdk/README.md#parts), like `lift = register(new Lift(hw.motor("lift")).limits(0, 3000));`.
6. Add your buttons to [Generic TeleOp](#drive-with-generic-teleop). For an Auto, or another TeleOp, copy a boilerplate from [`examples/ftc/`](examples/ftc/) into `robot/src/robot/opmode/`. See the [robot guide](robot/README.md).
7. Rewrite the new repository's README for that robot: link to the [setup guide](docs/setup.md) first, keep [Open the home page](#open-the-home-page), [Try your code](#try-your-code-without-the-robot) and [Send code](#send-code-to-the-robot), and add its game, buttons and configuration names. General docs stay here in the framework.

| Change | Where it goes |
|---|---|
| This robot's motor names, tuned numbers, buttons, Autos and TeleOps | The robot's repository |
| This year's game | The robot's repository |
| New hardware support, sdk parts, pictures and simulators, tools, fixes that help **every** year | The robot's repository first. Once it works, [share it with every robot](#share-a-change-with-every-robot) |

## Use this at your school

Any school or team can use this framework. Your robot's code stays yours, and private.

1. Make a free [GitHub organization](https://github.com/organizations/plan) for your team, and add your students to it. You don't need to join the framework's organization.
2. [Make this year's robot](#make-this-years-robot) in it. **Use the template; don't fork.** A fork of a public repository is always public, so everyone could see your robot's code.
3. **Next year**, start again from the framework to get everything new. During a season, [copy over](#share-a-change-with-every-robot) just the changes you want.

Made something every team could use? Fork the framework just for that change, and open a pull request. Keep school names, robot names and season code out of it.

## Share a change with every robot

Some changes help every robot, every year: support for a new sensor, a new sdk part, a better simulator, a fix. Copy those from the robot's repository into this framework with `git cherry-pick`, so next year's robot starts with them.

**First, in the robot's repository:** put the shared change in **its own commit**, with none of that robot's numbers or buttons in it. Try it on the robot and merge it. Then open the repository's **Commits** page on GitHub and copy the commit's ID.

**Then, in a terminal on your computer.** Get each address from the green **Code** button on that repository's GitHub page. Can't push to the framework, because another school runs it? Press **Fork** on its page first, and use your fork's address.

1. Get the framework and tell it where this year's robot is. You only do this once for each robot.
   ```bash
   git clone <the framework's address> ~/src/ftc-framework
   ```
   ```bash
   cd ~/src/ftc-framework && git remote add robot <your robot's address>
   ```
2. Get the newest code from both, and start a branch named after your change.
   ```bash
   git fetch --all
   ```
   ```bash
   git switch -c my-change origin/main
   ```
3. Copy the commit over. `-x` writes down where it came from.
   ```bash
   git cherry-pick -x <commit ID>
   ```
4. Push it, then open a pull request on GitHub. Merge it when the checks pass.
   ```bash
   git push -u origin HEAD
   ```

| If git says... | Do this |
|---|---|
| `CONFLICT` in a `README.md` | Normal: each robot's README is different. Keep the framework's with `git checkout --ours README.md` (use the path git shows), add your change to it by hand, then `git add` it and run `git cherry-pick --continue`. |
| `CONFLICT` in code | Open the file, keep the right lines, `git add` it, then `git cherry-pick --continue`. Not sure? `git cherry-pick --abort` undoes it all. |
| `is a merge but no -m option was given` | That ID is a whole pull request. Use `git cherry-pick -x -m 1 <commit ID>` to copy all of it, or pick the commits inside it one at a time. |

**Robots that already exist don't get framework changes by themselves.** To bring one to a robot, do the same steps the other way around: clone the robot's repository, and add the framework as the remote.

**Using Claude Code?** Ask: *"Bring the new sensor from this year's robot into the framework and open a PR."*

## Repository map

```
ftc-framework/
├── robot/               ← YOUR ROBOT CODE: subsystems, OpModes
├── sdk/                 ← Ready-made parts (Lift, Arm, Roller, ServoPart, Flywheel), gamepads, Auto menu, vision
├── framework/           ← The behavior tree framework (sequence, selector, Action, ...)
├── pedro/               ← Pedro Pathing: drivetrain config, tuning OpModes, the Drive subsystem
├── twin/                ← Digital twin: try your code on a pretend robot in the browser
├── examples/            ← Examples to learn from and copy into robot/
├── docs/                ← Setup guide and licenses
├── FtcRobotController/  ← FTC SDK app shell (don't edit)
├── scripts/             ← bootstrap.sh: installs and runs the dev container tooling
├── open-workspace       ← Opens VS Code inside the dev container
├── .devcontainer/       ← The dev container (Java, Android SDK, adb)
├── .claude/skills/      ← Team notes for Claude Code (see below)
└── build files          ← Gradle build (rarely edited)
```

| Folder | What it is | How often you edit it |
|--------|------------|-----------------------|
| [`robot/`](robot/README.md) | The app installed on the robot: `Robot.java`, your subsystems and OpModes | All the time |
| [`sdk/`](sdk/README.md) | Ready-made robot parts with guardrails, gamepad and drive helpers, the Auto menu and alliance poses, vision. Plain Java except `sdk.ftc`, unit-tested | Rarely: [add your own](sdk/README.md#adding-your-own) in `robot/` first |
| [`pedro/`](pedro/README.md) | `Constants.java` (motor names, odometry, tuned values), the **Pedro Pathing tuning** OpMode, the `Drive` subsystem | When setting up or tuning a robot |
| [`framework/`](framework/README.md) | The behavior tree building blocks and `Subsystem`. Plain Java, no Android, unit-tested | Only to add new kinds of nodes |
| [`examples/`](examples/README.md) | A behavior tree demo you can run on a laptop (with a live web view of the tree), and FTC examples (subsystem, Auto, TeleOp) and boilerplates | Never: copy from it |
| [`twin/`](twin/README.md) | The digital twin: runs your real OpModes on a simulated robot and field, live as you save | `robot.xml` and `robot.properties` when the robot changes; the game once a season |
| [`docs/`](docs/setup.md) | Setup guide and licenses | Never |
| `FtcRobotController/` | The FTC Robot Controller app shell | Never |
| `open-workspace`, [`scripts/`](scripts/bootstrap.sh), [`.devcontainer/`](.devcontainer/) | The dev container and the scripts that set it up. See [how it works](docs/setup.md#how-the-dev-container-works) | Rarely |
| [`.claude/skills/`](.claude/skills/ftc-framework/SKILL.md) | The `ftc-framework` skill: how the team changes, tests and ships code, for [Claude Code](#using-claude-code) | When the process changes |

Each folder's README explains what's inside and documents its classes.

## Where do I...

| I want to... | Go to |
|--------------|-------|
| Set up a new computer | The [setup guide](docs/setup.md) |
| Send code to the robot | [Send code to the robot](#send-code-to-the-robot) |
| Read this year's game rules | The [FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual). Older games: [past seasons](https://ftc-resources.firstinspires.org/ftc/archive) |
| Use the framework at another school | [Use this at your school](#use-this-at-your-school) |
| Share a change with every robot | [Cherry-pick it into the framework](#share-a-change-with-every-robot) |
| Find a button for anything | The [home page](#open-the-home-page) |
| Try my code without the robot | The [digital twin](twin/README.md) |
| Set up a new season's game | Type `/new-game` in [Claude Code](#using-claude-code) |
| Drive right away | [Generic TeleOp](#drive-with-generic-teleop) |
| Write an Auto or TeleOp | Add buttons to [`GenericTeleOp.java`](robot/src/robot/opmode/GenericTeleOp.java), or copy a boilerplate from [`examples/ftc/`](examples/ftc/) into [`robot/src/robot/opmode/`](robot/src/robot/opmode/) |
| Add a mechanism (motors, servos, sensors) | An [sdk part](sdk/README.md#parts) (`Lift`, `Arm`, `Roller`, `ServoPart`, `Flywheel`) registered in [`Robot.java`](robot/src/robot/Robot.java), or your own subsystem in [`robot/src/robot/subsystems/`](robot/src/robot/subsystems/) |
| Tune a lift, arm or flywheel | The **Tune mechanisms** OpMode: [Tuning](sdk/README.md#tuning). No robot? `./gradlew :examples:tune` |
| Build something the sdk doesn't have | [Adding your own](sdk/README.md#adding-your-own): wrap parts, write it raw, then promote it |
| See a whole robot for a past game | [`examples/ftc/seasons/`](examples/ftc/seasons/) |
| Write a custom behavior (e.g. raise the arm) | An `Action` inside your subsystem. See [`framework/README.md`](framework/README.md#writing-your-own-action) |
| Set drive motor names or odometry | [`Constants.java`](pedro/src/pedro/Constants.java) |
| Tune Pedro Pathing | [`pedro/README.md`](pedro/README.md#tuning-a-new-robot) |
| Look up a node (`sequence`, `selector`, `retry`, ...) | [`framework/README.md`](framework/README.md#node-reference) |
| Learn how behavior trees work, without a robot | Run the [behavior tree visualizer](examples/README.md#running-the-behavior-tree-visualizer) |
| Watch a behavior tree run, without a robot | **Play and learn** on the [home page](#open-the-home-page). More: [`examples/`](examples/README.md) |
| Add this year's game | [Add a game](examples/README.md#add-a-game), in your robot's repository |
| Add a library | `build.dependencies.gradle` |

## How the modules fit together

```
robot ──► pedro ──► sdk ──► framework
  │                  ▲
  └──────────────────┘
  └──► FtcRobotController (FTC SDK)
```

`framework` knows nothing about the robot; `sdk` builds ready-made parts on it; `pedro` adds the `Drive` subsystem; `robot` builds the robot from subsystems and is what gets installed on it.

| Module | Java package | Example import |
|--------|--------------|----------------|
| `framework` | `behavior`, `behavior.*`, `subsystem`, `util` | `import static behavior.Behaviors.*;` `import static util.MathUtil.*;` `import util.Log;` |
| `sdk` | `sdk.parts`, `sdk.teleop`, `sdk.auto`, `sdk.vision`, `sdk.hardware`, `sdk.ftc` | `import sdk.parts.Lift;` `import sdk.ftc.Hardware;` |
| `pedro` | `pedro` | `import pedro.Drive;` |
| `robot` | `robot`, `robot.control`, `robot.opmode`, `robot.subsystems` | `import robot.control.AutoBase;` |

## Using Claude Code

This repo comes with a [Claude Code](https://claude.com/claude-code) skill, [`ftc-framework`](.claude/skills/ftc-framework/SKILL.md). It tells Claude how the framework and robot repos fit together, whether a change belongs in this robot only or in the framework for every year, how to test it, and how to open the pull requests. It's also a good read for mentors.

To use it, open Claude Code in this repo's folder (in a terminal, `cd` into the repo and run `claude`; or open the folder in the Claude desktop app's Code tab or the VS Code extension). Then either:
- **Just ask.** Describe the change, for example *"add a second intake servo"* or *"should the new climber go in the template?"*. Claude loads the skill on its own when the task is about this code.
- **Or load it yourself** by typing `/ftc-framework` first, then your request.

To check it's there, type `/` and look for `ftc-framework` in the list. If the skill is out of date, change [`SKILL.md`](.claude/skills/ftc-framework/SKILL.md) with a pull request, and make the same change in every robot repo.

## Questions?
- Each module's README documents its classes with purpose, usage and examples.
- For detailed code reference, browse the `.java` files in each module's `src/` folder.
- To draw a path, use [Plan a path](twin/README.md#plan-a-path) in the digital twin.
- For the game's rules, see the [FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual).
- For FTC SDK reference, see [FTC documentation](https://ftc-docs.firstinspires.org/).
- For advanced help, use an AI such as [Claude](https://claude.ai) or [ChatGPT](https://chatgpt.com) with your code attached
- If nothing else works, ask a mentor.
