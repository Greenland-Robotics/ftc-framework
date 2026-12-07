package twin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The field, the robot on it and everything plugged into the robot. The season's {@link Game} uses this. */
public final class World {
    public static final double SIZE = 144;
    private static final double GRAVITY = 386;   // in/s²

    /** Solid things on the field. Fill it in the game's reset(). */
    public final List<Obstacle> obstacles = new ArrayList<>();
    /** Pieces on the floor or in the air. Take one out when the robot holds it or it's in a goal. */
    public final List<Piece> pieces = new ArrayList<>();
    /** Lines for the score box: what, then points. */
    public final Map<String, Integer> score = new LinkedHashMap<>();
    /** What the robot is holding; drawn on top of it. */
    public final List<Piece> held = new ArrayList<>();
    public final Random random = new Random(1);
    public final Settings settings;

    final Map<String, MotorSim> motors = new LinkedHashMap<>();
    final Map<String, ServoSim> servos = new LinkedHashMap<>();
    final Map<String, SensorSim> sensors = new LinkedHashMap<>();
    final List<Shaft> shafts = new ArrayList<>();
    final List<String> messages = new ArrayList<>();
    Body robot;
    Pinpoint pinpoint;
    String alliance = "red";
    /** stopped, init, auto or teleop. */
    String phase = "stopped";
    double phaseTime;

    World(Settings settings) {
        this.settings = settings;
    }

    // ---- For the game ----

    public Body robot() {
        return robot;
    }

    /** "red" or "blue", as picked on the page. */
    public String alliance() {
        return alliance;
    }

    public boolean inAuto() {
        return phase.equals("auto");
    }

    public boolean inTeleOp() {
        return phase.equals("teleop");
    }

    /** Seconds since the running Auto or TeleOp started. */
    public double time() {
        return phaseTime;
    }

    /** Degrees; 0 faces +x. */
    public void placeRobot(double x, double y, double degrees) {
        robot.place(x, y, Math.toRadians(degrees));
    }

    /** A motor by its configured name, or null if this robot has none by that name. */
    public MotorSim motor(String name) {
        return motors.get(name);
    }

    public ServoSim servo(String name) {
        return servos.get(name);
    }

    public SensorSim sensor(String name) {
        return sensors.get(name);
    }

    /** Takes a share (0..1) of the speed out of a mechanism, like a ball does going through a flywheel. */
    public void slowDown(String motorName, double share) {
        for (Shaft shaft : shafts) {
            for (MotorSim motor : shaft.motors) if (motor.name.equals(motorName)) {
                shaft.rpm *= 1 - share;
                return;
            }
        }
    }

    /** A line in the page's "What happened" list. */
    public void say(String message) {
        messages.add(message);
    }

    // ---- Physics ----

    void step(double dt) {
        if (!phase.equals("stopped") && !phase.equals("init")) phaseTime += dt;
        for (Shaft shaft : shafts) shaft.step(dt);
        for (ServoSim servo : servos.values()) servo.step(dt);
        double beforeX = robot.x;
        double beforeY = robot.y;
        double beforeHeading = robot.heading;
        robot.step(dt, obstacles);
        if (pinpoint != null) {
            double middle = (beforeHeading + robot.heading) / 2;
            double dx = robot.x - beforeX;
            double dy = robot.y - beforeY;
            pinpoint.moved(dx * Math.cos(middle) + dy * Math.sin(middle), -dx * Math.sin(middle) + dy * Math.cos(middle),
                    robot.heading - beforeHeading, dt);
        }
    }

