# Set up your computer

You do this **once** for each computer. After that, everything you need is in the [README](../README.md).

**Pick one: Android Studio or VS Code. You don't need both.**

- [Android Studio](#android-studio-windows-or-mac) on Windows or a Mac, **or**
- [VS Code](#vs-code)
  - [on a Mac](#vs-code-on-a-mac)
  - [on Windows](#vs-code-on-windows)
  - [on Linux](#vs-code-on-linux)

**You need your repository's address:** press the green **Code** button on **your robot's** GitHub page and copy it. Use the robot's repository, not the framework's. No robot repository yet? A mentor [makes one first](https://github.com/Greenland-Robotics/ftc-framework#make-this-years-robot).

## Android Studio (Windows or Mac)

1. Install [Android Studio](https://developer.android.com/studio) and [Git](https://git-scm.com/downloads).
2. In Android Studio, choose **File → New → Project from Version Control** (**Clone Repository** on the welcome screen) and paste your repository's address. Sign in to GitHub if it asks.
3. Wait for the bar at the bottom to finish. The first time takes several minutes and needs internet. You're ready when the panel on the left shows `robot`, `framework`, `pedro` and `Gradle Scripts`.

**Done!** Skip the rest of this page and [open the home page](../README.md#open-the-home-page).

## VS Code

Only if you did **not** pick Android Studio. Java, the Android SDK and the other tools live in a **dev container**, so you don't install them yourself.

### VS Code on a Mac

Run all of these in the Mac's own **Terminal** app, not in VS Code.

1. Get the code. Keep it inside your home folder, like here: the container can't see anything else.
   ```bash
   git clone <your repository's address> ~/src/my-robot
   ```
2. Install everything that's missing (it asks first) and open VS Code. The first time takes several minutes.
   ```bash
   cd ~/src/my-robot && ./open-workspace
   ```
3. Back in the **Terminal** app, install `adb`, the tool that sends code over a USB cable. It has to be on the Mac itself, because the container can't see USB.
   ```bash
   brew install --cask android-platform-tools
   ```
   ```bash
   adb devices
   ```
   If it says `brew: command not found`, run the commands Homebrew printed under "Next steps" when it was installed, then try again.

**Done!** [Open the home page](../README.md#open-the-home-page).

### VS Code on Windows

1. Install [Git](https://git-scm.com/downloads), [Docker Desktop](https://docs.docker.com/get-docker/), [VS Code](https://code.visualstudio.com) with its **Dev Containers** extension, and [platform-tools](https://developer.android.com/tools/releases/platform-tools) (unzip it and add its folder to your `PATH`).
2. In VS Code, press `Ctrl+Shift+P`, choose **Git: Clone**, paste your repository's address, and open the folder.
3. Press `Ctrl+Shift+P` again and choose **Dev Containers: Reopen in Container**. The first time takes several minutes.

**Done!** [Open the home page](../README.md#open-the-home-page).

### VS Code on Linux

1. Install [Git](https://git-scm.com/downloads), [Docker](https://docs.docker.com/get-docker/) and [VS Code](https://code.visualstudio.com) with its **Dev Containers** extension.
2. Clone your repository and run `./open-workspace` in its folder.

**Done!** [Open the home page](../README.md#open-the-home-page). Send code [over Wi-Fi](#sending-code-from-the-dev-container): USB from the container only works on a Mac or Windows.

---

# For mentors: details and troubleshooting

Most people never need the rest of this page.

- [How the dev container works](#how-the-dev-container-works)
- [Sending code from the dev container](#sending-code-from-the-dev-container)
- [Android Studio notes](#android-studio-notes)
- [VS Code without a container](#vs-code-without-a-container)
- [Try it without a robot: the hive game](#try-it-without-a-robot-the-hive-game)
- [VS Code tasks](#vs-code-tasks)
- [The dev container image](#the-dev-container-image)

## How the dev container works

`./open-workspace` runs [`scripts/bootstrap.sh`](../scripts/bootstrap.sh). On a Mac it installs anything missing: Homebrew, Rosetta on Apple Silicon, [Colima](https://github.com/abiosoft/colima) (a small VM that runs the container), the Docker CLI, VS Code and its Dev Containers extension. It then starts the VM, downloads the container image, and opens VS Code inside the container. The first container start also downloads the FTC libraries (watch the terminal it opens).

- When you are done for the day, free the VM's memory with `scripts/bootstrap.sh stop`.
- Your active Docker context is left alone: only this dev container runs on the `colima-ftc` VM.
- If the image can't be downloaded, `./open-workspace` builds it from the Dockerfile instead.
- Pass `--yes` to install missing tools without prompts.

## Sending code from the dev container

Use the [home page](../README.md#send-code-to-the-robot): it finds the robot over USB or Wi-Fi by itself. This is what it needs, and how to do it without the page.

**Over USB (recommended):** the container can't see USB, so it goes through your computer's own `adb`. Your computer stays on its own Wi-Fi, so you keep internet.
1. Plug a USB-C **data** cable into the Control Hub's USB-C port, and run `adb devices` in a terminal on your computer. It should list one device as `device`. `./open-workspace` starts `adb` for you; after a restart, run `adb devices` once.
2. Without the page: run the **Deploy to robot (USB)** task. `scripts/deploy-usb.sh --check` only checks the connection.

This works on macOS (Colima) and Windows (Docker Desktop), where the container reaches your computer as `host.docker.internal`.

**Over Wi-Fi:**
1. Join your Control Hub's Wi-Fi network.
2. Press **Connect over Wi-Fi** on the page, or run the **Connect to Control Hub (Wi-Fi)** task. It should print `connected to 192.168.43.1:5555`.
3. Without the page: run **Deploy to robot**.

If it fails to connect, or says the device is *offline*, your computer has probably dropped back to another Wi-Fi network (one with internet). Rejoin the Control Hub's network and connect again.

## Android Studio notes

The home page uses Android Studio's own Java and `adb`, so nothing else needs installing. If another project's send-code page is already open, this one gets the next address (http://localhost:8771), so check the robot's name at the top. You can also pick **robot** in the drop-down and press ▶ to deploy without the page.

## VS Code without a container
**Prerequisites** (Android Studio installs these for you; without it, install them yourself):
- **JDK 17 or 21** (for example [Temurin](https://adoptium.net/)).
- **The Android SDK**, with `ANDROID_HOME` set to its location (Android Studio puts it at `~/Library/Android/sdk` on macOS, `%LOCALAPPDATA%\Android\Sdk` on Windows and `~/Android/Sdk` on Linux). Alternatively, create a `local.properties` file in the repo root containing `sdk.dir=<path to sdk>`.
- **`adb`** on your `PATH` (it lives in `<sdk>/platform-tools`) for deploying to the robot.

**Setup:**
1. Clone your repository and open the folder in VS Code (**File** → **Open Folder**).
2. Install the recommended **Extension Pack for Java** and **Gradle for Java** extensions when prompted.
3. Run **Terminal** → **Run Task…** → **Refresh VS Code classpath**. This downloads the FTC libraries and exports them so VS Code can autocomplete and check your code. Run it again whenever you change `build.dependencies.gradle`.

## Try it without a robot: the hive game
A simulator of this season's game runs on your computer. You drive the red robot with the keyboard while its TeleOp behavior tree shows live next to the field, so you can see which nodes run as you drive, collect and shoot. The blue robot drives itself with the Auto.

**1. Start it**, whichever way you set up:

| Where | How |
|-------|-----|
| VS Code | **Run and Debug** (▷ in the sidebar) → **Hive game**, or **Terminal** → **Run Task…** → **Run hive game** |
| Android Studio | Pick **Hive game** in the run configuration dropdown next to ▶ and press Run |
| Terminal | `./gradlew :examples:hive` |

**2. Open http://localhost:8765** (it opens by itself when not in a container), click the page, and press **Play**.

**3. Drive:**

| Keys | Does |
|------|------|
| <kbd>↑</kbd> <kbd>↓</kbd> | Drive forward / back |
| <kbd>←</kbd> <kbd>→</kbd> | Turn |
| <kbd>Q</kbd> <kbd>E</kbd> | Slide sideways |
| <kbd>Shift</kbd> | Drive slowly while held |
| <kbd>Space</kbd> | Intake, while held |
| <kbd>F</kbd> | Shoot (hold to keep shooting) |
| <kbd>A</kbd> | Line up a shot automatically, while held |
| <kbd>P</kbd> / <kbd>R</kbd> | Play-pause / restart |

Shoot into the cup at the **up** end of your hive: when one end is 20 units heavier (wiffle ball 1, softball 3) the hive pivots for +20 points. The dotted line in front of your robot turns green when a shot would land in the right cup. Use **⛶ Full screen** for just the field, and **Collapse** to fold the tree down to what matters. The full rules and how the tree is built are in [`examples/README.md`](../examples/README.md#the-hive-game).

**If it doesn't start:**
- *"Port 8765 is already in use"*: something else (often VS Code) has that port. Pick another and open that one instead: `./gradlew :examples:hive -Dvisualizer.port=8766`, then http://localhost:8766.
- *"Unsupported class file major version"*: your Java is newer than this Gradle supports. Use JDK 17 or 21 (see [VS Code without a container](#vs-code-without-a-container)), for example by setting `JAVA_HOME` to it. The dev container already has the right one.

## VS Code tasks
All under **Terminal** → **Run Task…**, in or out of the container:

| Task | What it does |
|------|--------------|
| **Open the home page** | One page with a button for everything, at http://localhost:8800. In the dev container it starts by itself |
| **Open the digital twin** | Runs your real code on a pretend robot at http://localhost:8780, live as you save (see [`twin/`](../twin/README.md)). It normally starts with the dev container |
| **Build** (`Ctrl/Cmd+Shift+B`) | Compiles the Robot Controller app |
| **Connect to Control Hub (Wi-Fi)** | Connects `adb` to a Control Hub whose Wi-Fi network you have joined (not needed over USB) |
| **Deploy to robot** | Installs the app on the connected Control Hub/phone and starts it |
| **Open the send-code page** | Opens the "Send code to the robot" page at http://localhost:8770 if it isn't running. In the dev container it starts by itself |
| **Deploy to robot (USB)** | From the dev container: builds, installs through your computer's `adb` on the Control Hub plugged in by USB, and starts it (see [deploying from the container](#sending-code-from-the-dev-container)) |
| **Test framework** | Runs the behavior tree and sdk unit tests (no robot needed) |
| **Run examples** | Every laptop example (behavior tree basics, hive game, tuning demo) in one page at http://localhost:8765, picked from a drop-down (see [`examples/`](../examples/README.md#running-the-behavior-tree-visualizer)) |
| **Run tuning demo** | The sdk's auto-tuner on a simulated lift, arm or flywheel (see [Tuning](../sdk/README.md#tuning)) |
| **Run hive game** | Drive a simulated robot through this season's game with the keyboard at http://localhost:8765 (see [above](#try-it-without-a-robot-the-hive-game)) |
| **Get the digital twin's libraries again** | If the digital twin won't start |
| **Refresh VS Code classpath** | Updates VS Code's view of the libraries |
| **Clean** | Deletes build outputs |

The Gradle view in the sidebar lists every Gradle task too.

> VS Code only checks your code for errors as you type; the **Build** task is what actually compiles it with the FTC toolchain. If they ever disagree, trust **Build**.

## The dev container image
The container image is built from [`.devcontainer/Dockerfile`](../.devcontainer/Dockerfile) and published to `ghcr.io/greenland-robotics/ftc-framework/devcontainer` by the [**Dev container image**](../.github/workflows/devcontainer-image.yml) workflow. It rebuilds only when the Dockerfile (or the workflow) changes on `main`, and pull requests that change it are test-built without publishing. Tags: `latest` and `sha-<commit>`.

If you change the Dockerfile in your own repository, the workflow publishes to *your* `ghcr.io/<owner>/<repo>/devcontainer`; update the `image` in [`.devcontainer/devcontainer.json`](../.devcontainer/devcontainer.json) to match.
