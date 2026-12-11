# Testing

No Android SDK on the computer is needed: build in the dev container image.

**All of CI's `build` job:** from the repo root, in the background (several minutes):
```bash
.claude/skills/ftc-framework/scripts/test-in-container.sh
```
It tests the working tree, uncommitted changes included, and ends with `#### ALL STEPS PASSED`. The Windows job runs only on GitHub.

**One Gradle task instead:** pass it, like `test-in-container.sh ./gradlew -q :robot:compileDebugJavaWithJavac`.

The first run builds the image.

If Docker isn't running on a Mac: `colima start ftc --activate=false`, and `colima stop ftc` afterwards if you started it.

## The digital twin

It runs the real OpModes on a pretend robot. Try TeleOp and Auto changes there.
- `java twin/Twin.java --check` presses INIT on every OpMode. Without `--check` it serves http://localhost:8780.
- Script it with `POST /do`: `init <OpMode>`, `start`, `stop`, `reset`, `place <x> <y> <degrees>`, `pad <1|2> <lx> <ly> <rx> <ry> <lt> <rt> <buttons>` (stick up is negative). Read `/events`.
- For changes to how it drives, compare numbers before and after with the same inputs.
- Values marked `?` in `twin/robot.properties` are guesses. Say what still needs the real robot.

## Docker on a Mac

- The dev container has its own VM. Use `DOCKER_HOST= docker --context colima-ftc`, so a `DOCKER_HOST` set in the shell doesn't send you to another one.
- Only the home folder is shared: mounts from `/private/tmp` are empty. Stream files in with `tar`.
- Two containers can't use the Gradle cache volume `ftc-framework-gradle` at once: the second fails on a lock.
- To see a page (home 8800, twin 8780, send code 8770), run the container with `-p 127.0.0.1:<port>:<port>`.
- The image's Python has almost no standard library. Write container tools in Java or bash.

`No file known for: classesNN.dex` is a stale build, not a code problem: run `:robot:clean`.
