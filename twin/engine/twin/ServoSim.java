package twin;

/** One servo: where the code sent it, and where its arm really is (it takes time to get there). */
public final class ServoSim {
    final String name;
    final boolean continuous;
    /** Seconds to go from 0 to 1. */
    final double travelTime;
    double target = Double.NaN;       // NaN until the code moves it: a real servo is limp until then
    double position;
    boolean enabled = true;

    ServoSim(String name, boolean continuous, double travelTime, double startsAt) {
        this.name = name;
        this.continuous = continuous;
        this.travelTime = Math.max(0.01, travelTime);
        this.position = startsAt;
    }

    void step(double dt) {
        if (continuous || !enabled || Double.isNaN(target)) return;
        double most = dt / travelTime;
        position += MotorSim.clamp(target - position, -most, most);
    }

    public String name() {
        return name;
    }

    /** Where the arm is now, 0..1. */
    public double position() {
        return position;
    }

    /** Continuous rotation servos: how hard it turns, -1..1. */
    public double power() {
        return continuous && enabled && !Double.isNaN(target) ? target * 2 - 1 : 0;
    }
}
