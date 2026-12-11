# Control Hub and Driver Station

Students send code from the home page (http://localhost:8800). The framework's `docs/setup.md` covers USB and Wi-Fi.

- The dev container reaches USB through the computer's own `adb` server. Read-only check from a container: `adb -H host.docker.internal -P 5037 devices -l`.
- *offline* or *failed to connect* over Wi-Fi almost always means the computer fell back to another network.
- New OpMode missing? ⋮ → **Restart Robot**, then check the app was really reinstalled.
- Configuration names must match the code exactly. The drive looks up `fl`, `bl`, `br`, `fr`, then `pinpoint`: the name in the error is the first one missing. A device set up as the wrong type also shows as "No servo named ...".
- **Pedro Pathing tuning** crashes with "No OpMode selected!" unless something is picked in its menu before ▶.
- Check motor directions with **Drive test**. Find servo positions with **Servo test** before setting constants: both ends of the travel can look the same.
