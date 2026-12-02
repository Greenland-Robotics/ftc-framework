package robot.control;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import behavior.input.Bindings;
import sdk.teleop.DriveControls;

/**
 * Drives robot-centric with gamepad 1 and nothing else, to bring up a new drivetrain: up on the
 * stick is always the robot's own forward, so it works before the odometry heading is trusted.
 * Run it after setting the motor names in {@code Constants.java}, and before Pedro's Tuning.
 *
 * <p>Push the left stick up: all four wheels should turn forward. A wheel turning backward has
 * the wrong direction in {@code Constants.java}; the wrong wheel turning means its name is on the
 * wrong port in the Driver Station's robot configuration.
 */
@TeleOp(name = "Drive test", group = "Tuning")
public class DriveTest extends TeleOpBase {
    @Override
    protected DriveControls driveControls() {
        return new DriveControls(driver).robotCentric();
    }

    @Override
    protected void bindControls(Bindings controls) {}

    @Override
    protected void runLoop() {
        telemetry.addLine("Left stick up: all four wheels should turn forward.");
        telemetry.addLine("Left stick left: the robot slides left. Right stick left: it turns left.");
        telemetry.addLine("A wheel turning backward: flip its direction in Constants.java.");
        telemetry.addLine("The wrong wheel turning: its name is on the wrong port in Configure Robot.");
        telemetry.addData("Pose", robot.drive.pose());
    }
}
