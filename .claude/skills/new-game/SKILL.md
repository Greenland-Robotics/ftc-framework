---
name: new-game
description: Set up this season's FTC game in the digital twin (twin/game/game/ThisYearsGame.java), from the published game manual or the user's own explanation. Use when a new season starts, when the twin still shows the practice field, when the game's rules change, or when the user types /new-game.
---

# Set up this year's game in the digital twin

The digital twin runs the team's real code on a simulated field. You write the field: `twin/game/game/ThisYearsGame.java`. Students in 5th and 6th grade use it, so every word it shows is plain language.

## 1. Learn the game

Ask which the user prefers, unless they already said:
- **The published manual.** Find the current Competition Manual on firstinspires.org (or ftc-docs.firstinspires.org). Use the official one, and note its version. Look at the field figures too: text alone rarely gives positions.
- **Their explanation.** Ask for what is missing from the list below, a few questions at a time.

You need: the name; where the goals, obstacles, zones and pieces are and how big; how a match starts; where robots may start; what scores, when, and how many points; how many pieces a robot may hold; and whether the two alliance halves are mirrored or rotated.

Never invent a number. If the manual doesn't give it, estimate, mark the constant `// Guess:` in the code, and tell the user.

## 2. Write it

Read `twin/README.md`, `twin/engine/twin/Game.java`, `World.java`, `Drawing.java` and the current `ThisYearsGame.java`.

- Coordinates are Pedro Pathing's: inches, (0, 0) at the audience's left corner, x right, y away from the audience. Check which side is red in the manual.
- `reset`: obstacles, pieces, preloads, and `placeRobot` at a legal start for `world.alliance()`.
- `step`: the rules. Tie every action to what the robot's real mechanisms do (`world.motor("intake").power()`, `world.servo("claw").position()`), so wrong code fails here as well. Look in `Robot.java` for the names. They can be null on another robot.
- Numbers about the robot (shot speed, intake width) go in `twin/robot.properties` with a `?` until someone measures them. Read them with `world.settings.number(...)`.
- `world.say(...)` explains what happened and what to change: "Missed: 6 in too low".
- `colors()` matches the game. Delete `isSetUp()`.
- Keep it Java 8, and simple: what helps test code matters, not every rule. List what you left out in the class comment, with the manual's version.

Set `SYMMETRY` in `robot/src/robot/Robot.java` to match the field (`MIRROR` or `ROTATE`), and say so.

## 3. Check it

Run `java twin/Twin.java --check`, then open the twin (`./gradlew :robot:twin`, http://localhost:8780). Compare the field with the manual's figure, from both alliances. Score once in every way you wrote, and check the points.

Then tell the user what is in, what was left out, and which numbers are guesses.
