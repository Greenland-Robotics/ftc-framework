package twin;

import com.qualcomm.robotcore.hardware.DcMotor;

/**
 * One motor plugged into the pretend hub: what the code told it, and what it is really doing.
 * "Raw" means as the motor itself sees it, before any setDirection(REVERSE) in the code.
 */
public final class MotorSim {
    /** 12.8 V: a battery that isn't fresh off the charger. */
    static final double BATTERY = 12.8;

    final String name;
    final double freeRpm;
    final double ticksPerTurn;
    /** -1 if a raw positive power turns the mechanism (or wheel) backwards, because of how it is mounted. */
    final double mounting;
    boolean isDrive;

    // What the code asked for
    DcMotor.RunMode mode = DcMotor.RunMode.RUN_WITHOUT_ENCODER;
    boolean brake = true;
    double power;
    double targetVelocity = Double.NaN;   // ticks per second, after setVelocity()
    int targetPosition;
    int tolerance = 5;

    // What it is doing
    double rpm;
    double ticks;
    double zero;

    MotorSim(String name, double freeRpm, double ticksPerTurn, boolean reversed) {
        this.name = name;
        this.freeRpm = freeRpm;
        this.ticksPerTurn = ticksPerTurn;
        this.mounting = reversed ? -1 : 1;
    }

    double ticksPerSecond() {
        return rpm / 60 * ticksPerTurn;
    }

    private double maxTicksPerSecond() {
        return freeRpm / 60 * ticksPerTurn * 0.85;   // The SDK only counts on 85% of a motor's top speed
    }

    /**
     * How hard the hub drives it right now, -1..1 (raw). In the encoder modes the hub runs its
     * own speed control; this stands in for the real one's default PIDF.
     */
    double drive() {
        double speed;
        switch (mode) {
            case RUN_USING_ENCODER:
                speed = Double.isNaN(targetVelocity) ? power * maxTicksPerSecond() : targetVelocity;
                break;
            case RUN_TO_POSITION:
                double limit = Math.abs(Double.isNaN(targetVelocity) ? power * maxTicksPerSecond() : targetVelocity);
                speed = clamp((targetPosition - (ticks - zero)) * 10, -limit, limit);
                break;
            case STOP_AND_RESET_ENCODER:
                return 0;
            default:
                return clamp(power, -1, 1);
        }
        if (speed == 0 && power == 0 && mode != DcMotor.RunMode.RUN_TO_POSITION) return 0;
        double full = freeRpm / 60 * ticksPerTurn;
        return clamp(speed / full + 3 * (speed - ticksPerSecond()) / full, -1, 1);
    }

    /** {@link #drive()} the way the mechanism feels it: forward for the mechanism is positive. */
    public double power() {
        return drive() * mounting;
    }

    /** How fast it turns, positive in the mechanism's forward direction. */
    public double rpm() {
        return rpm * mounting;
    }

    public String name() {
        return name;
    }

    /** With no power and not braking, the motor spins freely. */
    boolean coasting() {
        return !brake && drive() == 0;
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
