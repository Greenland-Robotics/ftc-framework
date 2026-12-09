# examples

Code to learn from and copy. **Nothing in this folder is built into the robot app**, so you can't break the build by editing it.

| Folder | What it is | Needs |
|--------|------------|-------|
| [`general/`](general/) | How behavior trees work on their own. Runs on any computer | The `framework` module and the sdk's plain-Java parts |
| [`ftc/`](ftc/) | OpModes built on `AutoBase`/`TeleOpBase`, a subsystem written from scratch, and [whole robots for past seasons](ftc/seasons/) | The FTC SDK, `sdk`, `pedro` and the `robot` module |

## general/
| File | Shows |
|------|-------|
| [`BehaviorBasics.java`](general/BehaviorBasics.java) | `sequence`, `parallel`, `selector` with `retry`, a `reactiveSequence` guard halting an arm, `withTimeout`, and a custom `Action`, shown live in the behavior tree visualizer |
| [`visualizer/`](general/visualizer/) | The behavior tree visualizer: runs a tree on your computer and shows it in a web page |
| [`tunedemo/`](general/tunedemo/) | The sdk's auto-tuner tuning a simulated lift, arm or flywheel, then test moves with the gains it found, with a live graph. See [Tuning](../sdk/README.md#tuning) |

### Running the behavior tree visualizer
**Every example in one page:** run **Examples** and pick one from the **Example** drop-down at the top of the page (behavior tree basics, the tuning demo). Play, Step and Restart work on the one you picked; switching stops it and starts the new one.

| Where | How |
|-------|-----|
| VS Code (with or without the dev container) | **Run and Debug** (▷ in the sidebar) → **Examples**, or **Terminal** → **Run Task…** → **Run examples** |
| Android Studio | Choose **Examples** in the run configuration dropdown next to ▶ and press Run |
| Terminal | `./gradlew :examples:run` |

Then open **http://localhost:8765** (it opens by itself when not in a container). Stop the program to quit. Each example can also run on its own (**Tuning demo**, or `./gradlew :examples:tune`).

The page shows every node in the tree and what is happening to it:
- **Step** calls `runner.tick()` once, so you can follow a single tick through the tree. The nodes ticked in that step glow: that is the path the tick took.
- **Play** ticks every 20 ms, like an OpMode. Use **Speed** to slow it down. `delay` and `withTimeout` still go by the clock, not by ticks.
- **Restart** builds the tree again.
- Each node's color is what it returned the last time it was ticked (`RUNNING`, `SUCCESS`, `FAILURE`), or orange if its parent **halted** it. It also shows how many times it was ticked, restarted and halted. Watch the `reactiveSequence` re-tick its battery check every step, and halt the arm when the check fails.
- Anything a node prints appears under that node and in **Printed**. **Robot state** shows the values passed to `watch(...)`.
- Click ▼ on a node to fold it up (Alt-click folds everything inside it too). A folded node still lists what is running inside it. **Collapse** folds everything except the top two levels and anything running in parallel; **Expand all** opens it all again. What you fold stays folded after Restart.
- Drag the bar between the tree and the side panels to give either more room; double-click it to reset. With a field, **⛶ Full screen** (or double-clicking the field) shows just the field, as big as it fits, with what the tree is running listed underneath. <kbd>Esc</kbd> leaves.
- Name a node with `.named("...")` (e.g. `condition(() -> gamepad1.a).named("A held?")`) and the page shows that name instead of just `Condition`.

If port 8765 is taken, pick another: `./gradlew :examples:run -Dvisualizer.port=8766` (add `-Dvisualizer.browser=false` to not open a browser).

In the dev container, VS Code forwards port 8765 to your computer (see `forwardPorts` in [`.devcontainer/devcontainer.json`](../.devcontainer/devcontainer.json)), so the same address works in your normal browser. If it doesn't open, check the **Ports** tab in VS Code's bottom panel.

To just print, without the web page:
```bash
./gradlew :examples:run --args=--console
```

To visualize your own tree, copy `BehaviorBasics.java`, change `routine()` and `setUp`, and add it to the drop-down in [`Examples.java`](general/Examples.java):
```java
public static void setUp(TreeVisualizer visualizer) {
    visualizer
            .routine(MyTree::routine)                // Called again on Restart: reset your "robot" in it
            .watch("arm position", () -> armPosition);
}

// Examples.java
.example("My tree", MyTree::setUp)
```
It works with custom nodes too: it finds each node's children with reflection. It is only for running on a computer, so it isn't part of the robot app.

