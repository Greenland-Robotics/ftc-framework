import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * The digital twin: your robot's real code, driving a pretend robot in the browser. Open
 * http://localhost:8780.
 *
 * <p>It watches the code. Every time a file is saved it compiles it against the same FTC SDK and
 * Pedro Pathing the robot uses, and restarts the twin's robot app (twin/engine, RobotApp) with it.
 * If the code has a mistake, the page shows the file and line, and the last good version keeps running.
 *
 * <p>Run it from the repository root, no build needed: {@code java twin/Twin.java [port]}. With
 * {@code --check} it opens no page: it presses INIT on every OpMode and fails if one has an error.
 */
public class Twin {
    static final Path ROOT = Path.of("").toAbsolutePath();
    static final Path TWIN = ROOT.resolve("twin");
    static final Path OUT = ROOT.resolve("build/twin");
    static final Path LIBS = OUT.resolve("libs");
    static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    static final Path AUTOS = ROOT.resolve("robot/src/robot/opmode");
    /** What goes on the robot. */
    static final List<String> TEAM_CODE = List.of("framework/src", "sdk/src", "pedro/src", "robot/src");
    static final List<String> TWIN_CODE = List.of("twin/android", "twin/engine", "twin/game");
    static final List<String> LIBRARY_FILES = List.of("build.dependencies.gradle", "build.common.gradle", "gradle/twin.gradle");
    static final String WIFI_ADDRESS = "192.168.43.1:5555";

    static final List<BlockingQueue<String>> VIEWERS = new CopyOnWriteArrayList<>();

    // What a page that has just opened needs to know
    static volatile String status = "{\"state\":\"starting\",\"message\":\"Starting...\"}";
    static volatile String about = "";
    static volatile String lastState = "";

    // The running robot app, and what to go back to after a restart. Guarded by the class.
    static Process app;
    static String wanted = "";            // The OpMode that is picked
    static boolean wantedInit;
    static boolean wantedStart;
    static boolean wantedSnap = true;
    static String wantedAlliance = "red";
    static int quickCrashes;

