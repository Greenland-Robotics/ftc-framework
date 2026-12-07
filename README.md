# Greenland Robotics FTC Framework

A template for FIRST Tech Challenge robots. Build Autos and TeleOps as **behavior trees**: small building blocks ("drive this path", "collect a sample", "try this, otherwise that") combined into routines, instead of long `while` loops. Each mechanism is a **subsystem** that owns its hardware, and the **sdk** has ready-made ones for what most games need (lifts, arms, intakes, claws, flywheels, an Auto menu, a camera). [Pedro Pathing](https://pedropathing.com) handles driving and path following.

Works with **Android Studio** and **VS Code**, including a dev container that needs no Java or Android SDK on your computer: just run `./open-workspace`.

## Repository map

```
ftc-framework/
├── robot/               ← YOUR ROBOT CODE: subsystems, OpModes
├── sdk/                 ← Ready-made parts (Lift, Arm, Roller, ServoPart, Flywheel), gamepads, Auto menu, vision
├── framework/           ← The behavior tree framework (sequence, selector, Action, ...)
├── pedro/               ← Pedro Pathing: drivetrain config, tuning OpModes, the Drive subsystem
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
| [`docs/`](docs/setup.md) | Setup guide and licenses | Never |
| `FtcRobotController/` | The FTC Robot Controller app shell | Never |
| `open-workspace`, [`scripts/`](scripts/bootstrap.sh), [`.devcontainer/`](.devcontainer/) | The dev container and the scripts that set it up. See [setup option A](docs/setup.md#a-vs-code-dev-container-recommended) | Rarely |
| [`.claude/skills/`](.claude/skills/greenland-ftc/SKILL.md) | The `greenland-ftc` skill: how the team changes, tests and ships code, for [Claude Code](#using-claude-code) | When the process changes |

Each folder's README explains what's inside and documents its classes.

## Where do I...

| I want to... | Go to |
|--------------|-------|
| Set up my computer and deploy to the robot | [Send code to the robot](#send-code-to-the-robot), in Android Studio or VS Code. Details: [`docs/setup.md`](docs/setup.md) |
| Write an Auto or TeleOp | Copy a boilerplate from [`examples/ftc/`](examples/ftc/) into [`robot/src/robot/opmode/`](robot/src/robot/opmode/) |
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
1. Click **Use this template** on GitHub to create your team's repository, then open it in [Android Studio](#android-studio-windows-or-mac) or [VS Code](#vs-code-dev-container).
2. Set your drive motor names and odometry in [`Constants.java`](pedro/src/pedro/Constants.java), deploy, and run the **Pedro Pathing tuning** OpMode.
3. Add each mechanism to [`Robot.java`](robot/src/robot/Robot.java): usually one line with an [sdk part](sdk/README.md#parts), e.g. `lift = register(new Lift(hw.motor("lift")).limits(0, 3000));`.
4. Copy `BoilerplateAuto.java` / `BoilerplateTeleOp.java` from [`examples/ftc/`](examples/ftc/) into `robot/src/robot/opmode/` and build your behavior trees. See the [robot guide](robot/README.md).
5. Rewrite your repository's README for your robot: keep [Send code to the robot](#send-code-to-the-robot), and add its game, buttons and configuration names. General docs stay here in the framework.

**No robot yet?** Right after cloning, run the hive game simulator: play a match of this season's game (watch the Auto, then drive the TeleOp with the keyboard) and watch the behavior tree react live. In a terminal, run `./gradlew :examples:hive` and open http://localhost:8765, or see [how to run it from VS Code or Android Studio](docs/setup.md#try-it-without-a-robot-the-hive-game).

## Send code to the robot

Plug the Control Hub's **USB-C port** into your computer and turn the robot on. Then use whichever editor you have. Both open the same **Send code to the robot** page.

### Android Studio (Windows or Mac)

**Once:**
1. Install [Android Studio](https://developer.android.com/studio) and [Git](https://git-scm.com/downloads).
2. In Android Studio, choose **File → New → Project from Version Control** and paste your repository's URL. Sign in to GitHub if it asks.
3. Wait for the bar at the bottom to finish. The first time takes several minutes and needs internet.

**Every time:**
1. In the drop-down next to the green ▶ at the top, pick **Send code page** and press ▶. The page opens in your browser.
2. Press **Send my code to the robot**.
3. On the Driver Station, pick your OpMode, press **INIT**, then **▶**.

Leave it running while you work, and press the red ■ when you're done.

### VS Code (dev container)

**Once, on a Mac:** run these in Terminal. The second one installs what's missing and opens VS Code.
```bash
git clone <your repository URL> ~/src/my-robot
```
```bash
cd ~/src/my-robot && ./open-workspace
```
**Once, on Windows:** install [Docker Desktop](https://docs.docker.com/get-docker/), [VS Code](https://code.visualstudio.com) with the **Dev Containers** extension, and [platform-tools](https://developer.android.com/tools/releases/platform-tools) (add its folder to your `PATH`). Clone this repo and open its folder in VS Code.

**Every time:**
1. Open VS Code: `./open-workspace` on a Mac. On Windows, run `adb devices` in a terminal, then in VS Code press `Ctrl+Shift+P` and choose **Dev Containers: Reopen in Container**.
2. Open **http://localhost:8770**. It's already running, and opens by itself the first time.
3. Press **Send my code to the robot**.

### If it doesn't work

| What you see | What to do |
|---|---|
| **Can't find the robot** | Follow the steps on the page. Often it's a charge-only cable: try another. |
| **Your code has a mistake in it** | Fix the file and line it shows, then send again. |
| **No page** | Android Studio: run **Send code page** again. VS Code: **Terminal → Run Task… → Open the send-code page**. |
| **The wrong robot's name at the top** | That page belongs to the other project. Close it, and open the page from this one. |

No cable? Join the robot's Wi-Fi and press **Connect over Wi-Fi** on the page. More help is in the [setup guide](docs/setup.md).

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
- For FTC SDK reference, see [FTC documentation](https://ftc-docs.firstinspires.org/).
- For advanced help, use an AI such as [Claude](https://claude.ai) or [ChatGPT](https://chatgpt.com) with your code attached
- If nothing else works, ask Josh.
