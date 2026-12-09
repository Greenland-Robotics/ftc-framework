package robot.opmode;

import com.pedropathing.geometry.Pose;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import behavior.input.Bindings;
import robot.control.TeleOpBase;
import sdk.teleop.DriveControls;

/**
 * Drives any robot with the four drive motors and odometry set up in {@code Constants.java}. Use it
 * as it is, then add your own buttons in {@code bindControls}.
 *
 * <p>Driver (gamepad 1): left stick drives, right stick turns, hold the right bumper for slow. Up on
 * the stick goes the way the robot faces. Operator (gamepad 2): nothing yet.
 */
///@author Greenland Robotics
@TeleOp(name = "Generic TeleOp")
public class GenericTeleOp extends TeleOpBase {
    /** How gentle small stick movements are: 1 is touchy, 2 is gentle, 3 is very gentle. */
    private static final double STICK_CURVE = 2;
    /** The power that just gets the robot moving, so a tiny push still does something. */
    private static final double START_POWER = 0.06;
    /** Seconds to get to full power after a sudden full stick. 0 is off. */
    private static final double EASE_IN = 0.5;

    @Override
    protected DriveControls driveControls() {
        // Want up on the stick to always be away from the driver? Take out .robotCentric()
        return new DriveControls(driver).robotCentric().stickCurve(STICK_CURVE, START_POWER).easeIn(EASE_IN);
    }

    @Override
    protected void bindControls(Bindings controls) {
        // Add a part in Robot.java first, then give it a button here. For the intake and claw there:
        // controls.whileHeld(operator.rightBumper(), robot.intake.run());
        // controls.whileHeld(operator.leftBumper(), robot.intake.reverse());
        // controls.onPress(operator.a(), robot.claw.toggle(0.2, 0.5));
    }

    @Override
    protected void runLoop() {
        telemetry.addLine("Left stick: drive. Right stick: turn. Hold right bumper: slow.");
        Pose pose = robot.drive.pose();
        telemetry.addData("Position", "x %.0f, y %.0f, facing %.0f degrees",
                pose.getX(), pose.getY(), Math.toDegrees(pose.getHeading()));
    }
}
