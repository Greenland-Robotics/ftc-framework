package twin;

import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.I2cDeviceSynchSimple;

/**
 * A goBILDA Pinpoint odometry computer. The FTC SDK's own driver runs unchanged and talks to this
 * over a pretend I2C bus, so the offsets, encoder directions and pod type in Constants.java count:
 * get one wrong and the robot thinks it is somewhere else, like the real one.
 */
final class Pinpoint {
    private static final double MM = 25.4;

    // How the pods are really mounted (twin/robot.properties)
    private final double forwardPodY;
    private final double strafePodX;
    private final double forwardSign;
    private final double strafeSign;
    private final double podTicksPerMm;
    private final FakeHub hub;

    // What the code told the Pinpoint
    private double setForwardPodY;
    private double setStrafePodX;
    private double ticksPerMm = 13.262912;
    private double xDirection = 1;
    private double yDirection = 1;
    private float yawScalar = 1;

    // What the Pinpoint works out
    private double x;         // mm
    private double y;
    private double heading;   // radians
    private double vx;
    private double vy;
    private double omega;
    private double xTicks;
    private double yTicks;
    private double calibrating;
    private int poseWrites;
    // Whether the code was told where on the field the robot is (by an Auto, say), or just counts from (0, 0)
    private boolean told;
    private double[] beforeWrite = {0, 0};
    private double[] atInit = {0, 0};
    private boolean toldAtInit;

    Pinpoint(Settings settings, FakeHub hub) {
        this.hub = hub;
        forwardPodY = settings.number("pinpoint.forwardPodY", -5) * MM;
        strafePodX = settings.number("pinpoint.strafePodX", 0.5) * MM;
        forwardSign = settings.says("pinpoint.forwardPod", "reversed") ? -1 : 1;
        strafeSign = settings.says("pinpoint.strafePod", "reversed") ? -1 : 1;
        podTicksPerMm = settings.text("pinpoint.pods", "4-bar").equals("swingarm") ? 13.262912 : 19.894367;
    }

    GoBildaPinpointDriver driver() {
        I2cDeviceSynchSimple bus = (I2cDeviceSynchSimple) Proxy.newProxyInstance(Pinpoint.class.getClassLoader(),
                new Class<?>[] {I2cDeviceSynchSimple.class}, (proxy, method, args) -> {
                    if (method.getName().equals("read") && args.length == 2) return read((Integer) args[0], (Integer) args[1]);
                    if (method.getName().equals("write") && args.length >= 2) {
                        write((Integer) args[0], (byte[]) args[1]);
                        return null;
                    }
                    return FakeHub.nothing(proxy, method, args);
                });
        return new GoBildaPinpointDriver(bus, true) {
            @Override
            protected synchronized boolean doInitialize() {
                return true;   // The real one sets the I2C bus speed here
            }
        };
    }

    /** The robot moved this much, in its own frame: inches ahead, inches left, radians. */
    synchronized void moved(double ahead, double left, double turn, double dt) {
        double forwardPod = (ahead * MM - forwardPodY * turn) * forwardSign * podTicksPerMm;
        double strafePod = (left * MM + strafePodX * turn) * strafeSign * podTicksPerMm;
        xTicks += forwardPod * xDirection;
        yTicks += strafePod * yDirection;
        if (calibrating > 0) {
            calibrating -= dt;       // Moving now gives a wrong answer on the real one, too
            return;
        }
        double seenTurn = turn * yawScalar;
        double seenAhead = forwardPod * xDirection / ticksPerMm + setForwardPodY * seenTurn;
        double seenLeft = strafePod * yDirection / ticksPerMm - setStrafePodX * seenTurn;
        double middle = heading + seenTurn / 2;
        double dx = seenAhead * Math.cos(middle) - seenLeft * Math.sin(middle);
        double dy = seenAhead * Math.sin(middle) + seenLeft * Math.cos(middle);
        x += dx;
        y += dy;
        heading += seenTurn;
        double blend = Math.min(1, dt * 100);
        vx += (dx / dt - vx) * blend;
        vy += (dy / dt - vy) * blend;
        omega += (seenTurn / dt - omega) * blend;
    }