    void stepPieces(double dt) {
        double slowing = Math.exp(-1.2 * dt);
        for (Piece piece : pieces) {
            piece.x += piece.vx * dt;
            piece.y += piece.vy * dt;
            if (piece.isFlying()) {
                piece.vz -= GRAVITY * dt;
                piece.z += piece.vz * dt;
                if (piece.z <= 0) {
                    piece.z = 0;
                    piece.vz = piece.vz < -60 ? -piece.vz * 0.4 : 0;
                    piece.vx *= 0.6;
                    piece.vy *= 0.6;
                }
            } else {
                piece.vx *= slowing;
                piece.vy *= slowing;
                if (Math.hypot(piece.vx, piece.vy) < 0.5) piece.vx = piece.vy = 0;
                for (Obstacle o : obstacles) {
                    double nearX = MotorSim.clamp(piece.x, o.x - o.width / 2, o.x + o.width / 2);
                    double nearY = MotorSim.clamp(piece.y, o.y - o.height / 2, o.y + o.height / 2);
                    pushApart(piece, nearX, nearY, piece.radius);
                }
                pushByRobot(piece);
            }
            // The walls, also for balls that fly into them (FTC nets and walls send most of them back)
            if (piece.x < piece.radius) { piece.x = piece.radius; piece.vx = Math.abs(piece.vx) * 0.4; }
            if (piece.y < piece.radius) { piece.y = piece.radius; piece.vy = Math.abs(piece.vy) * 0.4; }
            if (piece.x > SIZE - piece.radius) { piece.x = SIZE - piece.radius; piece.vx = -Math.abs(piece.vx) * 0.4; }
            if (piece.y > SIZE - piece.radius) { piece.y = SIZE - piece.radius; piece.vy = -Math.abs(piece.vy) * 0.4; }
        }
        for (int i = 0; i < pieces.size(); i++) {
            Piece a = pieces.get(i);
            if (a.isFlying()) continue;
            for (int j = i + 1; j < pieces.size(); j++) {
                Piece b = pieces.get(j);
                if (b.isFlying()) continue;
                double dx = b.x - a.x;
                double dy = b.y - a.y;
                double reach = a.radius + b.radius;
                double distance = Math.hypot(dx, dy);
                if (distance >= reach || distance == 0) continue;
                double nx = dx / distance;
                double ny = dy / distance;
                double half = (reach - distance) / 2;
                a.x -= nx * half;
                a.y -= ny * half;
                b.x += nx * half;
                b.y += ny * half;
                double closing = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
                if (closing > 0) {
                    a.vx -= closing * 0.9 * nx;
                    a.vy -= closing * 0.9 * ny;
                    b.vx += closing * 0.9 * nx;
                    b.vy += closing * 0.9 * ny;
                }
            }
        }
    }

    private static void pushApart(Piece piece, double nearX, double nearY, double reach) {
        double dx = piece.x - nearX;
        double dy = piece.y - nearY;
        double distance = Math.hypot(dx, dy);
        if (distance >= reach || distance == 0) return;
        double nx = dx / distance;
        double ny = dy / distance;
        piece.x = nearX + nx * reach;
        piece.y = nearY + ny * reach;
        double into = piece.vx * nx + piece.vy * ny;
        if (into < 0) {
            piece.vx -= 1.4 * into * nx;
            piece.vy -= 1.4 * into * ny;
        }
    }

    private void pushByRobot(Piece piece) {
        double[] seen = robot.toRobot(piece.x, piece.y);
        double reachAhead = robot.length / 2 + piece.radius;
        double reachLeft = robot.width / 2 + piece.radius;
        if (Math.abs(seen[0]) >= reachAhead || Math.abs(seen[1]) >= reachLeft) return;
        boolean frontOrBack = reachAhead - Math.abs(seen[0]) < reachLeft - Math.abs(seen[1]);
        double ahead = frontOrBack ? Math.copySign(reachAhead, seen[0]) : seen[0];
        double left = frontOrBack ? seen[1] : Math.copySign(reachLeft, seen[1]);
        double[] out = robot.toField(ahead, left);
        piece.x = out[0];
        piece.y = out[1];
        piece.vx = robot.vx - robot.omega * (piece.y - robot.y);
        piece.vy = robot.vy + robot.omega * (piece.x - robot.x);
    }
}
