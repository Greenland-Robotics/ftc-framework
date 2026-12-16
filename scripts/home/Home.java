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
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The home page: one place with a button for everything, at http://localhost:8800. It starts the
 * digital twin and the "Send code to the robot" page, and runs the Gradle tasks in {@link #TOOLS}.
 * The dev container starts it; in Android Studio the "Home page" run configuration does, through
 * gradle/home.gradle.
 *
 * <p>Added a Gradle task? Add it to TOOLS. CI runs {@code java scripts/home/Home.java --check},
 * which fails if a task has no button, VS Code task or Android Studio run configuration.
 *
 * <p>Run it from the repository root, no build needed: {@code java scripts/home/Home.java [port]}
 */
public class Home {
    /** What a tool is: a page that is always on, a page you start (one at a time), or a job that ends. */
    enum Kind { PAGE, PLAY, JOB }

    record Tool(String id, Kind kind, String title, String about, List<String> command) {}

    static final Path ROOT = Path.of("").toAbsolutePath();
    static final Path PAGE = ROOT.resolve("scripts/home/index.html");
    static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    /** Every button on the page. It never runs anything else. */
    static final List<Tool> TOOLS = List.of(
            new Tool("twin", Kind.PAGE, "Try my code", "Drive a pretend robot with your real code. No robot needed.",
                    List.of(JAVA, "-Dtwin.browser=false", "twin/Twin.java")),
            new Tool("deploy", Kind.PAGE, "Send code to the robot", "Put your code on the real robot.",
                    List.of(JAVA, "scripts/deploy-page/DeployPage.java")),
            new Tool("tune", Kind.PLAY, "Tuning demo", "Watch a pretend lift, arm or flywheel tune itself.",
                    gradle("-q", "-Dvisualizer.browser=false", ":examples:tune")),
            new Tool("examples", Kind.PLAY, "All examples", "See how behavior trees work, one step at a time.",
                    gradle("-q", "-Dvisualizer.browser=false", ":examples:run")),
            new Tool("build", Kind.JOB, "Check my code", "Builds the robot app and shows any mistakes. Sends nothing.",
                    gradle(":robot:assembleDebug")),
            new Tool("test", Kind.JOB, "Run the tests", "Checks that the robot's building blocks still work.",
                    gradle(":framework:test", ":sdk:testDebugUnitTest")),
            new Tool("libraries", Kind.JOB, "Get the twin's libraries again", "If the pretend robot won't start.",
                    gradle(":robot:twinLibraries")),
            new Tool("vscode", Kind.JOB, "Fix VS Code's red lines", "If VS Code says code is wrong but it builds fine.",
                    gradle(":robot:vscodeClasspath")),
            new Tool("clean", Kind.JOB, "Clean", "If building fails for a strange reason. The next build is slower.",
                    gradle("clean")));

    static final List<Running> PAGES = new ArrayList<>();
    // Guarded by the class
    static Running play;
    static Running job;

    static List<String> gradle(String... arguments) {
        // Through cmd, and by its short name, so a folder with spaces in its name works
        List<String> all = new ArrayList<>(WINDOWS ? List.of("cmd", "/c", ".\\gradlew.bat") : List.of("./gradlew"));
        all.add("--console=plain");
        all.addAll(List.of(arguments));
        return all;
    }

    public static void main(String[] args) throws IOException {
        if (!Files.exists(PAGE)) {
            System.err.println("Run this from the repository root: java scripts/home/Home.java");
            System.exit(1);
        }
        if (List.of(args).contains("--check")) System.exit(check() ? 0 : 1);
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8800;
        HttpServer server = null;
        while (server == null) {
            try {
                // The container's port is forwarded from outside it; anywhere else, only this computer may connect
                server = HttpServer.create(inContainer() ? new InetSocketAddress("0.0.0.0", port)
                        : new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            } catch (BindException e) {
                if (isThisProject(port)) {
                    System.out.println("Already running: http://localhost:" + port);
                    openBrowser("http://localhost:" + port);
                    return;
                }
                if (++port > 65535) throw e;        // Another robot's home page
            }
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            for (Running r : PAGES) r.stop();
            if (play != null) play.stop();
            if (job != null) job.stop();
        }));
        for (Tool tool : TOOLS) if (tool.kind == Kind.PAGE) PAGES.add(new Running(tool));
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", Home::handle);
        server.start();
        System.out.println("Home page: http://localhost:" + port);
        openBrowser("http://localhost:" + port);
    }

    // ---- Running a tool ----

    static final class Running {
        static final Pattern URL = Pattern.compile("http://localhost:\\d+");
        static final Pattern MISTAKE = Pattern.compile("\\.java:\\d+: error:|^e: |FAILED$");

        final Tool tool;
        final long started = System.currentTimeMillis();
        final List<String> log = new ArrayList<>();
        final List<String> mistakes = new ArrayList<>();
        Process process;
        String url = "";
        String state = "running";       // running, done, failed, stopped
        long finished;

        Running(Tool tool) {
            this.tool = tool;
            try {
                ProcessBuilder builder = new ProcessBuilder(tool.command).directory(ROOT.toFile()).redirectErrorStream(true);
                builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
                // The twin and the send-code page stop when this does, and don't open a browser themselves
                builder.environment().put("HOME_PAGE_PID", String.valueOf(ProcessHandle.current().pid()));
                process = builder.start();
                process.getOutputStream().close();
            } catch (IOException e) {
                say(e.toString());
                end("failed");
                return;
            }
            Thread reader = daemon(this::read);
            daemon(() -> {
                try {
                    // Wait for the command itself: on Windows, Gradle's background process can keep its output open
                    int code = process.waitFor();
                    reader.join(3000);
                    end(code == 0 ? "done" : "failed");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        static Thread daemon(Runnable work) {
            Thread thread = new Thread(work);
            thread.setDaemon(true);
            thread.start();
            return thread;
        }

        void read() {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) say(line);
            } catch (IOException e) {
                // It ended
            }
        }

        synchronized void say(String line) {
            log.add(line);
            if (log.size() > 1000) log.subList(0, 300).clear();
            Matcher found = URL.matcher(line);
            if (url.isEmpty() && tool.kind != Kind.JOB && found.find()) url = found.group();
            if (MISTAKE.matcher(line).find() && mistakes.size() < 20) {
                mistakes.add(line.trim().replace(ROOT + File.separator, "").replace('\\', '/'));
            }
        }

        synchronized void end(String how) {
            if (!state.equals("running")) return;
            state = how;
            finished = System.currentTimeMillis();
        }

        void stop() {
            end("stopped");
            if (process == null) return;
            process.descendants().forEach(ProcessHandle::destroy);
            process.destroy();
        }

        synchronized boolean isRunning() {
            return state.equals("running");
        }

        synchronized String json() {
            long seconds = ((finished > 0 ? finished : System.currentTimeMillis()) - started) / 1000;
            return "{\"id\":" + str(tool.id) + ",\"state\":" + str(state) + ",\"url\":" + str(url) + ",\"seconds\":" + seconds
                    + ",\"mistakes\":" + strs(mistakes) + ",\"log\":" + str(String.join("\n", log.subList(Math.max(0, log.size() - 200), log.size()))) + "}";
        }
    }

    /** A button. Returns what to tell the student if it can't be done now. */
    static synchronized String press(String id) {
        Tool tool = TOOLS.stream().filter(t -> t.id.equals(id)).findFirst().orElse(null);
        if (tool == null) return "There's no such button.";
        if (tool.kind == Kind.PAGE) {
            for (int i = 0; i < PAGES.size(); i++) {
                if (PAGES.get(i).tool != tool) continue;
                PAGES.get(i).stop();
                PAGES.set(i, new Running(tool));
            }
        } else if (tool.kind == Kind.PLAY) {
            stopPlaying();
            play = new Running(tool);
        } else {
            if (job != null && job.isRunning()) return "Wait until \"" + job.tool.title + "\" is done.";
            job = new Running(tool);
        }
        return "";
    }

    /** The games share one port, so the last one has to be gone before the next can start. */
    static synchronized void stopPlaying() {
        if (play == null) return;
        play.stop();
        for (int i = 0; i < 50 && portInUse(8765); i++) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        play = null;
    }

    static boolean portInUse(int port) {
        try (java.net.Socket socket = new java.net.Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 200);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // ---- Web requests ----

    static void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            boolean get = ex.getRequestMethod().equals("GET");
            boolean post = ex.getRequestMethod().equals("POST");
            if (!fromThisPage(ex)) {
                send(ex, 403, "Not allowed", "text/plain");
            } else if (get && path.equals("/")) {
                send(ex, 200, Files.readString(PAGE), "text/html; charset=utf-8");
            } else if (get && path.equals("/api/project")) {
                send(ex, 200, ROOT.toString(), "text/plain; charset=utf-8");
            } else if (get && path.equals("/api/status")) {
                send(ex, 200, status(), "application/json");
            } else if (post && path.equals("/api/press")) {
                send(ex, 200, "{\"error\":" + str(press(new String(ex.getRequestBody().readNBytes(50), StandardCharsets.UTF_8))) + "}", "application/json");
            } else if (post && path.equals("/api/stop")) {
                stopPlaying();
                send(ex, 200, "{}", "application/json");
            } else {
                send(ex, 404, "Not found", "text/plain");
            }
        } finally {
            ex.close();
        }
    }

    static String status() {
        Running playing = play;
        Running working = job;
        return "{\"project\":" + str(ROOT.toString()) + ",\"name\":" + str(ROOT.getFileName().toString().replaceAll("(?<=.)[-_ ]?20\\d\\d$", ""))
                + ",\"tools\":[" + TOOLS.stream().map(t -> "{\"id\":" + str(t.id) + ",\"kind\":" + str(t.kind.name()) + ",\"title\":" + str(t.title)
                        + ",\"about\":" + str(t.about) + "}").collect(Collectors.joining(","))
                + "],\"pages\":[" + List.copyOf(PAGES).stream().map(Running::json).collect(Collectors.joining(","))
                + "],\"play\":" + (playing == null ? "null" : playing.json()) + ",\"job\":" + (working == null ? "null" : working.json()) + "}";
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

    // ---- The check for CI ----

    /** Whether a student can click every Gradle task this repository adds. */
    static boolean check() throws IOException {
        StringBuilder clickable = new StringBuilder(TOOLS.toString());
        StringBuilder gradle = new StringBuilder();
        clickable.append(Files.readString(ROOT.resolve(".vscode/tasks.json")));
        try (Stream<Path> files = Files.list(ROOT.resolve(".run"))) {
            for (Path file : files.collect(Collectors.toList())) clickable.append(Files.readString(file));
        }
        try (Stream<Path> files = Files.walk(ROOT, 2)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".gradle") && Files.isRegularFile(f)).collect(Collectors.toList())) {
                gradle.append(Files.readString(file)).append('\n');
            }
        }
        boolean good = true;
        Matcher tasks = Pattern.compile("tasks\\.register\\(\\s*['\"](\\w+)['\"]").matcher(gradle);
        while (tasks.find()) {
            String name = tasks.group(1);
            // A task that only runs as part of another one, or of every build, needs no button
            Matcher variable = Pattern.compile("def\\s+(\\w+)\\s*=\\s*tasks\\.register\\(\\s*['\"]" + name + "['\"]").matcher(gradle);
            boolean found = Pattern.compile(":" + name + "\\b").matcher(clickable).find()
                    || Pattern.compile("dependsOn\\(?\\s*['\"][\\w:]*\\b" + name + "['\"]").matcher(gradle).find()
                    || variable.find() && Pattern.compile("addGeneratedSourceDirectory\\(\\s*" + variable.group(1) + "\\b").matcher(gradle).find();
            System.out.println((found ? "ok: " : "FAILED: add it to TOOLS in scripts/home/Home.java: ") + name);
            good &= found;
        }
        return good;
    }

    // ---- Small helpers ----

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

    static boolean inContainer() {
        return Files.exists(Path.of("/.dockerenv")) || System.getenv("REMOTE_CONTAINERS") != null;
    }

    static void openBrowser(String url) {
        if (inContainer() || "false".equals(System.getProperty("home.browser"))) return;     // VS Code opens it
        List<String> command = WINDOWS ? List.of("rundll32", "url.dll,FileProtocolHandler", url)
                : List.of(System.getProperty("os.name").startsWith("Mac") ? "open" : "xdg-open", url);
        try {
            new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            System.out.println("Open " + url + " in your browser.");
        }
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

    static String strs(List<String> list) {
        return list.stream().map(Home::str).collect(Collectors.joining(",", "[", "]"));
    }
}
