package twin;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import android.app.Application;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.Disabled;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.OpModeDriver;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareDevice;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.robocol.TelemetryMessage;

import org.firstinspires.ftc.robotcore.internal.opmode.OpModeServices;
import org.firstinspires.ftc.robotcore.internal.system.AppUtil;

import sdk.auto.PoseMemory;

/**
 * The twin's Robot Controller app: runs the team's OpModes against the pretend robot. Twin.java
 * starts it, and starts it again every time the code changes, like installing the app on the
 * robot does. It takes commands on standard input and reports on standard output, one per line.
 */
public final class RobotApp {
    private static final PrintStream OUT = System.out;

    private final World world;
    private final FakeHub hub;
    private final HardwareMap hardwareMap = new HardwareMap(null, null);
    private final List<String> unsupported;
    private final Game game;
    private final Map<String, Class<?>> opModes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final ConcurrentLinkedQueue<String> commands = new ConcurrentLinkedQueue<>();
    private final Gamepad[] gamepads = {new Gamepad(), new Gamepad()};
    private final long[] rumbleUntil = new long[2];

    private OpModeDriver running;
    private String runningName = "";
    private boolean runningIsAuto;
    private volatile boolean stopAsked;
    private volatile Throwable badCrash;      // Errors the FTC SDK doesn't catch (on the robot the app dies)
    private volatile List<String> telemetry = Collections.emptyList();
    private String error = "";
    private boolean snap = true;
    private int poseWritesSeen;

    public static void main(String[] args) throws Exception {
        // Whatever the code prints goes to the page's log, not into the reports
        PrintStream log = new PrintStream(new LogLines(), true, "UTF-8");
        System.setOut(log);
        System.setErr(log);
        try {
            // What AppUtil.onApplicationStart does, without looking for USB devices
            java.lang.reflect.Field application = AppUtil.class.getDeclaredField("application");
            application.setAccessible(true);
            application.set(AppUtil.getInstance(), new Application());
            new RobotApp(Paths.get(args[0]), Paths.get(args[1])).run();
        } catch (Throwable e) {
            send("X", describe(e));
            e.printStackTrace();
            System.exit(2);
        }
    }

    private RobotApp(Path twin, Path teamClasses) throws Exception {
        world = new World(new Settings(twin.resolve("robot.properties")));
        hub = new FakeHub(world);
        RobotBuilder builder = new RobotBuilder(world, hub, hardwareMap);
        builder.build(twin.resolve("robot.xml"));
        unsupported = builder.unsupported;
        game = (Game) Class.forName("game.ThisYearsGame").getDeclaredConstructor().newInstance();
        game.reset(world);
        findOpModes(teamClasses);
    }

