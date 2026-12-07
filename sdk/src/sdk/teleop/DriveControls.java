package sdk.teleop;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import behavior.input.EdgeDetector;
import behavior.runtime.Clock;

/**
 * How the driver's sticks become drive commands. The default is what most teams want:
 * <ul>
 *   <li>left stick moves (up = forward), right stick turns;</li>
 *   <li>field-centric: up on the stick is always away from the driver, whichever way the robot faces;</li>
 *   <li>hold the right bumper to drive at 40% for lining up;</li>
 *   <li>press back (share) to reset the heading, with the robot facing away from the driver.</li>
 * </ul>
 * TeleOpBase makes one for gamepad 1. Change it by overriding {@code driveControls()}:
 * <pre>
 * protected DriveControls driveControls() {
 *     return new DriveControls(driver).robotCentric().slowWhileHeld(driver.leftBumper(), 0.3);
 * }
 * </pre>
 * Commands follow FTC drive conventions: forward, strafe (positive = left), turn
 * (positive = counter-clockwise, to the left), each -1..1.
 */
public class DriveControls {
    private DoubleSupplier forward;
    private DoubleSupplier left;
    private DoubleSupplier turnLeft;
    private BooleanSupplier slow;
    private double slowScale = 0.4;
    private double turnScale = 1;
    private double curve = 1;
    private double startPower = 0;
    private double easeSeconds = 0;
    private final Eased move = new Eased();
    private final Eased spin = new Eased();
    private final Clock clock;
    private boolean fieldCentric = true;
    private EdgeDetector resetHeading;

    public DriveControls(Controller driver) {
        this(driver, Clock.system());
    }

    public DriveControls(Controller driver, Clock clock) {
        Objects.requireNonNull(driver, "driver");
        this.clock = Objects.requireNonNull(clock, "clock");
        DoubleSupplier leftX = driver.leftStickX();
        DoubleSupplier rightX = driver.rightStickX();
        forward = driver.leftStickY();
        left = () -> -leftX.getAsDouble();       // Stick right is positive; strafe left is positive
        turnLeft = () -> -rightX.getAsDouble();  // Same for turning
        slow = driver.rightBumper();
        resetHeading = new EdgeDetector(driver.back());
    }

    /** Up on the stick drives the robot's own forward, whichever way it faces. */
    public DriveControls robotCentric() {
        fieldCentric = false;
        return this;
    }

    /** Drives at {@code scale} (0..1) of full speed while {@code button} is held. */
    public DriveControls slowWhileHeld(BooleanSupplier button, double scale) {
        this.slow = Objects.requireNonNull(button, "button");
        this.slowScale = scale;
        return this;
    }

    /** Turns at {@code scale} of full speed, for robots that spin too fast to control. */
    public DriveControls turnScale(double scale) {
        this.turnScale = scale;
        return this;
    }

    /**
     * Makes small stick movements gentler, for a robot that feels touchy. A full stick is still full
     * power, and the direction the stick points doesn't change.
     *
     * @param curve 1 is a straight line (half stick, half power); 2 is gentler, 3 gentler still
     * @param startPower how much power it takes before the robot just starts to move (0..1). Every
     *     push starts from there, so a small one isn't too weak to do anything. Try 0.06.
     */
    public DriveControls stickCurve(double curve, double startPower) {
        if (!(curve >= 1 && startPower >= 0 && startPower < 1)) {
            throw new IllegalArgumentException("stickCurve needs a curve of 1 or more and a startPower from 0 to 1, not "
                    + curve + " and " + startPower);
        }
        this.curve = curve;
        this.startPower = startPower;
        return this;
    }

    /**
     * Speeds up smoothly: a sudden full stick takes this long to reach full power, so a quick tap
     * only moves the robot a little. Letting go still cuts the power right away. 0 turns it off.
     */
    public DriveControls easeIn(double seconds) {
        if (!(seconds >= 0)) {
            throw new IllegalArgumentException("easeIn needs 0 seconds or more, not " + seconds);
        }
        this.easeSeconds = seconds;
        return this;
    }

    /** Which button resets the heading. */
    public DriveControls resetHeadingOn(BooleanSupplier button) {
        this.resetHeading = new EdgeDetector(Objects.requireNonNull(button, "button"));
        return this;
    }

    // ---- Read every loop ----

    public double forward() {
        updateMove();
        return move.x;
    }

    public double strafe() {
        updateMove();
        return move.y;
    }

    public double turn() {
        double turn = turnLeft.getAsDouble();
        spin.update(turn * curveAt(Math.abs(turn)) * speed() * turnScale, 0);
        return spin.x;
    }

    public boolean isFieldCentric() {
        return fieldCentric;
    }

    /** True once per press of the reset-heading button; call once per loop. */
    public boolean resetHeadingPressed() {
        return resetHeading.update() == EdgeDetector.Edge.PRESSED;
    }

    /** Forward and strafe shrink together, by how far the stick is pushed in any direction. */
    private void updateMove() {
        double x = forward.getAsDouble();
        double y = left.getAsDouble();
        double scale = curveAt(Math.hypot(x, y)) * speed();
        move.update(x * scale, y * scale);
    }

    /** What to multiply a stick by when it's pushed this far (0..1) to get the power {@link #stickCurve} wants. */
    private double curveAt(double pushed) {
        if (pushed == 0 || pushed >= 1) {
            return 1;
        }
        return (startPower + (1 - startPower) * Math.pow(pushed, curve)) / pushed;
    }

    private double speed() {
        return slow.getAsBoolean() ? slowScale : 1;
    }

    /** Power that goes up no faster than {@link #easeIn} allows, always in the direction the stick points now. */
    private class Eased {
        /** If nobody read the sticks for a while (a path was running), ease in as if it was only this long. */
        private static final long LONGEST_LOOP_MS = 50;

        private double x;
        private double y;
        private long last;

        void update(double wantedX, double wantedY) {
            long now = clock.nowMillis();
            double seconds = Math.min(LONGEST_LOOP_MS, now - last) / 1000.0;
            last = now;
            double wanted = Math.hypot(wantedX, wantedY);
            double scale = 1;
            if (easeSeconds > 0 && wanted > 0) {
                // How much of the power it has now already goes the new way: none when it turns around
                double already = Math.max(0, (x * wantedX + y * wantedY) / wanted);
                double allowed = Math.max(already, startPower) + seconds / easeSeconds;
                scale = Math.min(1, allowed / wanted);
            }
            x = wantedX * scale;
            y = wantedY * scale;
        }
    }
}
