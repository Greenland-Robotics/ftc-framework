---
name: greenland-ftc
description: How Greenland Robotics' FTC code is organized and changed. Use before planning, making, testing or shipping any change in the ftc-framework template or a robot repo made from it (Hilda-2027, Tobor-2027, later robots), and when deciding whether a change belongs in the template and every robot or in one robot only. Covers the repos and how they relate, the module layout and sdk, the multi-repo PR process, testing in the dev container, deploying to a Control Hub, and the Driver Station tools (Drive test, Servo test, Tune mechanisms).
---

# Greenland Robotics FTC: preparing a change

Read this before changing any of the team's FTC repositories. It says where code lives, whether a change should go to one robot or to the template and every robot, how to test it, and how to ship it.

## The repositories

All in the `Greenland-Robotics` GitHub org:

| Repo | What it is |
|---|---|
| `ftc-framework` | **The template.** The framework, sdk, Pedro Pathing setup, examples, dev container, CI and docs. New robots are made from it with **Use this template**. |
| `Hilda-2027` | The first robot for the 2026-27 hive game. Made from the template on 2026-12-02. |
| `Tobor-2027` | The second robot for the 2026-27 season. Made from the template later the same day. |

**A template-made repo shares no git history with the template.** GitHub has no "sync from upstream" for it (that's only for forks), and `git merge` with the template would conflict on every file. So a template change reaches each robot through its **own PR in each repo** (see "Shipping a change").

The students are 5th and 6th graders. Anything they touch (Driver Station names, telemetry text, error messages, the deploy page) should be plain language they can act on without a mentor.

## How we got here (since 2026-12-02)

1. **Hilda bootstrap** (Hilda-2027 PR #1, branch `claude/robot-bootstrap-hive-f971c1`):
   - hive field symmetry (`ROTATE`);
   - Hive TeleOp, plus a robot-centric version used to fix the drive motor directions;
   - flywheel on two motors, roller intake, `dustpan` and `gate` servos.
2. **Template PR #8:**
   - `sdk.hardware.MotorPair` (two motors as one);
   - the **Drive test** OpMode;
   - a CI fix. The FTC-examples step used to `sed` the template's commented-out `Robot.java` lines and clashed with any team that had its own `intake`. Examples now go in as `ExampleIntake` / `robot.exampleIntake`, next to the `drive` line. The season step removes the team's own `opmode/*.java` and `subsystems/*.java` first.
3. **Tobor-2027** was created from the template after #8.
4. **Servo test** OpMode: template #9, Tobor #1, Hilda #2.
5. **USB deploy** (`scripts/deploy-usb.sh`, task **Deploy to robot (USB)**): template #10, Tobor #2, Hilda #3.
6. **"Send code to the robot" page** (`scripts/deploy-page/`, http://localhost:8770, starts with the dev container), and Pedro's `Tuning` OpMode renamed **Pedro Pathing tuning**: template #11, Tobor #3, Hilda #4.
7. **Digital twin and home page** (`twin/`, `scripts/home/`), and gentler driving in `DriveControls` (`stickCurve`, `easeIn`): template #16, Tobor #9, Hilda #10. Hilda's **Hive TeleOp** became robot-centric; **Hive TeleOp (field-centric)** keeps the old way.

Since step 4, every template change has gone to all three repos with the same PR, each merged after its CI passed.

## The code: modules and where things go

```
robot ──► pedro ──► sdk ──► framework
  └──► FtcRobotController (FTC SDK app shell, never edit)
```

| Module | Package | What goes there |
|---|---|---|
| `framework/` | `behavior.*`, `subsystem`, `util` | Behavior tree nodes, `Subsystem`. Plain Java, unit-tested. Rarely changed. |
| `sdk/` | `sdk.parts` (`Lift`, `Arm`, `Roller`, `ServoPart`, `Flywheel`), `sdk.hardware` (`Motor`, `Servo`, `MotorPair`, `SimMotor`), `sdk.teleop`, `sdk.auto`, `sdk.tuning`, `sdk.vision`, `sdk.ftc` | Ready-made parts. **Only `sdk.ftc` may import the FTC SDK**: everything else is plain Java, unit-tested on a laptop and run by the hive simulator. |
| `pedro/` | `pedro` | `Constants.java` (drive motor names and directions, Pinpoint odometry), the `Drive` subsystem, **Pedro Pathing tuning**. |
| `robot/` | `robot`, `robot.control`, `robot.opmode`, `robot.subsystems` | The robot. `Robot.java` is the only place that uses the hardware map. `control/` holds the OpMode base classes and the shared tools (Drive test, Servo test, Tune mechanisms). |
| `examples/` | | Copy-from examples, past seasons and the hive game simulator. Never built into the app, but compiled by CI. |
| `scripts/`, `.devcontainer/`, `.vscode/`, `open-workspace` | | Dev container, deploy script and page, VS Code tasks. |

Each module's README documents its classes. **The root README is different in each repo:** a robot's is about that robot (sending code, buttons, configuration names, the game), and general docs live in the template's. Setup steps live only in `docs/setup.md` (one section per environment), and the README links to it first, then has "Open the home page", "Try your code without the robot" and "Send code to the robot". They are nearly the same in every repo, so change them everywhere. Update a robot's README when its buttons or hardware change.

Rules the code follows:
- **No `while` loops or `sleep()` in behaviors or `runLoop()`.** The base classes run the loop; use `delay`, `waitUntil` and behaviors.
- **OpModes carry `///@author <name>`** above `@TeleOp` / `@Autonomous`.
- **Gamepads:** `driver` is gamepad 1 and drives (built into `TeleOpBase`); `operator` is gamepad 2. Sticks read positive when pushed up.
- **Hardware is fetched by name** with `hw.motor(...)` / `hw.servo(...)`. A wrong name fails at INIT with the list of configured names.

## Template or one robot?

Put a change in the **template and every robot** when it would help any robot, any season:
- sdk parts and hardware helpers (`MotorPair`);
- tools on the Driver Station (Drive test, Servo test);
- the dev container, deploy scripts and page, VS Code tasks;
- CI;
- docs and troubleshooting notes;
- clearer names and messages for students.

Keep it in **one robot's repo** when it describes that robot:
- hardware names;
- motor directions in `Constants.java`;
- servo positions, flywheel rpm and other tuned numbers;
- that robot's TeleOp and Auto bindings and its season subsystems.

If a robot-only change turns out to be generic (for example a helper class in `robot/subsystems/`), promote it: make it generic in the template's sdk with a test, ship it to all repos, then switch the robot to the sdk version.

When unsure, ask the user. Say which repos you'd change and why.

## Shipping a change to the template and every robot

1. **Clone fresh into a scratch folder**, never the user's working checkout: `gh repo clone Greenland-Robotics/<repo>`. Branch from `main` with a short descriptive name. The user often has `~/src/Hilda-2027` checked out on a feature branch; leave it alone unless they ask.
2. **Make the change in the template first** and test it (below).
3. **Make one patch:** `git diff main <branch> --binary > change.patch`.
4. **Apply it to each robot**, branched from its own up-to-date `main`. Check first with `git apply --check`. Robot repos made earlier have older docs, so a README hunk may not apply. Apply the rest with `--exclude=<file>`, then make the same edit by hand in that repo's wording. Make sure no robot-specific file gets overwritten.
5. **Push and open one PR per repo**, with the same title and body. The body says what changed, why, and exactly how it was tested, including what wasn't tested (for example "not run on a robot").
6. **Merge only after that repo's CI passes, and only when the user has asked to merge.** Auto-merge is off and `main` has no required checks, so wait for each run (for example a single background `gh run watch <id> --exit-status`), then `gh pr merge <n> --merge --delete-branch`. Merge commits, not squash, match the repos' history. Confirm the file is on `main` afterwards.
7. **Tell the user to pull `main`** into any open feature branch, and to **Rebuild Container** if `.devcontainer/` changed.

For a one-robot change, do steps 1, 2, 5 and 6 in that robot's repo only.

## Testing

**Every CI step, locally, in the real dev container image.** The Mac has no Android SDK and only a newer JDK, so build in the image `ghcr.io/greenland-robotics/ftc-framework/devcontainer:latest` (JDK 17, Android SDK, adb; linux/amd64, run through Rosetta). Docker quirks on this Mac:
- `DOCKER_HOST` points at another Colima VM (`buds`). The dev container's VM is the `colima-ftc` context, so use `DOCKER_HOST= docker --context colima-ftc ...` whenever the real setup matters (USB/`adb`, ports). Plain `docker` works for builds alone.
- Colima only shares the home folder, so **mounts from `/private/tmp` (scratchpads) show up empty.** Stream files in with `tar ... | docker run -i ... tar -x`, or `docker cp`.
- Reuse the Gradle cache volume, `-v ftc-framework-gradle:/home/vscode/.gradle`, and set `-e GRADLE_OPTS=-Dorg.gradle.vfs.watch=false`.

[`scripts/run-ci.sh`](scripts/run-ci.sh) next to this file (`.claude/skills/greenland-ftc/scripts/run-ci.sh`) replays every `run:` step of a repo's `.github/workflows/ci.yml` on a copy of it, inside the container:
- framework and sdk tests;
- the robot app;
- the FTC examples;
- each past-season robot;
- the general example.

```bash
# PARENT holds the repo folder REPO; W is any empty scratch folder
cp .claude/skills/greenland-ftc/scripts/run-ci.sh "$W/" &&   # from the repo root
COPYFILE_DISABLE=1 tar -C "$PARENT" --exclude='*/build' --exclude='*/.gradle' -cf "$W/repo.tar" "$REPO" &&
COPYFILE_DISABLE=1 tar -C "$W" -cf - run-ci.sh repo.tar | docker run --rm -i --platform=linux/amd64 \
  -e GRADLE_OPTS=-Dorg.gradle.vfs.watch=false -v ftc-framework-gradle:/home/vscode/.gradle -u vscode \
  ghcr.io/greenland-robotics/ftc-framework/devcontainer:latest \
  bash -c "mkdir -p /tmp/in /tmp/src && tar -xf - -C /tmp/in && tar -xf /tmp/in/repo.tar -C /tmp/src && bash /tmp/in/run-ci.sh /tmp/src/$REPO" \
  > "$W/ci.log" 2>&1; grep -E '^####|error:|FAILED|^== ' "$W/ci.log"
```
It prints `#### ALL STEPS PASSED for <repo>`. Run it in the background; it takes several minutes. A plain compile check is faster: `./gradlew -q :robot:compileDebugJavaWithJavac` in the same image.

**Unit tests** live in `framework/test` and `sdk/test` (JUnit 5, with fakes like `sdk.FakeMotor`). New sdk code gets a test there.

**The digital twin** (`twin/`, http://localhost:8780, `./gradlew :robot:twin`) runs the robot's real OpModes, FTC SDK and Pedro Pathing on a simulated robot and field, and reloads when a file is saved. Try TeleOp and Auto changes there first; `java twin/Twin.java --check` presses INIT on every OpMode. `twin/robot.xml`, `twin/robot.properties` and `twin/game/` belong to one robot or season: never overwrite them when copying a template change to a robot. A new device in `Robot.java` also goes in that robot's `twin/robot.xml`. The `new-game` skill sets up a new season.

How to use the twin when you change something:
- **Robot behavior goes in the robot's code; the twin only shows whether it works.** Gentler sticks, speed limits, driving directions, servo positions and the like go in `sdk/`, `pedro/` or `robot/`, where the real robot runs them too. Never change the twin (its page, keyboard, gamepads or physics) to make the robot drive or feel better: the real robot wouldn't get it. Example: less touchy sticks are `DriveControls.stickCurve` and `easeIn` in the sdk, used by the TeleOp.
- **Change the twin only to match the real robot or to make the page easier to use.** A measured number goes in `twin/robot.properties`. If the twin and the robot disagree, the robot is right.
- **Prove a change with numbers, before and after.** Run the real OpMode in the twin, push the same buttons and sticks with the old and the new code, and compare (speed at each stick position, how far a quick tap moves it, where an Auto ends). The page's own commands can be scripted: `POST /do` with `init <OpMode>`, `start`, `stop`, `reset`, `place <x> <y> <degrees>` or `pad <1 or 2> <lx> <ly> <rx> <ry> <lt> <rt> <buttons>` (up on a stick is negative), and read `/events`.
- **Try it the way a student would too:** pick the OpMode on the page, press INIT and ▶ Start, and use the keyboard. A key is always a full stick, so test part-way pushes with a gamepad, the stick on the page, or a script.
- **Then say what still needs the real robot.** Friction, coasting and anything marked as a guess in `robot.properties` are only estimates, so feel and tuned numbers get a last check on the robot.

**The hive simulator** (`./gradlew :examples:hive`, http://localhost:8765) runs the sdk parts with pretend motors, which is handy for behavior changes without a robot.

**Web pages** (like the deploy page): run them in a container in `colima-ftc` with `-p 127.0.0.1:<port>:<port>`, and open them in the built-in browser pane. To show states you can't produce for real (sending, compile error, success), replace `window.fetch` in that tab with mocked status data. That changes nothing on disk. Stop the preview container afterwards, and tell the user not to press real buttons in a preview made from a stale copy.

**On the robot:** only the user deploys to a robot, or you do it after asking. Installing replaces the app on whatever hub is plugged in. Read-only checks are fine, through the Mac's `adb` from a container: `adb -H host.docker.internal -P 5037 devices -l`.

**Known build problem:** `No file known for: classesNN.dex` in `:robot:packageDebug` means stale incremental state, not a code problem. Fix it with `:robot:clean` (or the **Clean** task), then build again.

**Python** in the image is Debian's minimal one, without `json` and most of the standard library. Write container tools in Java (a single-file `java Foo.java` with `com.sun.net.httpserver`) or bash.

## Deploying to a Control Hub

- **The home page** (`scripts/home`, http://localhost:8800, `:robot:home`, Android Studio's **Home page**) is where students start. It starts the digital twin and the send-code page, and has a button for every Gradle task. **A new Gradle task goes in `TOOLS` in `Home.java`**, with plain words; CI checks it with `java scripts/home/Home.java --check`.
- **The "Send code to the robot" page** (students open it from the home page): http://localhost:8770 in the dev container. In Android Studio (Windows or Mac), the **Send code page** run configuration starts it through `:robot:deployPage` (`gradle/deploy-page.gradle`), with Android Studio's own Java and `adb`; a second project's page moves to the next port. `scripts/deploy-page/test-windows.ps1` tests it on a Windows runner in the template's CI, with a pretend hub. Check the dev container too when you change the page. It finds the hub over USB or Wi-Fi, and one button builds, installs and starts the app. The code is in `scripts/deploy-page/DeployPage.java` and `index.html`.
- **USB:** the container can't see USB. It uses the Mac's `adb` server at `host.docker.internal:5037`, which works even though that server only listens on the Mac's loopback. One-time setup: `brew install --cask android-platform-tools`, and after a restart, `adb devices` (or `./open-workspace`, which starts it). Script: `scripts/deploy-usb.sh [--check]`.
- **Wi-Fi:** join the hub's network, then `adb connect 192.168.43.1:5555`. *offline* or *failed to connect* almost always means the Mac fell back to another Wi-Fi network. A phone hotspot over a USB cable keeps internet while Wi-Fi stays on the hub.

## Driver Station tools and gotchas

- **TeleOp list:** the **Tuning** group holds *Drive test* (robot-centric driving, to check motor directions), *Servo test* (pick a servo, then nudge it with the dpad and bumpers to read positions) and *Tune mechanisms* (auto-tune lifts, arms and flywheels). Pedro's own OpMode is **Pedro Pathing tuning**. Its INIT menu must have something picked before ▶, or it crashes with "No OpMode selected!".
- **If a new OpMode is missing,** use ⋮ → Restart Robot, then check the app was really reinstalled.
- **Configuration names** must match the code exactly (lowercase, no spaces). The drive code (Pedro) looks up `fl`, `bl`, `br`, `fr`, then `pinpoint`, so the name in an error is the first one missing. A device configured as the wrong type (a motor named like a servo) shows as "No servo named …".
- **Servos:** both ends of a mechanism's travel can look like "down" with "up" in the middle, as Hilda's dustpan did. Find positions with Servo test before setting constants.
