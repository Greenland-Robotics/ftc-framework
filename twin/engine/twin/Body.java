package twin;

import java.util.List;

/**
 * The robot's frame on its four mecanum wheels. Each motor pushes its wheel with a force that
 * fades as the wheel nears its top speed; the forces add up to how the robot moves. Field
 * coordinates are Pedro's: inches from the corner at the audience's left, heading 0 = +x,
 * counterclockwise positive.
 */
public final class Body {
    public final double length;      // Front to back, inches
    public final double width;
    private final MotorSim[] wheels; // left front, right front, left back, right back; may hold nulls
    private final double freeSpeed;  // inches per second with no load
    private final double turnRadius; // Half the wheelbase plus half the track
    private final double wheelPush;  // Acceleration one wheel gives at full power from standstill, in/s²
    private final double grip;       // The most one wheel can push before it slips, in/s²
    private final double friction;   // How fast it slows down when coasting, in/s²
    private final double strafeDrag; // Extra drag going sideways, per second
    private final double ticksPerInch;

    double x;
    double y;
    double heading;
    double vx;      // Field frame
    double vy;
    double omega;

    Body(Settings settings, MotorSim[] wheels) {
        this.wheels = wheels;
        length = settings.number("robot.length", 18);
        width = settings.number("robot.width", 18);
        double kilograms = settings.number("robot.pounds", 30) * 0.4536;
        double wheelInches = settings.number("drive.wheelDiameter", 4.094);
        MotorSim motor = null;
        for (MotorSim wheel : wheels) if (wheel != null) motor = wheel;
        double rpm = motor == null ? 312 : motor.freeRpm;
        freeSpeed = rpm / 60 * Math.PI * wheelInches;
        turnRadius = (settings.number("drive.wheelbase", 13) + settings.number("drive.track", 14)) / 2;
        // A goBILDA 5203 has 24.3 kg·cm (2.38 N·m) of stall torque at 312 rpm; other gearboxes trade speed for torque
        double newtons = 2.38 * 312 / rpm / (wheelInches * 0.0254 / 2);
        wheelPush = newtons / kilograms * 39.37;
        grip = settings.number("drive.grip", 0.9) * 386 / 4;
        // Pedro's tuners measure how fast the robot slows down when it coasts. Sideways, the rollers
        // drag more the faster it goes: this gives the measured number around 30 inches per second.
        friction = Math.abs(settings.number("drive.coast", 35));
        strafeDrag = Math.max(0, Math.abs(settings.number("drive.coastSideways", 78)) - friction) / 30;
        ticksPerInch = motor == null ? 1 : motor.ticksPerTurn / (Math.PI * wheelInches);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    /** Radians; 0 faces +x. */
    public double heading() {
        return heading;
    }

    /** Field position of a point given from the robot's center: inches ahead and to its left. */
    public double[] toField(double ahead, double left) {
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        return new double[] {x + ahead * cos - left * sin, y + ahead * sin + left * cos};
    }

    /** Where a field point is from the robot's center: {inches ahead, inches to its left}. */
    public double[] toRobot(double fieldX, double fieldY) {
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        double dx = fieldX - x;
        double dy = fieldY - y;
        return new double[] {dx * cos + dy * sin, -dx * sin + dy * cos};
    }

    double[][] corners() {
        return new double[][] {
                toField(length / 2, width / 2), toField(length / 2, -width / 2),
                toField(-length / 2, -width / 2), toField(-length / 2, width / 2)};
    }

    void place(double x, double y, double heading) {
        this.x = x;
        this.y = y;
        this.heading = heading;
        vx = vy = omega = 0;
    }

    void step(double dt, List<Obstacle> obstacles) {
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        double forward = vx * cos + vy * sin;
        double left = -vx * sin + vy * cos;

        double ahead = 0;
        double sideways = 0;
        double turning = 0;
        for (int i = 0; i < 4; i++) {
            double side = i % 2 == 0 ? -1 : 1;         // Left wheels turn the robot right when they push forward
            double slant = i == 0 || i == 3 ? -1 : 1;  // Left front and right back push right when they roll forward
            double speed = forward + slant * left + side * turnRadius * omega;
            MotorSim motor = wheels[i];
            double push = 0;
            if (motor != null) {
                if (!motor.coasting()) {
                    push = wheelPush * (motor.power() * MotorSim.BATTERY / 12 - speed / freeSpeed);
                    push = MotorSim.clamp(push, -grip, grip);
                }
                motor.rpm = speed / freeSpeed * motor.freeRpm * motor.mounting;
                motor.ticks += speed * ticksPerInch * dt * motor.mounting;
            }
            ahead += push;
            sideways += slant * push;
            turning += side * push;
        }
        // A robot resists turning about like a solid box of its size
        double inertia = (length * length + width * width) / 12 / turnRadius;
        double alpha = turning / inertia;

        sideways -= strafeDrag * left;

        // Rolling friction: stops it when coasting, and holds it still at very low power
        double speed = Math.hypot(forward, left) + Math.abs(omega) * turnRadius;
        double pushing = Math.hypot(ahead, sideways) + Math.abs(turning);
        if (speed < 0.3 && pushing < friction) {
            vx = vy = omega = 0;
        } else {
            double travel = Math.hypot(forward, left);
            if (travel > 1e-6) {
                double loss = Math.min(friction, travel / dt);
                ahead -= loss * forward / speed;
                sideways -= loss * left / speed;
            }
            double spin = Math.abs(omega) * turnRadius;
            if (spin > 1e-6) alpha -= Math.signum(omega) * Math.min(friction * spin / speed / inertia, Math.abs(omega) / dt);
            vx += (ahead * cos - sideways * sin) * dt;
            vy += (ahead * sin + sideways * cos) * dt;
            omega += alpha * dt;
        }
        x += vx * dt;
        y += vy * dt;
        heading += omega * dt;
        stayOnField();
        for (Obstacle obstacle : obstacles) bump(obstacle);
    }

    private void stayOnField() {
        double half = (length * Math.abs(Math.cos(heading)) + width * Math.abs(Math.sin(heading))) / 2;
        double halfY = (length * Math.abs(Math.sin(heading)) + width * Math.abs(Math.cos(heading))) / 2;
        if (x < half) { x = half; vx = Math.max(0, vx); }
        if (x > World.SIZE - half) { x = World.SIZE - half; vx = Math.min(0, vx); }
        if (y < halfY) { y = halfY; vy = Math.max(0, vy); }
        if (y > World.SIZE - halfY) { y = World.SIZE - halfY; vy = Math.min(0, vy); }
    }

    /** Pushes the robot out of an obstacle it overlaps, the shortest way. */
    private void bump(Obstacle o) {
        double[][] corners = corners();
        double[][] axes = {{1, 0}, {0, 1}, {Math.cos(heading), Math.sin(heading)}, {-Math.sin(heading), Math.cos(heading)}};
        double least = Double.MAX_VALUE;
        double[] out = null;
        for (double[] axis : axes) {
            double obstacleHalf = o.width / 2 * Math.abs(axis[0]) + o.height / 2 * Math.abs(axis[1]);
            double center = (x - o.x) * axis[0] + (y - o.y) * axis[1];
            double robotHalf = 0;
            for (double[] c : corners) {
                robotHalf = Math.max(robotHalf, Math.abs((c[0] - x) * axis[0] + (c[1] - y) * axis[1]));
            }
            double overlap = obstacleHalf + robotHalf - Math.abs(center);
            if (overlap <= 0) return;
            if (overlap < least) {
                least = overlap;
                double sign = center < 0 ? -1 : 1;
                out = new double[] {axis[0] * sign, axis[1] * sign};
            }
        }
        x += out[0] * least;
        y += out[1] * least;
        double into = vx * out[0] + vy * out[1];
        if (into < 0) {
            vx -= into * out[0];
            vy -= into * out[1];
        }
    }
}
