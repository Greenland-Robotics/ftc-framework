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

## Plan a path

Draw where the robot drives, and the twin writes the Auto for you.

### On the pretend robot

![Plan a path: four numbered points on the field joined by a line, and a list of the points below with the Save as an Auto button](../docs/images/plan-a-path.png)

1. Pick your **Alliance** under the field, then press **Plan a path**. Point 1 is where the robot is now. Drag it to where your Auto starts.
2. Click the field to add points. Drag a point to move it, or the dot on its nose to turn the robot.
3. Choose how it gets to each point:
   - **Turn on the way**: it turns while it drives.
   - **Drive nose first** or **Drive backward**: it follows the line, like a car.
   - **Bend**: adds a white dot. Drag it to curve around something.
4. Type a name and press **Save as an Auto**. It goes in `robot/src/robot/opmode/`.
5. Press **INIT**. Pick your alliance on the Auto's menu with the dpad on gamepad 1, then press **▶ Start**.

![The pretend robot driving along the planned path during the Auto](../docs/images/plan-a-path-driving.png)

You only draw it once: the code flips it for the other alliance, the way `SYMMETRY` in `Robot.java` says.

### Do something at a point

Open the file and add it between two paths in `routine()`. This one waits half a second at point 2 (`delay` comes from `behavior.Behaviors`):

```java
return sequence(
        robot.drive.follow(path1()),
        delay(0.5),                     // Or run your intake, raise your lift...
        robot.drive.follow(path2()));
```

You can still change the path later: press **Plan a path**, open it from **Open a saved path...**, and save. Your own code stays. Only the part between the two `path planner` marks gets replaced.

### On the real robot

The real robot runs the same file.

1. **Once for each robot:** [tune Pedro Pathing](../pedro/README.md#tuning-a-new-robot). Before that, the real robot won't follow the line.
2. Commit the new Auto, then [send your code to the robot](../README.md#send-code-to-the-robot).
3. Put the robot on **point 1**. `x` and `y` on the page are where the **middle** of the robot goes, in inches from the audience's left corner. Use a tape measure, and face it the way the picture shows.
4. Clear the field. On the Driver Station, pick your Auto and press **INIT**. Pick your alliance with the dpad, then press **▶**. Keep a finger near **■** the first time.

**It went to the wrong place?** Check these in order:

| Check | Fix |
|---|---|
| Did it start on point 1, facing the right way? | Put it there again. Being a little off at the start makes it off everywhere |
| Was the right alliance picked? | Pick it during INIT |
| Does it wobble, or miss by more each time it drives? | [Tune Pedro Pathing](../pedro/README.md#tuning-a-new-robot) again |
| Does it always miss the same point by a little? | Move that point on the page, save, and send the code again |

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