    public static void main(String[] args) throws Exception {
        boolean check = List.of(args).contains("--check");
        int port = args.length > 0 && !check ? Integer.parseInt(args[0]) : 8780;
        if (!Files.exists(TWIN.resolve("index.html"))) {
            System.err.println("Run this from the repository root: java twin/Twin.java");
            System.exit(1);
        }
        if (ToolProvider.getSystemJavaCompiler() == null) {
            System.err.println("This Java can't compile code. Use a JDK (17 or newer), like the one in the dev container.");
            System.exit(1);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Process p = app;
            if (p != null) p.destroyForcibly();
        }));
        if (check) System.exit(check() ? 0 : 1);
        stopWithHomePage();
        HttpServer server = null;
        while (server == null) {
            try {
                // The dev container forwards the port, which needs all addresses; elsewhere only this computer gets in
                server = HttpServer.create(new InetSocketAddress(inContainer() ? "0.0.0.0" : "127.0.0.1", port), 0);
            } catch (BindException e) {
                if (isThisProject(port)) {
                    System.out.println("Already running: http://localhost:" + port);
                    openBrowser(port);
                    return;
                }
                if (++port > 65535) throw e;        // Another robot's twin
            }
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", Twin::handle);
        server.start();
        System.out.println("Digital twin: http://localhost:" + port);
        openBrowser(port);
        watch();
    }

    /** When the home page (scripts/home) started this, it stops when that does. */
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

    static void openBrowser(int port) {
        if (inContainer() || "false".equals(System.getProperty("twin.browser")) || !Desktop.isDesktopSupported()) return;
        try {
            Desktop.getDesktop().browse(URI.create("http://localhost:" + port));
        } catch (IOException | UnsupportedOperationException e) {
            // They can open it themselves
        }
    }

    /** Whether the twin already running on this port runs this folder's code. */
    static boolean isThisProject(int port) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) URI.create("http://127.0.0.1:" + port + "/api/project").toURL().openConnection();
            c.setConnectTimeout(1000);
            c.setReadTimeout(2000);
            return c.getResponseCode() == 200 && new String(c.getInputStream().readAllBytes(), StandardCharsets.UTF_8).equals(ROOT.toString());
        } catch (IOException e) {
            return false;
        }
    }

    /** Presses INIT on every OpMode, for CI: finds crashes and hardware names that twin/robot.xml doesn't have. */
    static boolean check() throws Exception {
        build();
        for (int i = 0; i < 300 && about.isEmpty() && !status.contains("\"problem\"") && !status.contains("\"mistake\""); i++) Thread.sleep(100);
        if (about.isEmpty()) {
            System.out.println("FAILED: " + status);
            return false;
        }
        boolean good = true;
        Matcher names = Pattern.compile("\\{\"name\":\"((?:[^\"\\\\]|\\\\.)*)\",\"auto\"").matcher(about);
        // Code that uses a camera can't INIT here, and that's not a mistake
        boolean canFail = about.contains("\"unsupported\":[]");
        int count = 0;
        while (names.find()) {
            String name = names.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
            Process before = app;
            lastState = "";
            toApp("init " + name);
            Thread.sleep(2500);
            Matcher error = Pattern.compile("\"error\":\"((?:[^\"\\\\]|\\\\.)+)\"").matcher(lastState);
            String problem = app != before ? "The robot app crashed: " + status : lastState.isEmpty() ? "The robot app doesn't answer" : error.find() ? error.group(1) : "";
            System.out.println((problem.isEmpty() ? "INIT works: " : canFail ? "FAILED: " : "Can't check: ") + name + (problem.isEmpty() ? "" : "\n    " + problem));
            if (!problem.isEmpty() && canFail) good = false;
            toApp("stop");
            Thread.sleep(1500);
            count++;
        }
        return good && count > 0;
    }

    // ---- Watching and compiling the code ----

    /** Looks for saved files a few times a second (file events don't work in the dev container). */
    static void watch() throws Exception {
        String built = "";
        while (true) {
            String now = fingerprint();
            if (!now.equals(built)) {
                Thread.sleep(150);          // Let an editor finish saving several files
                if (!fingerprint().equals(now)) continue;
                built = now;
                try {
                    build();
                } catch (Exception e) {
                    e.printStackTrace();
                    setStatus("problem", "The twin couldn't get the code ready: " + e, List.of());
                }
            }
            Thread.sleep(300);
        }
    }

    static String fingerprint() throws IOException {
        StringBuilder all = new StringBuilder();
        List<String> places = new ArrayList<>(TEAM_CODE);
        places.addAll(TWIN_CODE);
        places.add("twin/robot.xml");
        places.add("twin/robot.properties");
        places.addAll(LIBRARY_FILES);
        for (String place : places) {
            if (!Files.exists(ROOT.resolve(place))) continue;
            try (Stream<Path> files = Files.walk(ROOT.resolve(place))) {
                for (Path file : files.filter(Files::isRegularFile).sorted().collect(Collectors.toList())) {
                    all.append(file).append(Files.getLastModifiedTime(file).toMillis()).append(Files.size(file)).append('\n');
                }
            } catch (java.io.UncheckedIOException | java.nio.file.NoSuchFileException e) {
                all.append(System.nanoTime());   // A file went away while looking: look again
            }
        }
        return all.toString();
    }

    static void build() throws Exception {
        if (!getLibraries()) return;
        setStatus("building", "Reading your code...", List.of());
        long started = System.nanoTime();
        String run = jars("run");
        Path next = OUT.resolve("next");
        delete(next);
        List<String[]> mistakes = new ArrayList<>();
        // Java 8 against android.jar, like the real build, so what compiles here compiles for the robot
        boolean good = compile(TEAM_CODE, next.resolve("team"), List.of("-source", "8", "-target", "8", "-g",
                "-encoding", "UTF-8", "-Xlint:none", "-nowarn", "-proc:none",
                "-bootclasspath", jars("compile"), "-classpath", run), mistakes);
        good = good && compile(TWIN_CODE, next.resolve("twin"), List.of("-g", "-encoding", "UTF-8", "-Xlint:none", "-nowarn",
                "-proc:none", "-classpath", join(next.resolve("team").toString(), run, jars("android"))), mistakes);
        if (!good) {
            setStatus("mistake", "Your code has a mistake in it. Fix it and save: the twin tries again by itself.", mistakes);
            return;
        }
        synchronized (Twin.class) {
            stopApp();
            for (String part : List.of("team", "twin")) {
                delete(OUT.resolve(part));
                Files.move(next.resolve(part), OUT.resolve(part), StandardCopyOption.REPLACE_EXISTING);
            }
            quickCrashes = 0;
            startApp();
        }
        System.out.printf("Code ready in %.1f s%n", (System.nanoTime() - started) / 1e9);
    }

    static boolean compile(List<String> places, Path out, List<String> options, List<String[]> mistakes) throws IOException {
        Files.createDirectories(out);
        List<Path> sources = new ArrayList<>();
        for (String place : places) {
            if (!Files.exists(ROOT.resolve(place))) continue;
            try (Stream<Path> files = Files.walk(ROOT.resolve(place))) {
                files.filter(f -> f.toString().endsWith(".java")).forEach(sources::add);
            }
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> found = new DiagnosticCollector<>();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(found, null, StandardCharsets.UTF_8)) {
            List<String> all = new ArrayList<>(options);
            all.add("-d");
            all.add(out.toString());
            boolean good = compiler.getTask(null, files, found, all, null, files.getJavaFileObjectsFromPaths(sources)).call();
            for (Diagnostic<? extends JavaFileObject> d : found.getDiagnostics()) {
                if (d.getKind() != Diagnostic.Kind.ERROR) continue;
                String file = "";
                String line = "";
                if (d.getSource() != null) {
                    Path path = Path.of(d.getSource().toUri());
                    file = ROOT.relativize(path).toString().replace('\\', '/') + ":" + d.getLineNumber();
                    List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                    int at = (int) d.getLineNumber() - 1;
                    if (at >= 0 && at < lines.size()) line = lines.get(at).trim();
                }
                mistakes.add(new String[] {file, d.getMessage(Locale.ENGLISH), line});
            }
            return good;
        }
    }

    /** Gets the FTC SDK and Pedro Pathing jars from Gradle, the first time and when they change. */
    static boolean getLibraries() throws Exception {
        Path done = OUT.resolve("libs.ready");
        StringBuilder wants = new StringBuilder();
        for (String file : LIBRARY_FILES) wants.append(Files.readString(ROOT.resolve(file)).replace("\r", "").hashCode()).append(' ');
        boolean haveSome = Files.exists(done) && Files.isDirectory(LIBS.resolve("run"));
        if (haveSome && Files.readString(done).equals(wants.toString())) return true;
        // ./gradlew :robot:twin has just exported them itself
        if (!Boolean.getBoolean("twin.libraries.ready")) {
            setStatus("building", "Getting the robot's libraries. The first time takes a few minutes...", List.of());
            List<String> gradle = new ArrayList<>(WINDOWS ? List.of("cmd", "/c", "gradlew.bat") : List.of("./gradlew"));
            gradle.addAll(List.of("--console=plain", "-q", ":robot:twinLibraries"));
            Process p = new ProcessBuilder(gradle).directory(ROOT.toFile()).redirectErrorStream(true).start();
            p.getOutputStream().close();
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) {
                System.out.println(output);
                if (haveSome) {
                    System.out.println("Couldn't update the libraries, so the twin uses the ones it already has.");
                    return true;        // Offline, for example. It tries again at the next change
                }
                if (output.contains("SDK location not found")) {
                    setStatus("problem", "This computer doesn't have the Android SDK. Open the project in the dev container or in Android Studio.", List.of());
                    return false;
                }
                setStatus("problem", "Couldn't get the robot's libraries. Check the internet connection, then press Restart. "
                        + "If that doesn't help, show a mentor:\n" + output.substring(Math.max(0, output.length() - 1500)), List.of());
                return false;
            }
        }
        Files.createDirectories(OUT);
        Files.writeString(done, wants.toString());
        return true;
    }

    static String jars(String folder) throws IOException {
        try (Stream<Path> files = Files.list(LIBS.resolve(folder))) {
            return join(files.filter(f -> f.toString().endsWith(".jar")).sorted().map(Path::toString).toArray(String[]::new));
        }
    }

    static String join(String... parts) {
        return String.join(java.io.File.pathSeparator, parts);
    }

    static void delete(Path folder) throws IOException {
        if (!Files.exists(folder)) return;
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.delete(file);
        }
    }

    // ---- The robot app ----

    /** Starts the robot app and puts it back to what it was doing. Call with the class locked. */
    static void startApp() throws IOException {
        setStatus("building", "Starting the robot app...", List.of());
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Files.createDirectories(OUT.resolve("sdcard/FIRST"));
        Path tuning = TWIN.resolve("tuning.properties");
        Path tuningOnRobot = OUT.resolve("sdcard/FIRST/tuning.properties");
        if (Files.exists(tuning) && !Files.exists(tuningOnRobot)) Files.copy(tuning, tuningOnRobot);
        // A file holds the long list of jars: Windows can't take it on the command line
        Path arguments = OUT.resolve("java.args");
        Files.writeString(arguments, "-cp \"" + join(OUT.resolve("twin").toString(), OUT.resolve("team").toString(), jars("run"), jars("android"))
                .replace("\\", "\\\\") + "\"\n");
        Process p = new ProcessBuilder(java, "-Xmx512m", "-XX:TieredStopAtLevel=1", "-XX:+IgnoreUnrecognizedVMOptions",
                "--enable-native-access=ALL-UNNAMED", "-Dfile.encoding=UTF-8",
                "-Djava.library.path=" + nativeLibraries(), "-Dtwin.sdcard=" + OUT.resolve("sdcard"), "@" + arguments, "twin.RobotApp",
                TWIN.toString(), OUT.resolve("team").toString()).directory(ROOT.toFile()).redirectErrorStream(true).start();
        app = p;
        long started = System.currentTimeMillis();
        Thread thread = new Thread(() -> listen(p, started), "robot app");
        thread.setDaemon(true);
        thread.start();
        toApp("snap " + (wantedSnap ? "on" : "off"));
        if (!wantedAlliance.equals("red")) toApp("alliance " + wantedAlliance);
        if (!wanted.isEmpty() && wantedInit) {
            // An Auto runs again from its start; a TeleOp carries on from where the robot was
            Matcher robot = Pattern.compile("\"phase\":\"teleop\".*?\"robot\":\\[([-\\d.]+),([-\\d.]+),([-\\d.]+)]").matcher(lastState);
            if (robot.find()) {
                toApp("place " + robot.group(1) + " " + robot.group(2) + " " + Math.toDegrees(Double.parseDouble(robot.group(3))));
                Matcher knew = Pattern.compile("\"thinks\":\\[([-\\d.E]+),([-\\d.E]+),([-\\d.E]+)],\"told\":(true|false)").matcher(lastState);
                if (knew.find()) toApp("resume " + knew.group(1) + " " + knew.group(2) + " " + knew.group(3) + " " + knew.group(4));
            }
            toApp("init " + wanted);
            if (wantedStart) toApp("start");
        }
    }

    /**
     * The FTC SDK loads Android's libRobotCore when it starts, though nothing here calls into it. A
     * computer can't load that file, so it gets one of Java's own small libraries under that name.
     */
    static Path nativeLibraries() throws IOException {
        Path folder = Files.createDirectories(OUT.resolve("native"));
        Path to = folder.resolve(System.mapLibraryName("RobotCore"));
        Path from = Path.of(System.getProperty("java.home"), WINDOWS ? "bin" : "lib", System.mapLibraryName("prefs"));
        // Windows can't replace it while the last robot app is still letting go of it
        if (!Files.exists(to) || Files.size(to) != Files.size(from)) Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
        return folder;
    }

    static void stopApp() {
        Process p = app;
        app = null;
        if (p == null) return;
        p.destroyForcibly();
        try {
            p.waitFor(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void listen(Process p, long started) {
        String problem = null;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (p != app) continue;
                String text = line.length() > 2 ? line.substring(2) : "";
                if (line.startsWith("S ")) {
                    lastState = text;
                    broadcast("state", text);
                } else if (line.startsWith("A ")) {
                    about = text;
                    broadcast("about", text);
                    setStatus("ready", "Running your latest code", List.of());
                } else if (line.startsWith("X ")) {
                    problem = text;
                } else {
                    broadcast("log", str(line.startsWith("L ") ? text : line));
                }
            }
        } catch (IOException e) {
            // It ended
        }
        synchronized (Twin.class) {
            if (p != app) return;       // Stopped on purpose
            app = null;
            wantedInit = wantedStart = false;       // Don't run straight into the same crash
            quickCrashes = System.currentTimeMillis() - started < 5000 ? quickCrashes + 1 : 0;
            String message = problem == null ? "The robot app stopped." : problem;
            if (quickCrashes < 2) {
                try {
                    startApp();
                    broadcast("crash", str(message));
                    return;
                } catch (IOException e) {
                    message = e.toString();
                }
            }
            setStatus("problem", message, List.of());
        }
    }

    static synchronized void toApp(String command) {
        Process p = app;
        if (p == null) return;
        try {
            p.getOutputStream().write((command + "\n").getBytes(StandardCharsets.UTF_8));
            p.getOutputStream().flush();
        } catch (IOException e) {
            // It is stopping
        }
    }

    /** A button or stick on the page. */
    static synchronized void command(String command) throws IOException {
        if (command.length() > 300 || command.contains("\n") || command.contains("\r")) return;
        String[] parts = command.split(" ", 2);
        String rest = parts.length > 1 ? parts[1] : "";
        switch (parts[0]) {
            case "init":
                wanted = rest;
                wantedInit = true;
                wantedStart = false;
                break;
            case "start": wantedStart = wantedInit; break;
            case "stop":
            case "reset": wantedInit = wantedStart = false; break;
            case "alliance":
                wantedAlliance = rest.equals("blue") ? "blue" : "red";
                wantedInit = wantedStart = false;
                break;
            case "snap": wantedSnap = rest.equals("on"); break;
            case "restart":
                // Like switching the robot off and on
                wantedInit = wantedStart = false;
                quickCrashes = 0;
                stopApp();
                if (Files.isDirectory(OUT.resolve("twin")) && Files.exists(OUT.resolve("libs.ready"))) startApp();
                else Files.setLastModifiedTime(TWIN.resolve("robot.properties"), java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis()));
                return;
            case "pad": case "place": case "sensor": break;
            default: return;
        }
        toApp(command);
    }

    // ---- The page ----

    static void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            if (!fromThisPage(ex)) {
                send(ex, 403, "Not allowed", "text/plain");
            } else if (method.equals("GET") && path.equals("/")) {
                send(ex, 200, Files.readString(TWIN.resolve("index.html")), "text/html; charset=utf-8");
            } else if (method.equals("GET") && path.equals("/api/project")) {
                // The home page asks this from its own address
                String origin = ex.getRequestHeaders().getFirst("Origin");
                if (origin != null) ex.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
                send(ex, 200, ROOT.toString(), "text/plain; charset=utf-8");
            } else if (method.equals("POST") && path.equals("/settings")) {
                send(ex, 200, saveSetting(new String(ex.getRequestBody().readNBytes(1000), StandardCharsets.UTF_8)), "application/json");
            } else if (method.equals("GET") && path.equals("/paths")) {
                send(ex, 200, plannedPaths(), "application/json; charset=utf-8");
            } else if (method.equals("POST") && path.equals("/paths")) {
                send(ex, 200, savePath(new String(ex.getRequestBody().readNBytes(200_000), StandardCharsets.UTF_8)), "application/json; charset=utf-8");
            } else if (method.equals("GET") && path.equals("/settings-diff")) {
                send(ex, 200, settingsDiff(), "text/plain; charset=utf-8");
            } else if (method.equals("GET") && path.equals("/events")) {
                events(ex);
            } else if (method.equals("GET") && path.equals("/about-opmode")) {
                send(ex, 200, aboutOpMode(String.valueOf(ex.getRequestURI().getQuery())), "text/plain; charset=utf-8");
            } else if (method.equals("POST") && path.equals("/do")) {
                command(new String(ex.getRequestBody().readNBytes(1000), StandardCharsets.UTF_8));
                send(ex, 200, "ok", "text/plain");
            } else if (method.equals("POST") && path.equals("/copy-from-robot")) {
                String file = new String(ex.getRequestBody().readNBytes(300), StandardCharsets.UTF_8);
                send(ex, 200, copyFromRobot(file), "application/json");
            } else {
                send(ex, 404, "Not found", "text/plain");
            }
        } finally {
            ex.close();
        }
    }

    // ---- Measurements typed into the page ----

    /** Body: the setting's name, its new value, and "guess" or "measured", on three lines. Changes that one line of the file. */
    static synchronized String saveSetting(String body) throws IOException {
        String[] parts = body.split("\n", -1);
        if (parts.length != 3) return "{\"error\":\"Something went wrong. Reload the page.\"}";
        String key = parts[0];
        String value = parts[1].trim();
        Path file = TWIN.resolve("robot.properties");
        String text = Files.readString(file);
        Matcher line = Pattern.compile("(?m)^([ \\t]*" + Pattern.quote(key) + "[ \\t]*=[ \\t]*)([^\\r\\n]*)").matcher(text);
        if (key.isEmpty() || key.startsWith("#") || !line.find()) return "{\"error\":\"robot.properties has no such setting. Reload the page.\"}";
        String[] before = line.group(2).replaceAll("\\s*\\?\\s*$", "").trim().split("\\s+");
        if (!value.matches("[\\w.=+-]+( [\\w.=+-]+)*")) return "{\"error\":\"Use a number, or letters without symbols.\"}";
        for (String word : value.split(" ")) {
            String name = word.contains("=") ? word.substring(0, word.indexOf('=') + 1) : "";
            for (String old : before) {
                boolean same = name.isEmpty() ? before.length == 1 && !old.contains("=") : old.startsWith(name);
                if (!same || !old.substring(name.length()).matches(NUMBER)) continue;
                String number = word.substring(name.length());
                if (!number.matches(NUMBER)) return "{\"error\":\"That should be a number, like 12.5\"}";
                boolean size = name.isEmpty() ? key.startsWith("robot.") || key.startsWith("drive.") : name.matches("(rpm|ticks|travel|spinup)=");
                if (size && Double.parseDouble(number) <= 0) return "{\"error\":\"That should be more than 0.\"}";
            }
        }
        String changed = text.substring(0, line.start(2)) + value + (parts[2].equals("guess") ? " ?" : "") + text.substring(line.end(2));
        if (!changed.equals(text)) Files.writeString(file, changed);      // watch() sees it and restarts the robot app
        return "{\"error\":\"\"}";
    }

    static final String NUMBER = "[-+]?(\\d+\\.?\\d*|\\.\\d+)";

    // ---- Autos drawn with "Plan a path" ----

    static final String PLANNED = "// <path planner>";

    /** The Autos the page's path planner made: [["LeftSideAuto", "the whole file"], ...]. The page finds the path in them. */
    static String plannedPaths() throws IOException {
        List<String> found = new ArrayList<>();
        if (!Files.isDirectory(AUTOS)) return "[]";
        try (Stream<Path> files = Files.list(AUTOS)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().collect(Collectors.toList())) {
                String text = Files.readString(file);
                if (text.contains(PLANNED)) found.add("[" + str(file.getFileName().toString().replace(".java", "")) + "," + str(text) + "]");
            }
        }
        return "[" + String.join(",", found) + "]";
    }

    /** Body: the class's name on the first line, then the whole file. Never replaces a file the planner didn't make. */
    static synchronized String savePath(String body) throws IOException {
        String[] parts = body.split("\n", 2);
        if (parts.length != 2 || !parts[0].matches("[A-Z][A-Za-z0-9]{0,40}Auto|Auto") || !parts[1].contains(PLANNED) || !parts[1].endsWith("}\n")) {
            return "{\"error\":\"Something went wrong. Reload the page.\"}";
        }
        Path file = AUTOS.resolve(parts[0] + ".java");
        // The real name, because Macs and Windows think LeftAuto.java and leftauto.java are the same file
        if (Files.exists(file) && !(file.toRealPath().getFileName().equals(file.getFileName()) && Files.readString(file).contains(PLANNED))) {
            return "{\"error\":\"There's already a file called " + parts[0] + ".java. Pick another name.\"}";
        }
        Files.createDirectories(AUTOS);
        Files.writeString(file, parts[1]);      // watch() sees it and runs the new code
        return "{\"error\":\"\"}";
    }

    /** What changed in robot.properties since the last commit, or nothing. */
    static String settingsDiff() throws IOException {
        Process p;
        try {
            p = new ProcessBuilder("git", "diff", "--no-color", "--no-ext-diff", "-U0", "HEAD", "--", "twin/robot.properties")
                    .directory(ROOT.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            return "";       // No git on this computer
        }
        String diff = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return diff.lines().filter(l -> l.matches("^[-+][^-+].*")).collect(Collectors.joining("\n"));
    }

    /** Only this page may press the buttons, not another website open in the same browser. */
    static boolean fromThisPage(HttpExchange ex) {
        String here = "(localhost|127\\.0\\.0\\.1)(:\\d+)?$";
        String host = ex.getRequestHeaders().getFirst("Host");
        String origin = ex.getRequestHeaders().getFirst("Origin");
        return host != null && host.matches("^" + here) && (origin == null || origin.matches("^https?://" + here));
    }

    static void send(HttpExchange ex, int code, String text, String type) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }

    /** Keeps sending the page what happens, as server-sent events. */
    static void events(HttpExchange ex) throws IOException {
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(200);
        queue.add(event("status", status));
        if (!about.isEmpty()) queue.add(event("about", about));
        VIEWERS.add(queue);
        try {
            ex.getResponseHeaders().set("Content-Type", "text/event-stream");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.sendResponseHeaders(200, 0);
            OutputStream out = ex.getResponseBody();
            while (true) {
                String next = queue.poll(5, TimeUnit.SECONDS);
                out.write((next == null ? ": still here\n\n" : next).getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (IOException e) {
            // The page was closed
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            VIEWERS.remove(queue);
        }
    }

    static String event(String name, String json) {
        return "event: " + name + "\ndata: " + json + "\n\n";
    }

    static void broadcast(String name, String json) {
        for (BlockingQueue<String> queue : VIEWERS) {
            // A page that can't keep up misses pictures, not messages
            if (name.equals("state") && queue.size() > 10) continue;
            queue.offer(event(name, json));
        }
    }

    static void setStatus(String state, String message, List<String[]> mistakes) {
        List<String> list = new ArrayList<>();
        for (String[] m : mistakes) list.add("[" + str(m[0]) + "," + str(m[1]) + "," + str(m[2]) + "]");
        status = "{\"state\":" + str(state) + ",\"message\":" + str(message) + ",\"mistakes\":[" + String.join(",", list)
                + "],\"repo\":" + str(ROOT.getFileName().toString()) + "}";
        broadcast("status", status);
        if (!state.equals("building")) System.out.println(message);
        for (String[] m : mistakes) System.out.println("  " + m[0] + "  " + m[1]);
    }

    /** The comment above an OpMode's class, which says what its buttons do. */
    static String aboutOpMode(String className) throws IOException {
        if (!className.matches("[\\w.]+")) return "";
        for (String place : TEAM_CODE) {
            Path file = ROOT.resolve(place).resolve(className.replace('.', '/') + ".java");
            if (!Files.exists(file)) continue;
            Matcher comment = Pattern.compile("/\\*\\*((?:(?!\\*/).)*)\\*/\\s*(?:///?[^\\n]*\\s*)*(?:@[^\\n]*\\s*)*public (?:final )?class",
                    Pattern.DOTALL).matcher(Files.readString(file));
            if (!comment.find()) return "";
            return comment.group(1).replaceAll("(?m)^\\s*\\* ?", "").replaceAll("\\{@\\w+ ([^}]*)}", "$1")
                    .replaceAll("\\s*<p>\\s*", "\n\n").replaceAll("<li>", "• ").replaceAll("<[^>]+>", "")
                    .replace("&gt;", ">").replace("&lt;", "<").replaceAll("(?<!\\n)\\n(?![\\n•])", " ").trim();
        }
        return "";
    }

    // ---- Copying the real robot's configuration ----

    /** Copies a configuration (and saved tuning) off the Control Hub. Only reads from the robot. */
    static String copyFromRobot(String file) throws IOException {
        List<String> adb = findRobot();
        if (adb == null) {
            return "{\"error\":\"No robot found. Plug it in with a USB cable (or join its Wi-Fi and connect), and check it's switched on.\"}";
        }
        Set<String> names = new HashSet<>();
        for (String line : run(adb, "shell", "ls", "/sdcard/FIRST/").split("\\s*\\n\\s*")) {
            if (line.matches("[\\w .()-]+\\.xml")) names.add(line);
        }
        if (names.isEmpty()) return "{\"error\":\"The robot has no saved configuration yet. Make one on the Driver Station: Configure Robot.\"}";
        if (file.isEmpty() && names.size() == 1) file = names.iterator().next();
        if (!names.contains(file)) {
            return "{\"choose\":[" + names.stream().sorted().map(Twin::str).collect(Collectors.joining(",")) + "]}";
        }
        // exec-out, so the file arrives exactly as it is; the name is one of the checked ones above
        String xml = run(adb, "exec-out", "cat '/sdcard/FIRST/" + file + "'");
        if (!xml.contains("<Robot") || !xml.contains("</Robot>")) return "{\"error\":\"Couldn't read " + file + " from the robot. Try again.\"}";
        String tuning = run(adb, "exec-out", "cat /sdcard/FIRST/tuning.properties 2>/dev/null");
        boolean tuned = tuning.contains("=");
        Files.createDirectories(OUT.resolve("sdcard/FIRST"));
        if (tuned) {
            Files.writeString(TWIN.resolve("tuning.properties"), tuning);
            Files.writeString(OUT.resolve("sdcard/FIRST/tuning.properties"), tuning);
        } else {
            Files.deleteIfExists(TWIN.resolve("tuning.properties"));
            Files.deleteIfExists(OUT.resolve("sdcard/FIRST/tuning.properties"));
        }
        Files.writeString(TWIN.resolve("robot.xml"), xml.substring(xml.indexOf('<')));
        return "{\"done\":" + str("Copied " + file + (tuned ? " and the saved tuning" : "") + " from the robot.") + "}";
    }

    /** The adb command that reaches the robot, or null. The same places the send-code page looks. */
    static List<String> findRobot() {
        List<List<String>> ways = new ArrayList<>();
        if (inContainer()) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("host.docker.internal", 5037), 1000);
                ways.add(List.of("adb", "-H", "host.docker.internal", "-P", "5037"));
            } catch (IOException e) {
                // No adb on the computer
            }
        }
        ways.add(List.of("adb"));
        for (List<String> adb : ways) {
            for (String line : run(adb, "devices").split("\n")) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length != 2 || !parts[1].equals("device")) continue;
                if (parts[0].contains(":") && !parts[0].equals(WIFI_ADDRESS)) continue;
                List<String> found = new ArrayList<>(adb);
                found.addAll(List.of("-s", parts[0]));
                return found;
            }
        }
        return null;
    }

    /** Runs a short command and returns what it printed, or nothing if it failed. */
    static String run(List<String> start, String... rest) {
        List<String> command = new ArrayList<>(start);
        command.addAll(List.of(rest));
        try {
            Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            p.getOutputStream().close();
            Thread timeout = new Thread(() -> {
                try {
                    if (!p.waitFor(15, TimeUnit.SECONDS)) p.destroyForcibly();
                } catch (InterruptedException e) {
                    p.destroyForcibly();
                }
            });
            timeout.setDaemon(true);
            timeout.start();
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return p.waitFor() == 0 ? output : "";
        } catch (IOException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    static boolean inContainer() {
        return Files.exists(Path.of("/.dockerenv")) || System.getenv("REMOTE_CONTAINERS") != null;
    }

    static String str(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
}
