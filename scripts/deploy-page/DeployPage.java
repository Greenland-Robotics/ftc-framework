import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.BindException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * The "Send code to the robot" page: a small web server that builds the robot app and puts it on
 * the Control Hub with one button. The dev container starts it at http://localhost:8770; in Android
 * Studio (Windows or Mac) the "Send code page" run configuration does, through gradle/deploy-page.gradle.
 *
 * <p>It finds the robot by itself:
 * <ul>
 *   <li>USB: through this computer's own adb. The container can't see USB, so from there it's
 *       reached at host.docker.internal;</li>
 *   <li>Wi-Fi: through the local adb, once the computer has joined the Control Hub's network.</li>
 * </ul>
 * It only ever runs the fixed steps below (build, install, start the app, connect over Wi-Fi), one
 * at a time.
 *
 * <p>Run it from the repository root, no build needed: {@code java scripts/deploy-page/DeployPage.java [port]}
 */
public class DeployPage {
    static final Path ROOT = Path.of("").toAbsolutePath();
    static final Path PAGE = ROOT.resolve("scripts/deploy-page/index.html");
    static final String APK = "robot/build/outputs/apk/debug/robot-debug.apk";
    static final String APP = "com.qualcomm.ftcrobotcontroller";
    static final String WIFI_ADDRESS = "192.168.43.1:5555";
    static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");
    static final String ADB = findAdb();
    static final List<String> HOST_ADB = List.of(ADB, "-H", "host.docker.internal", "-P", "5037");
    static final List<String> LOCAL_ADB = List.of(ADB);
    // Through cmd, and by its short name, so a folder with spaces in its name works
    static final List<String> GRADLE = WINDOWS ? List.of("cmd", "/c", ".\\gradlew.bat") : List.of("./gradlew");
    static final Pattern JAVA_ERROR = Pattern.compile("\\.java:\\d+: error:");

