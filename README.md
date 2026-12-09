# Greenland Robotics FTC Framework

A template for FIRST Tech Challenge robots. Build Autos and TeleOps as **behavior trees**: small building blocks ("drive this path", "collect a sample", "try this, otherwise that") combined into routines, instead of long `while` loops. Each mechanism is a **subsystem** that owns its hardware, and the **sdk** has ready-made ones for what most games need (lifts, arms, intakes, claws, flywheels, an Auto menu, a camera). [Pedro Pathing](https://pedropathing.com) handles driving and path following.

Works with **Android Studio** and **VS Code**, including a dev container that needs no Java or Android SDK on your computer: just run `./open-workspace`.

> **Writing code for this year's robot? Do it in that robot's own repository, not here.** Each robot gets its own copy of this framework: see [Make this year's robot](#make-this-years-robot).

**The game:** [this year's FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual) · [web version](https://ftc-resources.firstinspires.org/ftc/game/cm-html) · [team updates and field drawings](https://ftc-resources.firstinspires.org/ftc/game) · [every past game](https://ftc-resources.firstinspires.org/ftc/archive)

![Get started in five steps: set up your computer, open the home page, try your code on the pretend robot, send it to the real robot, drive](docs/images/getting-started.svg)

**Before you start (a mentor, once for each robot):** [Make this year's robot](#make-this-years-robot)

1. [Set up your computer](#set-up-your-computer): pick **one**, not both
   - [Android Studio](#android-studio-windows-or-mac), **or**
   - [VS Code](#vs-code): [on a Mac](#vs-code-on-a-mac) or [on Windows](#vs-code-on-windows)
2. [Open the home page](#open-the-home-page), the way that matches what you picked
   - [With Android Studio](#with-android-studio), **or**
   - [With VS Code](#with-vs-code)
3. [Try your code without the robot](#try-your-code-without-the-robot)
4. [Send code to the robot](#send-code-to-the-robot)
5. [Drive with Generic TeleOp](#drive-with-generic-teleop)

**Made something every robot could use?** [Share it with every robot](#share-a-change-with-every-robot)

## Make this year's robot

![The framework is copied once to make each robot's repository. Robot code is written there. Changes that help every year are cherry-picked back to the framework](docs/images/framework-and-robots.svg)

This framework is the starting point for every robot, every year. **It isn't the place for a robot's code.** Do this once for each new robot:

1. On [the framework's GitHub page](https://github.com/Greenland-Robotics/ftc-framework), press **Use this template → Create a new repository**.
2. Name it after the robot and the year the season ends, like `Hilda-2027`.
3. Clone **that new repository** in the next section, and make all your changes there.

| Change | Where it goes |
|---|---|
| This robot's motor names, tuned numbers, buttons, Autos and TeleOps | The robot's repository |
| This year's game | The robot's repository |
| New hardware support, sdk parts, pictures and simulators, tools, fixes that help **every** year | The robot's repository first. Once it works, [share it with every robot](#share-a-change-with-every-robot) |

## Set up your computer

**Pick one: Android Studio or VS Code. You don't need both.** You only do this once.

In both, "your repository's address" is the green **Code** button on **your robot's** GitHub page, not the framework's.

### Android Studio (Windows or Mac)

1. Install [Android Studio](https://developer.android.com/studio) and [Git](https://git-scm.com/downloads).
2. In Android Studio, choose **File → New → Project from Version Control** (**Clone Repository** on the welcome screen) and paste your repository's address. Sign in to GitHub if it asks.
3. Wait for the bar at the bottom to finish. The first time takes several minutes and needs internet.

**Done!** Skip the VS Code part and go to [Open the home page](#with-android-studio).

### VS Code

Only if you did **not** pick Android Studio. Then pick your computer: [Mac](#vs-code-on-a-mac) or [Windows](#vs-code-on-windows).

#### VS Code on a Mac

Run all of these in the Mac's own **Terminal** app, not in VS Code. The second one installs everything that's missing (it asks first) and opens VS Code.
```bash
git clone <your repository's address> ~/src/my-robot
```
```bash
cd ~/src/my-robot && ./open-workspace
```
Then go back to the **Terminal** app and install `adb`, the tool that sends code over a USB cable. It has to be on the Mac itself, because the dev container (VS Code's terminal) can't see USB.
```bash
brew install --cask android-platform-tools
```
```bash
adb devices
```
If it says `brew: command not found`, run the commands Homebrew printed under "Next steps" when it was installed, then try again.

**Done!** Go to [Open the home page](#with-vs-code).

#### VS Code on Windows

1. Install [Git](https://git-scm.com/downloads), [Docker Desktop](https://docs.docker.com/get-docker/), [VS Code](https://code.visualstudio.com) with its **Dev Containers** extension, and [platform-tools](https://developer.android.com/tools/releases/platform-tools) (unzip it and add its folder to your `PATH`).
2. In VS Code, press `Ctrl+Shift+P`, choose **Git: Clone**, paste your repository's address, and open the folder.
3. Press `Ctrl+Shift+P` again and choose **Dev Containers: Reopen in Container**. The first time takes several minutes.

**Done!** Go to [Open the home page](#with-vs-code).

## Open the home page

The home page has a button for everything: try your code on a pretend robot, send it to the real one, play, and check your work.

### With Android Studio

1. In the drop-down next to the green ▶ at the top, pick **Home page** and press ▶. It opens in your browser.
2. Leave it running while you work. Press the red ■ when you're done.

**Page gone?** Run **Home page** again.

### With VS Code

1. Start the project:
   - **Mac:** in the **Terminal** app, go to the project's folder and run `./open-workspace`.
   - **Windows:** run `adb devices` in **Windows PowerShell** (not VS Code's terminal), then reopen the project in its container.
2. Go to **http://localhost:8800**.

**Page gone?** **Terminal → Run Task… → Open the home page**, then go to http://localhost:8800.

### What the buttons do

The robot's name is at the top: check that it's yours.

| Press | What it does |
|---|---|
| **Try my code** | Drives a pretend robot with your real code. No robot needed |
| **Send code to the robot** | Puts your code on the real robot |
| **Hive game**, **Tuning demo**, **All examples** | Press **Start**, wait, then press **Open it** |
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

## Send code to the robot

1. Turn the robot on and plug a USB cable from your computer into the Control Hub's **USB-C port**.
2. On the [home page](#open-the-home-page), press **Send code to the robot**.
3. Press **Send my code to the robot**.
4. On the Driver Station, pick your OpMode, press **INIT**, then **▶**.

| If you see... | Do this |
|---|---|
| **Can't find** the robot | Follow the steps on the page. Often it's a charge-only cable: try another. |
| **Your code has a mistake in it** | Fix the file and line it shows, then send again. |
| No page | [Open the home page](#open-the-home-page) again. |
| The wrong robot's name at the top | That page belongs to another project. Close it, and open the page from this one. |

No cable? Join the robot's Wi-Fi and press **Connect over Wi-Fi** on the page. More help is in the [setup guide](docs/setup.md).

## Drive with Generic TeleOp

**Generic TeleOp** is ready to drive a mecanum robot. No code to write.

![Gamepad 1: the left stick drives, the right stick turns, and holding the right bumper is slow](docs/images/generic-teleop-controls.svg)

1. **New robot?** Set the motor names and odometry in [`Constants.java`](pedro/src/pedro/Constants.java). Then run **Drive test** and [check that the wheels turn the right way](pedro/README.md#tuning-a-new-robot).
2. On the Driver Station, pick **Generic TeleOp** and press **INIT**.
3. Press **START + A** on the gamepad (**OPTIONS + ✕** on PlayStation), so it's gamepad 1.
4. Press **▶** and drive. Small stick movements are gentle, and the robot speeds up smoothly.

**Add your own buttons** (in your robot's repository): add a part in [`Robot.java`](robot/src/robot/Robot.java), then give it a button in [`GenericTeleOp.java`](robot/src/robot/opmode/GenericTeleOp.java). Both files have lines to start from: take away the `//`.

## Share a change with every robot

Some changes help every robot, every year: support for a new sensor, a new sdk part, a better simulator, a fix. Copy those from the robot's repository into this framework with `git cherry-pick`, so next year's robot starts with them.

**First, in the robot's repository:** put the shared change in **its own commit**, with none of that robot's numbers or buttons in it. Try it on the robot and merge it. Then open the repository's **Commits** page on GitHub and copy the commit's ID.

**Then, in a terminal on your computer.** This example brings a change over from `Hilda-2027`.

1. Get the framework and tell it where Hilda is. You only do this once.
   ```bash
   git clone https://github.com/Greenland-Robotics/ftc-framework.git ~/src/ftc-framework
   ```
   ```bash
   cd ~/src/ftc-framework && git remote add hilda https://github.com/Greenland-Robotics/Hilda-2027.git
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

**Robots that already exist don't get framework changes by themselves.** To bring one to this year's other robot, do the same steps the other way around: clone the robot's repository, and add the framework as the remote.

**Using Claude Code?** Ask: *"Bring the servo test from Hilda into the framework and open a PR."*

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
| `open-workspace`, [`scripts/`](scripts/bootstrap.sh), [`.devcontainer/`](.devcontainer/) | The dev container and the scripts that set it up. See [setup option A](docs/setup.md#a-vs-code-dev-container-recommended) | Rarely |
| [`.claude/skills/`](.claude/skills/greenland-ftc/SKILL.md) | The `greenland-ftc` skill: how the team changes, tests and ships code, for [Claude Code](#using-claude-code) | When the process changes |

Each folder's README explains what's inside and documents its classes.

## Where do I...

| I want to... | Go to |
|--------------|-------|
| Set up my computer and deploy to the robot | [Send code to the robot](#send-code-to-the-robot), in Android Studio or VS Code. Details: [`docs/setup.md`](docs/setup.md) |
| Read this year's game rules | The [FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual). Older games: [past seasons](https://ftc-resources.firstinspires.org/ftc/archive) |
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
| Practice the TeleOp and watch its tree, without a robot | Run the [hive game](docs/setup.md#try-it-without-a-robot-the-hive-game) |
| Add a library | `build.dependencies.gradle` |

## Quick start
1. [Make this year's robot](#make-this-years-robot): its own repository, made from this one. Then [set up your computer](#set-up-your-computer).
2. Set your drive motor names and odometry in [`Constants.java`](pedro/src/pedro/Constants.java), deploy, and run the **Pedro Pathing tuning** OpMode.
3. Add each mechanism to [`Robot.java`](robot/src/robot/Robot.java): usually one line with an [sdk part](sdk/README.md#parts), e.g. `lift = register(new Lift(hw.motor("lift")).limits(0, 3000));`.
4. Drive with [Generic TeleOp](#drive-with-generic-teleop) and add your buttons to it. For an Auto, or another TeleOp, copy `BoilerplateAuto.java` / `BoilerplateTeleOp.java` from [`examples/ftc/`](examples/ftc/) into `robot/src/robot/opmode/` and build your behavior trees. See the [robot guide](robot/README.md).
5. Rewrite your repository's README for your robot: keep [Set up your computer](#set-up-your-computer) first, then [Open the home page](#open-the-home-page) and [Send code to the robot](#send-code-to-the-robot), and add its game, buttons and configuration names. General docs stay here in the framework.

**No robot yet?** Right after cloning, run the hive game simulator: play a match of this season's game (watch the Auto, then drive the TeleOp with the keyboard) and watch the behavior tree react live. In a terminal, run `./gradlew :examples:hive` and open http://localhost:8765, or see [how to run it from VS Code or Android Studio](docs/setup.md#try-it-without-a-robot-the-hive-game).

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

This repo comes with a [Claude Code](https://claude.com/claude-code) skill, [`greenland-ftc`](.claude/skills/greenland-ftc/SKILL.md). It tells Claude how the team's repos fit together, whether a change belongs in the template and every robot or in this robot only, how to test it, and how to open the pull requests. It's also a good read for mentors.

To use it, open Claude Code in this repo's folder (in a terminal, `cd` into the repo and run `claude`; or open the folder in the Claude desktop app's Code tab or the VS Code extension). Then either:
- **Just ask.** Describe the change, for example *"add a second intake servo"* or *"should the new climber go in the template?"*. Claude loads the skill on its own when the task is about this code.
- **Or load it yourself** by typing `/greenland-ftc` first, then your request.

To check it's there, type `/` and look for `greenland-ftc` in the list. If the skill is out of date, change [`SKILL.md`](.claude/skills/greenland-ftc/SKILL.md) with a pull request, and make the same change in every robot repo.

## Questions?
- Each module's README documents its classes with purpose, usage and examples.
- For detailed code reference, browse the `.java` files in each module's `src/` folder.
- For path generation, use the [Pedro Pathing Visualizer](https://visualizer.pedropathing.com).
- For the game's rules, see the [FTC Competition Manual](https://ftc-resources.firstinspires.org/ftc/game/manual).
- For FTC SDK reference, see [FTC documentation](https://ftc-docs.firstinspires.org/).
- For advanced help, use an AI such as [Claude](https://claude.ai) or [ChatGPT](https://chatgpt.com) with your code attached
- If nothing else works, ask Josh.