    private void run() throws Exception {
        Map<String, Object> about = new LinkedHashMap<>();
        about.put("game", game.name());
        about.put("colors", Arrays.asList(game.colors()));
        about.put("setUp", game.isSetUp());
        about.put("settings", world.settings.all());
        about.put("unsupported", unsupported);
        about.put("robot", Arrays.asList(world.robot.length, world.robot.width));
        about.put("symmetry", symmetry());
        List<Object> list = new ArrayList<>();
        for (Map.Entry<String, Class<?>> entry : opModes.entrySet()) {
            Class<?> type = entry.getValue();
            Map<String, Object> each = new LinkedHashMap<>();
            boolean auto = type.isAnnotationPresent(Autonomous.class);
            each.put("name", entry.getKey());
            each.put("auto", auto);
            each.put("group", auto ? type.getAnnotation(Autonomous.class).group() : type.getAnnotation(TeleOp.class).group());
            each.put("class", type.getName());
            list.add(each);
        }
        about.put("opModes", list);
        send("A", Json.of(about));
        hub.instant = false;

        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            if (!(e instanceof ThreadDeath)) badCrash = e;
        });
        daemon("commands", this::readCommands);
        daemon("physics", this::runPhysics);
        daemon("report", this::report);
        while (true) {
            eventLoop();
            Thread.sleep(8);
        }
    }

    private static void daemon(String name, Runnable body) {
        Thread thread = new Thread(() -> {
            try {
                body.run();
            } catch (Throwable e) {
                send("X", describe(e));
                e.printStackTrace();
                System.exit(2);
            }
        }, name);
        thread.setDaemon(true);
        thread.start();
    }

    private static synchronized void send(String kind, String text) {
        byte[] line = (kind + " " + text.replace("\n", " ") + "\n").getBytes(StandardCharsets.UTF_8);
        OUT.write(line, 0, line.length);
        OUT.flush();
    }

    // ---- OpModes ----

    /** How the team's code flips blue poses for red: Robot.SYMMETRY, for the page's path planner. */
    private static String symmetry() {
        try {
            return Class.forName("robot.Robot").getField("SYMMETRY").get(null).toString();
        } catch (ReflectiveOperationException | LinkageError e) {
            return "MIRROR";
        }
    }

    private void findOpModes(Path classes) throws Exception {
        List<String> names;
        try (Stream<Path> files = Files.walk(classes)) {
            names = files.map(f -> classes.relativize(f).toString().replace('\\', '/')).filter(f -> f.endsWith(".class"))
                    .map(f -> f.substring(0, f.length() - 6).replace('/', '.')).sorted().collect(Collectors.toList());
        }
        for (String className : names) {
            Class<?> type = Class.forName(className, false, RobotApp.class.getClassLoader());
            if (!OpMode.class.isAssignableFrom(type) || Modifier.isAbstract(type.getModifiers())
                    || type.isAnnotationPresent(Disabled.class)) continue;
            String name;
            if (type.isAnnotationPresent(TeleOp.class)) name = type.getAnnotation(TeleOp.class).name();
            else if (type.isAnnotationPresent(Autonomous.class)) name = type.getAnnotation(Autonomous.class).name();
            else continue;
            opModes.put(name.isEmpty() ? type.getSimpleName() : name, type);
        }
    }

    /** One turn of what the Robot Controller app does all the time. */
    private void eventLoop() {
        String command;
        while ((command = commands.poll()) != null) handle(command);
        if (running == null) return;
        running.eventLoop(gamepads[0], gamepads[1]);
        for (int i = 0; i < 2; i++) {
            Gamepad.RumbleEffect effect;
            while ((effect = running.gamepad(i + 1).rumbleQueue.poll()) != null) {
                int millis = 0;
                for (Gamepad.RumbleEffect.Step step : effect.steps) millis += step.duration < 0 ? 5000 : step.duration;
                rumbleUntil[i] = System.currentTimeMillis() + millis;
            }
        }
        Throwable crash = badCrash != null ? badCrash : running.crash();
        if (crash != null) {
            error = describe(crash);
            crash.printStackTrace();
            stop();
        } else if (stopAsked) {
            stop();
        } else if (runningIsAuto && world.phase.equals("auto") && world.phaseTime >= 30) {
            world.say("30 seconds are up: the Driver Station stopped the Auto.");
            stop();
        }
    }

    private void init(String name) {
        stop();
        Class<?> type = opModes.get(name);
        error = "";
        telemetry = Collections.emptyList();
        if (type == null) {
            error = "There's no OpMode called \"" + name + "\" any more.";
            return;
        }
        resetDevices();
        if (world.pinpoint != null) world.pinpoint.init();
        poseWritesSeen = world.pinpoint == null ? 0 : world.pinpoint.poseWrites();
        runningName = name;
        runningIsAuto = type.isAnnotationPresent(Autonomous.class);
        stopAsked = false;
        badCrash = null;
        try {
            OpMode opMode = (OpMode) type.getDeclaredConstructor().newInstance();
            running = new OpModeDriver(opMode, hardwareMap, new OpModeServices() {
                @Override
                public void refreshUserTelemetry(TelemetryMessage message, double interval) {
                    telemetry = new ArrayList<>(message.getDataStrings().values());
                }

                @Override
                public void requestOpModeStop(OpMode which) {
                    stopAsked = true;
                }
            });
            setPhase("init");
            running.init();
        } catch (ReflectiveOperationException e) {
            running = null;
            setPhase("stopped");
            Throwable cause = e.getCause() == null ? e : e.getCause();
            error = describe(cause);
            cause.printStackTrace();
        }
    }

    private void start() {
        if (running == null || !world.phase.equals("init")) return;
        setPhase(runningIsAuto ? "auto" : "teleop");
        running.start();
    }

    private void stop() {
        if (running == null) return;
        OpModeDriver stopping = running;
        Thread thread = new Thread(stopping::stop, "stopping");
        thread.setDaemon(true);
        thread.start();
        try {
            thread.join(1000);      // The real app gives an OpMode about a second, too
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!stopping.isFinished()) {
            send("X", "\"" + runningName + "\" didn't stop when told to, so the robot app had to restart. A loop in it "
                    + "keeps going after STOP: every while loop needs opModeIsActive() in its condition.");
            System.exit(3);
        }
        running = null;
        setPhase("stopped");
        resetDevices();
    }

    private void resetDevices() {
        hub.instant = true;
        for (HardwareDevice device : hardwareMap.unsafeIterable()) device.resetDeviceConfigurationForOpMode();
        synchronized (world) {
            // The app switches continuous servos off when nothing runs; the others hold where they are
            for (ServoSim servo : world.servos.values()) if (servo.continuous) servo.target = Double.NaN;
        }
        hub.instant = false;
    }

    private void setPhase(String phase) {
        synchronized (world) {
            world.phase = phase;
            world.phaseTime = 0;
        }
    }

    /** An exception as one line a student can act on: what went wrong, and where in their code. */
    private static String describe(Throwable e) {
        while (e.getCause() != null && (e instanceof ExceptionInInitializerError || e.getMessage() == null
                || e.getMessage().startsWith(e.getCause().getClass().getName()))) {
            e = e.getCause();
        }
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (e instanceof NullPointerException) message = "Something is null that shouldn't be. " + message;
        else if (!(e instanceof IllegalArgumentException)) message = e.getClass().getSimpleName() + ": " + message;
        Set<String> team = new HashSet<>(Arrays.asList("robot", "pedro", "sdk", "behavior", "util", "subsystem", "game"));
        String where = "";
        for (StackTraceElement at : e.getStackTrace()) {
            String top = at.getClassName().split("\\.")[0];
            if (!team.contains(top)) continue;
            if (where.isEmpty() || top.equals("robot")) where = " (" + at.getFileName() + ", line " + at.getLineNumber() + ")";
            if (top.equals("robot") || top.equals("game")) break;
        }
        return message.trim() + where;
    }

    // ---- Commands from the page ----

    private void readCommands() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) commands.add(line);
        } catch (java.io.IOException e) {
            // The same as closed
        }
        System.exit(0);      // Twin.java is gone
    }

    private void handle(String line) {
        String[] parts = line.split(" ", 2);
        String rest = parts.length > 1 ? parts[1] : "";
        String[] words = rest.split(" ");
        switch (parts[0]) {
            case "init": init(rest); break;
            case "start": start(); break;
            case "stop": stop(); break;
            case "pad": setGamepad(words); break;
            case "snap": snap = rest.equals("on"); break;
            case "alliance":
            case "reset":
                stop();
                error = "";
                synchronized (world) {
                    if (parts[0].equals("alliance")) world.alliance = rest.equals("blue") ? "blue" : "red";
                    world.obstacles.clear();
                    world.pieces.clear();
                    world.held.clear();
                    world.score.clear();
                    game.reset(world);
                    // A new match: the code forgets where the last one ended
                    PoseMemory.clear();
                    if (world.pinpoint != null) world.pinpoint.switchOn();
                }
                break;
            case "resume":
                // After a reload, TeleOp goes on knowing which way "forward" is
                double[] knew = Arrays.stream(words).limit(3).mapToDouble(Double::parseDouble).toArray();
                PoseMemory.save(knew[0], knew[1], knew[2]);
                if (world.pinpoint != null) world.pinpoint.resume(knew[0], knew[1], knew[2], words[3].equals("true"));
                break;
            case "place":
                synchronized (world) {
                    if (world.pinpoint != null) world.pinpoint.carried(Math.toRadians(Double.parseDouble(words[2])) - world.robot.heading);
                    world.placeRobot(Double.parseDouble(words[0]), Double.parseDouble(words[1]), Double.parseDouble(words[2]));
                }
                break;
            case "sensor":
                synchronized (world) {
                    int space = rest.lastIndexOf(' ');
                    SensorSim sensor = world.sensors.get(rest.substring(0, space));
                    String value = rest.substring(space + 1);
                    if (sensor == null) break;
                    if (value.matches("[a-z]+")) sensor.seeColor(value);
                    else sensor.see(Double.parseDouble(value));
                }
                break;
            default: break;
        }
    }

    /** pad number leftX leftY rightX rightY leftTrigger rightTrigger buttons; sticks as FTC reads them (down is +). */
    private void setGamepad(String[] words) {
        Gamepad pad = new Gamepad();
        pad.left_stick_x = Float.parseFloat(words[1]);
        pad.left_stick_y = Float.parseFloat(words[2]);
        pad.right_stick_x = Float.parseFloat(words[3]);
        pad.right_stick_y = Float.parseFloat(words[4]);
        pad.left_trigger = Float.parseFloat(words[5]);
        pad.right_trigger = Float.parseFloat(words[6]);
        Set<String> down = new HashSet<>(Arrays.asList(words.length > 7 ? words[7].split(",") : new String[0]));
        pad.a = pad.cross = down.contains("a");
        pad.b = pad.circle = down.contains("b");
        pad.x = pad.square = down.contains("x");
        pad.y = pad.triangle = down.contains("y");
        pad.dpad_up = down.contains("dpad_up");
        pad.dpad_down = down.contains("dpad_down");
        pad.dpad_left = down.contains("dpad_left");
        pad.dpad_right = down.contains("dpad_right");
        pad.left_bumper = down.contains("left_bumper");
        pad.right_bumper = down.contains("right_bumper");
        pad.left_stick_button = down.contains("left_stick_button");
        pad.right_stick_button = down.contains("right_stick_button");
        pad.back = pad.share = down.contains("back");
        pad.start = pad.options = down.contains("start");
        gamepads[words[0].equals("2") ? 1 : 0] = pad;
    }

    // ---- The pretend world ----

    private void runPhysics() {
        final double dt = 0.001;
        long last = System.nanoTime();
        double behind = 0;
        while (true) {
            long now = System.nanoTime();
            behind = Math.min(0.1, behind + (now - last) / 1e9);
            last = now;
            synchronized (world) {
                double ran = 0;
                while (behind >= dt) {
                    world.step(dt);
                    behind -= dt;
                    ran += dt;
                }
                if (ran > 0) {
                    for (double left = ran; left > 1e-9; left -= 0.004) {
                        double step = Math.min(left, 0.004);
                        world.stepPieces(step);
                        game.step(world, step);
                    }
                }
                putRobotAtAutoStart();
            }
            try {
                Thread.sleep(3);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /**
     * On the field, someone carries the robot to the Auto's starting spot. Here the twin does it:
     * when an Auto tells the odometry where it starts, the robot is put there.
     */
    private void putRobotAtAutoStart() {
        if (world.pinpoint == null || !runningIsAuto) return;
        int writes = world.pinpoint.poseWrites();
        if (writes == poseWritesSeen) return;
        poseWritesSeen = writes;
        boolean starting = world.phase.equals("init") || world.phase.equals("auto") && world.phaseTime < 1;
        double[] pose = world.pinpoint.pose();
        if (!snap || !starting || pose[0] == 0 && pose[1] == 0) return;
        world.robot.place(pose[0], pose[1], pose[2]);
        world.say(String.format("The Auto starts at (%.0f, %.0f), so the robot was put there. Put the real one there too.", pose[0], pose[1]));
    }

    private void report() {
        while (true) {
            String json;
            synchronized (world) {
                json = Json.of(state());
            }
            send("S", json);
            try {
                Thread.sleep(33);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private Map<String, Object> state() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("phase", world.phase);
        state.put("opMode", runningName);
        state.put("time", world.phaseTime);
        state.put("error", error);
        state.put("alliance", world.alliance);
        Body robot = world.robot;
        state.put("robot", Arrays.asList(robot.x, robot.y, robot.heading));
        state.put("speed", Math.hypot(robot.vx, robot.vy));
        if (world.pinpoint != null) {
            double[] pose = world.pinpoint.pose();
            state.put("thinks", Arrays.asList(pose[0], pose[1], pose[2]));
            state.put("told", world.pinpoint.told());
        }
        List<Object> motors = new ArrayList<>();
        for (MotorSim motor : world.motors.values()) {
            motors.add(Arrays.asList(motor.name, motor.power(), motor.rpm(), Math.round(motor.ticks - motor.zero), motor.freeRpm, motor.isDrive));
        }
        state.put("motors", motors);
        List<Object> servos = new ArrayList<>();
        for (ServoSim servo : world.servos.values()) {
            servos.add(Arrays.asList(servo.name, servo.target, servo.position, servo.continuous));
        }
        state.put("servos", servos);
        List<Object> sensors = new ArrayList<>();
        for (SensorSim sensor : world.sensors.values()) {
            sensors.add(Arrays.asList(sensor.name, sensor.kind.name(), sensor.value, sensor.color));
        }
        state.put("sensors", sensors);
        state.put("telemetry", telemetry);
        long now = System.currentTimeMillis();
        state.put("rumble", Arrays.asList(rumbleUntil[0] > now, rumbleUntil[1] > now));
        Drawing drawing = new Drawing();
        game.draw(world, drawing);
        state.put("shapes", drawing.shapes);
        List<Object> pieces = new ArrayList<>();
        for (Piece piece : world.pieces) pieces.add(Arrays.asList(piece.x, piece.y, piece.z, piece.radius, piece.color));
        state.put("pieces", pieces);
        List<Object> held = new ArrayList<>();
        for (Piece piece : world.held) held.add(Arrays.asList(piece.radius, piece.color));
        state.put("held", held);
        state.put("score", new LinkedHashMap<>(world.score));
        state.put("messages", new ArrayList<>(world.messages));
        world.messages.clear();
        return state;
    }

    /** Turns printed text into log lines. */
    private static final class LogLines extends java.io.OutputStream {
        private final java.io.ByteArrayOutputStream line = new java.io.ByteArrayOutputStream();

        @Override
        public synchronized void write(int b) {
            if (b == '\n') {
                send("L", new String(line.toByteArray(), StandardCharsets.UTF_8).replace("\r", ""));
                line.reset();
            } else {
                line.write(b);
            }
        }
    }
}