    /** Where the code thinks the robot is: inches and radians. */
    synchronized double[] pose() {
        return new double[] {x / MM, y / MM, heading};
    }

    /** The robot was just switched on. */
    synchronized void switchOn() {
        x = y = heading = xTicks = yTicks = vx = vy = omega = 0;
        told = false;
    }

    /** Someone picked the robot up and turned it: the gyro feels that, but the pods don't roll. */
    synchronized void carried(double turn) {
        heading += Math.atan2(Math.sin(turn), Math.cos(turn)) * yawScalar;
    }

    /** An OpMode is about to start. Its code sets (0, 0) first, and then maybe where the last one ended. */
    synchronized void init() {
        atInit = new double[] {x, y};
        toldAtInit = told;
    }

    /** What the last app knew, after a reload. */
    synchronized void resume(double xInches, double yInches, double heading, boolean told) {
        x = xInches * MM;
        y = yInches * MM;
        this.heading = heading;
        this.told = told;
    }

    synchronized boolean told() {
        return told;
    }

    private boolean isNear(double[] place) {
        return Math.hypot(x - place[0], y - place[1]) < MM;
    }

    /** Goes up every time the code tells the Pinpoint where the robot is. */
    synchronized int poseWrites() {
        return poseWrites;
    }

    private byte[] read(int register, int length) {
        hub.i2c(length);
        synchronized (this) {
            ByteBuffer out = ByteBuffer.allocate(Math.max(length, 40)).order(ByteOrder.LITTLE_ENDIAN);
            if (register == 18) {          // Bulk read: registers 3, 5..13
                for (int r : new int[] {3, 5, 6, 7, 8, 9, 10, 11, 12, 13}) put(out, r);
            } else {
                put(out, register);
            }
            return java.util.Arrays.copyOf(out.array(), length);
        }
    }

    private void put(ByteBuffer out, int register) {
        switch (register) {
            case 1: out.putInt(1); break;                              // Device id
            case 2: out.putInt(2); break;                              // Version
            case 3: out.putInt(calibrating > 0 ? 2 : 1); break;        // Status: calibrating, ready
            case 5: out.putInt(700); break;                            // Its own loop time, µs
            case 6: out.putInt((int) xTicks); break;
            case 7: out.putInt((int) yTicks); break;
            case 8: out.putFloat((float) x); break;
            case 9: out.putFloat((float) y); break;
            case 10: out.putFloat((float) heading); break;
            case 11: out.putFloat((float) vx); break;
            case 12: out.putFloat((float) vy); break;
            case 13: out.putFloat((float) omega); break;
            case 14: out.putFloat((float) ticksPerMm); break;
            case 15: out.putFloat((float) setForwardPodY); break;
            case 16: out.putFloat((float) setStrafePodX); break;
            case 17: out.putFloat(yawScalar); break;
            default: out.putInt(0);
        }
    }

    private void write(int register, byte[] data) {
        hub.i2c(data.length);
        synchronized (this) {
            ByteBuffer in = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            switch (register) {
                case 4:
                    int control = in.getInt();
                    if ((control & 1) != 0) calibrating = 0.25;
                    if ((control & 2) != 0) {
                        calibrating = 0.25;
                        x = y = heading = xTicks = yTicks = 0;
                    }
                    if ((control & 4) != 0) yDirection = -1;
                    if ((control & 8) != 0) yDirection = 1;
                    if ((control & 16) != 0) xDirection = -1;
                    if ((control & 32) != 0) xDirection = 1;
                    break;
                case 8:
                    beforeWrite = new double[] {x, y};
                    x = in.getFloat();
                    break;
                case 9: y = in.getFloat(); break;
                case 10:
                    heading = in.getFloat();
                    poseWrites++;
                    if (isNear(beforeWrite)) break;         // Only the heading changed
                    told = isNear(atInit) ? toldAtInit : x != 0 || y != 0;
                    break;
                case 14: ticksPerMm = in.getFloat(); break;
                case 15: setForwardPodY = in.getFloat(); break;
                case 16: setStrafePodX = in.getFloat(); break;
                case 17: yawScalar = in.getFloat(); break;
                default: break;
            }
        }
    }
}