    static final Job JOB = new Job();

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8770;
        if (!Files.exists(PAGE)) {
            System.err.println("Run this from the repository root: java scripts/deploy-page/DeployPage.java");
            System.exit(1);
        }
        stopWithHomePage();
        HttpServer server = null;
        while (server == null) {
            try {
                server = HttpServer.create(address(port), 0);
            } catch (BindException e) {
                if (inContainer()) {
                    System.out.println("Something is already using port " + port + "; the page is probably running already: http://localhost:" + port);
                    return;
                }
                if (isThisProject(port)) {
                    System.out.println("Already running: http://localhost:" + port);
                    openBrowser("http://localhost:" + port);
                    return;
                }
                // Another robot's page: never open that one, or this robot would get its code
                if (++port > 65535) throw e;
            }
        }
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.createContext("/", DeployPage::handle);
        server.start();
        System.out.println("Send code to the robot: http://localhost:" + port);
        if (!inContainer()) openBrowser("http://localhost:" + port);
    }

    /** The container's port is forwarded from outside it; anywhere else, only this computer may connect. */
    static InetSocketAddress address(int port) {
        return inContainer()
                ? new InetSocketAddress("0.0.0.0", port)
                : new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
    }

    /** Whether the page already running on this port sends this folder's code. */
    static boolean isThisProject(int port) {
        try {
            HttpURLConnection c = (HttpURLConnection) URI.create("http://127.0.0.1:" + port + "/api/project").toURL().openConnection();
            c.setConnectTimeout(1000);
            c.setReadTimeout(2000);
            return c.getResponseCode() == 200
                    && new String(c.getInputStream().readAllBytes(), StandardCharsets.UTF_8).equals(ROOT.toString());
        } catch (IOException e) {
            return false;
        }
    }

    /** When the home page (scripts/home) started this, it opens the browser, and this stops when it does. */
    static void stopWithHomePage() {
        String home = System.getenv("HOME_PAGE_PID");
        if (home == null) return;
        Thread thread = new Thread(() -> {
            // Not onExit(): that can take 5 seconds to notice, and a new home page would find this one still there
            while (ProcessHandle.of(Long.parseLong(home)).map(ProcessHandle::isAlive).orElse(false)) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    break;
                }
            }
            System.exit(0);
        }, "home page");
        thread.setDaemon(true);
        thread.start();
    }

    static void openBrowser(String url) {
        if (System.getenv("HOME_PAGE_PID") != null) return;
        String os = System.getProperty("os.name");
        List<String> cmd = WINDOWS ? List.of("rundll32", "url.dll,FileProtocolHandler", url)
                : List.of(os.startsWith("Mac") ? "open" : "xdg-open", url);
        try {
            // Not run(): the browser would keep the output open, and this would wait until it closes
            new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            System.out.println("Open " + url + " in your browser.");
        }
    }

    // ---- Web requests ----

    static void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            if (method.equals("GET") && (path.equals("/") || path.equals("/index.html"))) {
                send(ex, 200, Files.readAllBytes(PAGE), "text/html; charset=utf-8");
            } else if (method.equals("GET") && path.equals("/api/project")) {
                // The home page asks this from its own address
                String origin = ex.getRequestHeaders().getFirst("Origin");
                if (origin != null && fromThisPage(ex)) ex.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
                send(ex, 200, ROOT.toString().getBytes(StandardCharsets.UTF_8), "text/plain; charset=utf-8");
            } else if (method.equals("GET") && path.equals("/api/status")) {
                // The home page shows what's on the robot too
                String origin = ex.getRequestHeaders().getFirst("Origin");
                if (origin != null && fromThisPage(ex)) ex.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
                Robot robot = findRobot();
                sendJson(ex, 200, "{\"name\":" + str(robotName()) + ",\"branch\":" + str(gitBranch())
                        + ",\"robot\":" + robot.json() + ",\"code\":" + Code.json(robot) + ",\"job\":" + JOB.json() + "}");
            } else if (method.equals("POST") && !fromThisPage(ex)) {
                sendJson(ex, 403, "{\"error\":\"Not allowed\"}");
            } else if (method.equals("POST") && path.equals("/api/deploy")) {
                Robot robot = findRobot();
                if (robot.adb == null) {
                    sendJson(ex, 409, "{\"error\":\"No robot found\"}");
                } else if (!JOB.start(robot.adb, robot.serial)) {
                    sendJson(ex, 409, "{\"error\":\"Already sending\"}");
                } else {
                    sendJson(ex, 200, "{\"ok\":true}");
                }
            } else if (method.equals("POST") && path.equals("/api/connect-wifi")) {
                Result r = run(concat(LOCAL_ADB, "connect", WIFI_ADDRESS), 15);
                boolean ok = r.code == 0 && r.output.contains("connected to") && !r.output.contains("failed");
                sendJson(ex, 200, "{\"ok\":" + ok + ",\"output\":" + str(r.output.trim()) + "}");
            } else {
                send(ex, 404, "Not found".getBytes(StandardCharsets.UTF_8), "text/plain");
            }
        } finally {
            ex.close();
        }
    }

    /** Only this page may press the buttons, not another website open in the same browser. */
    static boolean fromThisPage(HttpExchange ex) {
        String origin = ex.getRequestHeaders().getFirst("Origin");
        return origin == null || origin.matches("^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?$");
    }

    static void sendJson(HttpExchange ex, int code, String json) throws IOException {
        send(ex, code, json.getBytes(StandardCharsets.UTF_8), "application/json");
    }

    static void send(HttpExchange ex, int code, byte[] body, String type) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }

    // ---- Finding the robot ----

    /** Where the robot is: on USB, on Wi-Fi, or a problem to show; and which adb reaches it. */
    static final class Robot {
        String usb;
        String wifi;
        String problem = "";
        List<String> adb;
        String serial;

        String json() {
            return "{\"usb\":" + str(usb) + ",\"wifi\":" + str(wifi) + ",\"problem\":" + str(problem) + "}";
        }
    }

    static Robot findRobot() {
        Robot robot = new Robot();
        List<String> usbAdb = LOCAL_ADB;
        if (inContainer()) {
            usbAdb = hostAdbReachable() ? HOST_ADB : null;
            if (usbAdb == null) robot.problem = "no-computer-adb";
        } else if (run(concat(LOCAL_ADB, "version"), 8).code == NOT_FOUND) {
            robot.problem = "no-adb";
            return robot;
        }
        if (usbAdb != null) {
            List<String[]> listed = devices(usbAdb);
            List<String> usb = new ArrayList<>();
            boolean unauthorized = false;
            for (String[] d : listed) {
                if (d[0].contains(":")) continue;             // Wi-Fi connections aren't USB
                if (d[1].equals("device")) usb.add(d[0]);
                if (d[1].equals("unauthorized")) unauthorized = true;
            }
            if (usb.size() == 1) {
                robot.usb = usb.get(0);
                robot.adb = usbAdb;
                robot.serial = usb.get(0);
            } else if (usb.size() > 1) {
                robot.problem = "more-than-one";
            } else if (unauthorized) {
                robot.problem = "unauthorized";
            }
        }
        for (String[] d : devices(LOCAL_ADB)) {
            if (d[0].equals(WIFI_ADDRESS) && d[1].equals("device")) {
                robot.wifi = WIFI_ADDRESS;
                if (robot.adb == null) {
                    robot.adb = LOCAL_ADB;
                    robot.serial = WIFI_ADDRESS;
                    robot.problem = "";
                }
            }
        }
        return robot;
    }

    /** Each device adb lists, as {serial, state}. */
    static List<String[]> devices(List<String> adb) {
        List<String[]> found = new ArrayList<>();
        Result r = run(concat(adb, "devices"), 8);
        if (r.code != 0) return found;
        String[] lines = r.output.split("\n");
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].trim().split("\\s+");
            if (parts.length >= 2) found.add(new String[] {parts[0], parts[1]});
        }
        return found;
    }

    /** The adb that deploy-page.gradle found in the Android SDK, or else the one on the PATH. */
    static String findAdb() {
        String adb = System.getenv("DEPLOY_ADB");
        return adb != null && Files.exists(Path.of(adb)) ? adb : "adb";
    }

    static boolean inContainer() {
        return Files.exists(Path.of("/.dockerenv")) || System.getenv("REMOTE_CONTAINERS") != null;
    }

    static boolean hostAdbReachable() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("host.docker.internal", 5037), 1000);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static String robotName() {
        String name = ROOT.getFileName().toString();
        String shorter = name.replaceAll("[-_ ]?20\\d\\d$", "");
        return shorter.isEmpty() ? name : shorter;
    }

    static String gitBranch() {
        Result r = run(List.of("git", "rev-parse", "--abbrev-ref", "HEAD"), 5);
        return r.code == 0 ? r.output.trim() : "";
    }

    // ---- Which code is where ----

    /**
     * This computer's code and the robot's, so a student can see whether the robot has the newest
     * code. gradle/code-version.gradle builds them into the app; when the app starts it writes them to
     * {@link #ON_ROBOT} on the Control Hub. Both are cached for a few seconds: the page asks often.
     */
    static final class Code {
        static final String ON_ROBOT = "/sdcard/FIRST/robot-code.txt";
        static final long KEEP_MS = 4000;

        static String here = "null";
        static long hereAt;
        static String robot = "null";
        static String robotSerial;
        static long robotAt;

        static synchronized void forget() {
            hereAt = 0;
            robotAt = 0;
        }

        static synchronized String json(Robot r) {
            long now = System.currentTimeMillis();
            if (now - hereAt > KEEP_MS) {
                here = here();
                hereAt = now;
            }
            if (r.adb == null) {
                robot = "null";
                robotSerial = null;
            } else if (now - robotAt > KEEP_MS || !r.serial.equals(robotSerial)) {
                robot = onRobot(r);
                robotSerial = r.serial;
                robotAt = now;
            }
            return "{\"here\":" + here + ",\"robot\":" + robot + "}";
        }

        static String here() {
            Result commit = run(List.of("git", "rev-parse", "HEAD"), 5);
            Result tree = run(List.of("git", "rev-parse", "HEAD^{tree}"), 5);
            if (commit.code != 0 || tree.code != 0) return "null";
            String code = codeFingerprint();
            return "{\"commit\":" + str(commit.output.trim()) + ",\"branch\":" + str(gitBranch()) + ",\"code\":" + str(code)
                    + ",\"changes\":" + (code != null && !code.equals(tree.output.trim())) + "}";
        }

        /**
         * Every file git would save (ignored ones left out) as one git tree id, the same steps as
         * fingerprint() in gradle/code-version.gradle: keep them alike. A copy of the index keeps
         * the real one untouched.
         */
        static String codeFingerprint() {
            Result index = run(List.of("git", "rev-parse", "--git-path", "index"), 5);
            if (index.code != 0) return null;
            Path real = ROOT.resolve(index.output.trim());
            Path copy = null;
            try {
                copy = Files.createTempFile("code-version", ".index");
                if (Files.exists(real)) Files.copy(real, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                else Files.delete(copy);
                String env = copy.toString();
                if (git(env, "add", "--all").code != 0) return null;
                Result tree = git(env, "write-tree");
                return tree.code == 0 ? tree.output.trim() : null;
            } catch (IOException e) {
                return null;
            } finally {
                try {
                    if (copy != null) Files.deleteIfExists(copy);
                } catch (IOException e) {
                    // A temporary file
                }
            }
        }

        static Result git(String index, String... args) {
            try {
                ProcessBuilder builder = new ProcessBuilder(concat(List.of("git"), args)).directory(ROOT.toFile());
                builder.environment().put("GIT_INDEX_FILE", index);
                builder.redirectError(ProcessBuilder.Redirect.DISCARD);
                Process p = builder.start();
                p.getOutputStream().close();
                String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                if (!p.waitFor(20, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    return new Result(1, "timed out");
                }
                return new Result(p.exitValue(), out);
            } catch (IOException e) {
                return new Result(NOT_FOUND, e.toString());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new Result(1, "interrupted");
            }
        }

        /**
         * What the robot app wrote when it last started. "state" is: known; no-app (no robot app at
         * all); or unknown (an app sent before this existed, or not started since it was sent).
         */
        static String onRobot(Robot r) {
            Result out = run(concat(r.adb, "-s", r.serial, "shell",
                    "cat " + ON_ROBOT + " 2>/dev/null; echo ---; dumpsys package " + APP + " | grep lastUpdateTime"), 8);
            if (out.code != 0) return "null";
            String[] parts = out.output.split("---", 2);
            java.util.Map<String, String> file = new java.util.HashMap<>();
            for (String line : parts[0].split("\\r?\\n")) {
                int eq = line.indexOf('=');
                if (eq > 0) file.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
            java.util.regex.Matcher installed = Pattern.compile("lastUpdateTime=(\\S+ \\S+)").matcher(parts.length > 1 ? parts[1] : "");
            if (!installed.find()) return "{\"state\":\"no-app\"}";
            if (!installed.group(1).equals(file.get("installed")) || !file.containsKey("code")) {
                return "{\"state\":\"unknown\",\"installed\":" + str(installed.group(1)) + "}";
            }
            return "{\"state\":\"known\",\"commit\":" + str(file.get("commit")) + ",\"branch\":" + str(file.get("branch"))
                    + ",\"code\":" + str(file.get("code")) + ",\"changes\":" + "true".equals(file.get("changes"))
                    + ",\"installed\":" + str(installed.group(1)) + "}";
        }
    }

    // ---- The deploy ----

    /** The one deploy that can run at a time, and what it's doing. */
    static final class Job {
        static final String[] STEPS = {"Getting your code ready", "Sending it to the robot", "Starting the robot app"};

        String state = "idle";      // idle, running, done, failed
        int step = -1;
        String message = "";
        final List<String> details = new ArrayList<>();
        final List<String> log = new ArrayList<>();
        long started;
        long finished;

        synchronized boolean start(List<String> adb, String serial) {
            if (state.equals("running")) return false;
            state = "running";
            step = 0;
            message = "";
            details.clear();
            log.clear();
            started = System.currentTimeMillis();
            finished = 0;
            Thread thread = new Thread(() -> deploy(adb, serial), "deploy");
            thread.setDaemon(true);
            thread.start();
            return true;
        }

        void deploy(List<String> adb, String serial) {
            if (stream(concat(GRADLE, "--console=plain", ":robot:assembleDebug")) != 0) {
                boolean mistakes;
                synchronized (this) {
                    mistakes = !details.isEmpty();
                }
                fail(mistakes
                        ? "Your code has a mistake in it, so it can't be sent. Fix the lines below (or ask a mentor), then try again."
                        : "Something went wrong getting the code ready. Ask a mentor to look at the details.");
                return;
            }
            setStep(1);
            if (stream(concat(adb, "-s", serial, "install", "-r", APK)) != 0) {
                fail("The robot didn't take the code. Check the cable (or Wi-Fi) and that the robot is on, then try again.");
                return;
            }
            setStep(2);
            stream(concat(adb, "-s", serial, "shell", "monkey", "-p", APP, "-c", "android.intent.category.LAUNCHER", "1"));
            Code.forget();
            synchronized (this) {
                state = "done";
                step = 3;
                finished = System.currentTimeMillis();
                message = "Your code is on the robot! On the Driver Station, pick your OpMode and press INIT.";
            }
        }

        synchronized void setStep(int step) {
            this.step = step;
        }

        synchronized void fail(String message) {
            state = "failed";
            this.message = message;
            finished = System.currentTimeMillis();
        }

        synchronized void say(String line) {
            log.add(line);
            if (log.size() > 2000) log.subList(0, 500).clear();
        }

        /** Runs a long command, keeping its output in the log; returns its exit code. */
        int stream(List<String> cmd) {
            say("$ " + String.join(" ", cmd));
            try {
                Process p = new ProcessBuilder(cmd).directory(ROOT.toFile()).redirectErrorStream(true).start();
                // On Windows, Gradle's background process can hold the output open after the build
                // ends, so wait for the command itself and not for the end of its output
                Thread reader = new Thread(() -> read(p), "output");
                reader.setDaemon(true);
                reader.start();
                int code = p.waitFor();
                reader.join(3000);
                return code;
            } catch (IOException e) {
                say(e.toString());
                return 1;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return 1;
            }
        }

        void read(Process p) {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    say(line);
                    if (JAVA_ERROR.matcher(line).find()) {
                        String mistake = line.trim().replace(ROOT + File.separator, "");
                        synchronized (this) {
                            details.add(WINDOWS ? mistake.replace('\\', '/') : mistake);
                        }
                    }
                }
            } catch (IOException e) {
                say(e.toString());
            }
        }

        synchronized String json() {
            long end = finished > 0 ? finished : System.currentTimeMillis();
            long seconds = started > 0 ? Math.round((end - started) / 1000.0) : 0;
            List<String> lastDetails = details.subList(Math.max(0, details.size() - 20), details.size());
            List<String> lastLog = log.subList(Math.max(0, log.size() - 300), log.size());
            List<String> steps = List.of(STEPS);
            return "{\"state\":" + str(state) + ",\"step\":" + step + ",\"steps\":" + strs(steps)
                    + ",\"message\":" + str(message) + ",\"details\":" + strs(lastDetails)
                    + ",\"log\":" + str(String.join("\n", lastLog)) + ",\"seconds\":" + seconds + "}";
        }
    }

    // ---- Small helpers ----

    /** The {@link Result} code of a command that isn't installed. */
    static final int NOT_FOUND = -1000;

    record Result(int code, String output) {}

    /** Runs a short command; never throws. */
    static Result run(List<String> cmd, int timeoutSeconds) {
        try {
            Process p = new ProcessBuilder(cmd).directory(ROOT.toFile()).redirectErrorStream(true).start();
            if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Result(1, "timed out");
            }
            return new Result(p.exitValue(), new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new Result(NOT_FOUND, e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(1, "interrupted");
        }
    }

    static List<String> concat(List<String> first, String... rest) {
        List<String> all = new ArrayList<>(first);
        all.addAll(List.of(rest));
        return all;
    }

    static String str(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.append('"').toString();
    }

    static String strs(List<String> list) {
        List<String> quoted = new ArrayList<>();
        for (String s : list) quoted.add(str(s));
        return "[" + String.join(",", quoted) + "]";
    }
}
