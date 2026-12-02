package robot.control;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Servo;

/**
 * Finds the positions to put in Robot.java for each servo (a claw's open and closed, a gate's,
 * a wrist's), by moving one servo at a time with gamepad 1 and reading its position.
 *
 * <p>Pick a servo with dpad up/down, press start (▶), then nudge it with dpad left/right (0.01)
 * and the bumpers (0.1). Nothing moves until you nudge it, and only the picked servo moves. The
 * first nudge moves it to 0.5, the middle of its travel.
 *
 * <p>It doesn't build {@code Robot}, so it runs even while some other device in the configuration
 * is wrong or Robot.java doesn't have the servo yet.
 */
@TeleOp(name = "Servo test", group = "Tuning")
public class ServoTest extends LinearOpMode {
    private static final double SMALL_STEP = 0.01;
    private static final double BIG_STEP = 0.1;

    /** Where each servo was last sent; servos not in here haven't been moved. */
    private final Map<String, Double> positions = new HashMap<>();
    private boolean lastUp, lastDown, lastLeft, lastRight, lastLeftBumper, lastRightBumper;

    @Override
    public void runOpMode() {
        List<String> names = new ArrayList<>(hardwareMap.getAllNames(Servo.class));
        int selected = 0;

        while (opModeInInit() || opModeIsActive()) {
            if (names.isEmpty()) {
                telemetry.addLine("No servos in the robot configuration.");
                telemetry.update();
                continue;
            }

            if (pressed(gamepad1.dpad_up, lastUp)) selected = (selected + names.size() - 1) % names.size();
            if (pressed(gamepad1.dpad_down, lastDown)) selected = (selected + 1) % names.size();
            String name = names.get(selected);

            double step = 0;
            if (pressed(gamepad1.dpad_left, lastLeft)) step -= SMALL_STEP;
            if (pressed(gamepad1.dpad_right, lastRight)) step += SMALL_STEP;
            if (pressed(gamepad1.left_bumper, lastLeftBumper)) step -= BIG_STEP;
            if (pressed(gamepad1.right_bumper, lastRightBumper)) step += BIG_STEP;
            lastUp = gamepad1.dpad_up;
            lastDown = gamepad1.dpad_down;
            lastLeft = gamepad1.dpad_left;
            lastRight = gamepad1.dpad_right;
            lastLeftBumper = gamepad1.left_bumper;
            lastRightBumper = gamepad1.right_bumper;

            // Nothing moves before start
            if (step != 0 && opModeIsActive()) {
                Double last = positions.get(name);
                double position = last == null ? 0.5 : last + step;
                position = Math.max(0, Math.min(1, Math.round(position * 100) / 100.0));
                positions.put(name, position);
                hardwareMap.get(Servo.class, name).setPosition(position);
            }

            telemetry.addLine("Dpad ▲▼ pick a servo. After ▶: dpad ◀▶ ±0.01, bumpers ±0.1.");
            telemetry.addLine("The first nudge moves it to 0.5.");
            telemetry.addLine("");
            for (int i = 0; i < names.size(); i++) {
                Double position = positions.get(names.get(i));
                telemetry.addLine((i == selected ? "> " : "  ") + names.get(i) + "   "
                        + (position == null ? "(not moved)" : String.format("%.2f", position)));
            }
            if (!opModeIsActive()) {
                telemetry.addLine("");
                telemetry.addLine("Press start (▶) to move servos.");
            }
            telemetry.update();
        }
    }

    private static boolean pressed(boolean now, boolean before) {
        return now && !before;
    }
}
