# Digital twin

Try your TeleOps and Autos on a pretend robot in the browser. No robot, no deploying: **save a file and the twin runs it about a second later.**

## Open it

Press **Try my code** on the home page (http://localhost:8800 in the dev container). Or open only the twin:

| Where | How |
|---|---|
| VS Code | **Terminal** → **Run Task…** → **Open the digital twin** |
| Android Studio | Pick **Digital twin** next to ▶ and press Run |
| Terminal | `./gradlew :robot:twin` |

## Use it

1. Pick an OpMode, press **INIT**, then **▶ Start**. It works like the Driver Station.
2. Drive with a real gamepad plugged into the computer, the gamepads on the page, or the keyboard (the keys are written on the buttons).
3. Change your code and save. An Auto runs again from its start; a TeleOp carries on where the robot is.

**To start over:** **Reset field** (or Enter) puts the robot and the pieces back and presses INIT again. **Restart everything** is like switching the robot off and on.

If your code has a mistake, the page shows the file and the line, and keeps running the last version that worked.

The dashed outline is where your code *thinks* the robot is. Far from the real one? The odometry or the starting pose is off, or you dragged the robot (the code can't see that). There's no outline in a TeleOp with no Auto before it: nobody told the code where the robot started, so it counts from (0, 0).

## Is it the same as the real robot?

**The same:** your code, the FTC SDK, Pedro Pathing and the Pinpoint driver. They're the ones that go on the robot, compiled the same way.

**Pretend:** the motors, servos, sensors and the field. They're only as good as the numbers in [`robot.properties`](robot.properties).

**Make it more like your robot:**
1. Press **Robot settings** on the twin's page. **Just a guess** means nobody has measured it yet.
2. Measure it on the real robot, type the number in and press **Save**. The twin uses it right away.
3. Commit `twin/robot.properties`, so everyone gets it. The page shows what changed since the last commit.

**Not there:** cameras, other robots, a battery running down, and parts that jam, slip or break. Before a match, always try it on the real robot too.

| File | What it says |
|---|---|
| [`robot.xml`](robot.xml) | The devices and their names, like **Configure Robot** on the Driver Station. **Copy names and tuning from the robot** on the page gets the real one. New motor or servo? Add it here |
| [`robot.properties`](robot.properties) | Size, weight, wheels, which way motors are mounted |
| [`game/game/ThisYearsGame.java`](game/game/ThisYearsGame.java) | The field, the pieces and the points |

Don't change `robot.properties` to make wrong code drive right. If `Constants.java` is wrong, the twin should drive wrong too: that's how you find out.

## A new season

Open [Claude Code](https://claude.com/claude-code) in this repository and type `/new-game`. It reads the published game manual, or you explain the game, and it writes `ThisYearsGame.java`.

By hand: `reset` puts out the field, `step` runs the rules, and `draw` draws the goals. [`Game.java`](engine/twin/Game.java) and [`World.java`](engine/twin/World.java) say what you can use. Inches, with (0, 0) at the audience's left corner: x goes right, y goes away from the audience. That's the same as Pedro Pathing.

## How it works

`Twin.java` watches the code, compiles it and serves the page. `engine/` is the pretend robot: it runs OpModes the way the Robot Controller app does, with pretend electronics under the real FTC SDK. `android/` fills in the few Android classes the SDK needs. CI runs `java twin/Twin.java --check`, which presses INIT on every OpMode.
