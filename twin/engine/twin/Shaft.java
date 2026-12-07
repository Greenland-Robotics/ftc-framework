package twin;

import java.util.ArrayList;
import java.util.List;

/**
 * A mechanism turned by one or more motors (two motors on one flywheel share a shaft: if the code
 * makes them push against each other, it barely turns, like on the robot).
 */
final class Shaft {
    final List<MotorSim> motors = new ArrayList<>();
    double spinUp = 0.15;                              // Seconds to get most of the way to a new speed
    double gravity;                                    // The power it takes to hold it up
    double friction = 0.03;                            // Below this power it doesn't move
    double min = Double.NEGATIVE_INFINITY;             // Hard stops, in encoder ticks
    double max = Double.POSITIVE_INFINITY;
    double rpm;
    double ticks;

    void step(double dt) {
        double push = 0;
        boolean coasting = true;
        for (MotorSim motor : motors) {
            push += motor.power() / motors.size();
            coasting &= motor.coasting();
        }
        MotorSim first = motors.get(0);
        push = push * MotorSim.BATTERY / 12 - gravity;
        double drive;
        if (Math.abs(rpm) < 0.5 && Math.abs(push) <= friction) drive = 0;
        else drive = push - friction * Math.signum(rpm != 0 ? rpm : push);
        double lag = coasting ? spinUp * 6 : spinUp;
        rpm += (drive * first.freeRpm - rpm) * Math.min(1, dt / lag);
        if (Math.abs(rpm) < 0.5 && Math.abs(push) <= friction) rpm = 0;
        ticks += rpm / 60 * first.ticksPerTurn * dt;
        if (ticks < min) {
            ticks = min;
            rpm = Math.max(0, rpm);
        } else if (ticks > max) {
            ticks = max;
            rpm = Math.min(0, rpm);
        }
        for (MotorSim motor : motors) {
            motor.rpm = rpm * motor.mounting;
            motor.ticks = ticks / first.ticksPerTurn * motor.ticksPerTurn * motor.mounting;
        }
    }
}