For a simulated robot, the visualizer can also draw a picture next to the tree and pass keys to your program ([a finished game](#2-a-game-that-shows-the-behavior-tree) uses all of these):

| Method | Does |
|--------|------|
| `.afterEachTick(() -> ...)` | Runs after every tick: move your pretend world one loop |
| `.scene(() -> json)` | Draws shapes (rectangles, circles, lines, text) next to the tree, many times a second. See [`FieldDrawing.java`](https://github.com/Greenland-Robotics/ftc-framework/blob/5a05218/examples/general/hive/FieldDrawing.java) |
| `.key("Drive forward", "ArrowUp")` | Passes that key to the program instead of using it as a page shortcut, and lists it under **Controls**. Read it with `isHeld("ArrowUp")` |
| `.setting("Match", value -> ..., "A", "B")` | A drop-down in the page; changing it calls your code and restarts |

### The tuning demo
| Where | How |
|-------|-----|
| VS Code | **Run and Debug** → **Tuning demo**, or **Run Task…** → **Run tuning demo** |
| Android Studio | The **Tuning demo** run configuration |
| Terminal | `./gradlew :examples:tune` |

Open **http://localhost:8765**, pick the mechanism from the drop-down and press **Play**. The tree runs `Auto-tune`, then a few moves with the gains it found; the picture shows the mechanism and a graph of where it is against where it's going. **Robot state** shows the gains as they change, and the console prints the tuner's report. It is the same code the **Tune mechanisms** OpMode runs on the robot; only the motor is a [`SimMotor`](../sdk/src/sdk/hardware/SimMotor.java).

## Add a game

The framework has no game in it, because the game changes every year. Add it in **your robot's repository**. There are two ways, and most teams only need the first.

### 1. The game in the digital twin (do this one)

Your real code plays this year's game on the pretend robot.

1. Open Claude Code in your robot's repository and type `/new-game`. It reads the [game manual](https://ftc-resources.firstinspires.org/ftc/game/manual), or you explain the game to it.
2. It writes **one file**: [`ThisYearsGame.java`](../twin/game/game/ThisYearsGame.java).
3. Press **Try my code** on the home page to play it.

By hand, or to change it later: [A new season](../twin/README.md#a-new-season).

### 2. A game that shows the behavior tree

A small game of its own, with pretend robots, next to a live picture of the tree. It's good for trying out a strategy before the robot exists. It's more work: you write the field, the robots and the rules.

**See a finished one:** [a past season's game](https://github.com/Greenland-Robotics/ftc-framework/tree/5a05218/examples/general/hive). Start with `HiveMatch.java` (it connects everything), then `HiveRoutines.java` (the trees), `Field.java` (the rules) and `FieldDrawing.java` (the picture).

Say yours is called `mygame`. These are all the places it goes:

| File | Add |
|---|---|
| `examples/general/mygame/MyGame.java` | The game. Its `setUp(TreeVisualizer)` calls `.routine`, `.afterEachTick`, `.scene` and `.key` ([what they do](#running-the-behavior-tree-visualizer)), and its `main` starts it |
| [`examples/general/Examples.java`](general/Examples.java) | `.example("My game", MyGame::setUp)`, so it's in the drop-down under **All examples** |

That's enough to play it. To give it its own button on the home page too:

| File | Add |
|---|---|
| [`examples/build.gradle`](build.gradle) | A `mygame` task: copy the `tune` one |
| [`scripts/home/Home.java`](../scripts/home/Home.java) | A line in `TOOLS`: copy the `tune` one |
| [`.vscode/tasks.json`](../.vscode/tasks.json) | A **Run my game** task: copy **Run tuning demo** |
| `.run/My game.run.xml` | The Android Studio button: copy `Tuning demo.run.xml` |

`java scripts/home/Home.java --check` fails if your new task has no button anywhere. CI runs it too.

## ftc/
Copy these into `robot/src/robot/opmode/` (OpModes) or `robot/src/robot/subsystems/` (subsystems). Their `package` lines already match those folders.

| File | What it is |
|------|------------|
| [`BoilerplateAuto.java`](ftc/BoilerplateAuto.java) | Empty Auto to start from |
| [`BoilerplateTeleOp.java`](ftc/BoilerplateTeleOp.java) | Empty TeleOp to start from |
| [`Intake.java`](ftc/Intake.java) | A subsystem written from scratch (no sdk part): owns a motor and a sensor, offers `collect()`/`eject()`/`run()` and `hasSample()`, with a custom `Action` inside. For a real intake, an sdk `Roller` does all this in one line |
| [`ExampleAuto.java`](ftc/ExampleAuto.java) | Scores, tries to grab another sample, and uses a `selector` to park if that fails |
| [`ExampleTeleOp.java`](ftc/ExampleTeleOp.java) | A TeleOp with `onPress`, `toggleOnPress` and `whileHeld` bindings on `driver`/`operator`, and a timed park |
| [`seasons/`](ftc/seasons/) | Whole robots (Robot, season subsystems, TeleOp, Auto) for DECODE, INTO THE DEEP and CENTERSTAGE, built from sdk parts |

`ExampleAuto` and `ExampleTeleOp` use `robot.intake`: copy `Intake.java` into `robot/src/robot/subsystems/` and register it in `Robot.java` (the comments there show how). Rename the hardware names (`"intake"`, `"intakeSensor"`) to match your robot's configuration.
