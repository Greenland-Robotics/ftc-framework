package com.qualcomm.robotcore.eventloop.opmode;

import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.internal.opmode.OpModeServices;
import org.firstinspires.ftc.robotcore.internal.opmode.TelemetryImpl;

/**
 * Runs an OpMode through the FTC SDK's own start/stop machinery, the same calls the Robot
 * Controller app makes. It lives in the SDK's package because those calls are package-private.
 */
public final class OpModeDriver {
    private final OpMode opMode;

    public OpModeDriver(OpMode opMode, HardwareMap hardwareMap, OpModeServices services) {
        this.opMode = opMode;
        opMode.hardwareMap = hardwareMap;
        opMode.gamepad1 = new Gamepad();
        opMode.gamepad2 = new Gamepad();
        opMode.telemetry = new TelemetryImpl(opMode);
        opMode.internalOpModeServices = services;
    }

    public void init() {
        opMode.internalInit();
    }

    public void start() {
        opMode.internalStart();
    }

    /** Asks it to stop and waits until it has. An OpMode that ignores stop never returns from here. */
    public void stop() {
        opMode.internalStop();
    }

    /** One turn of the app's event loop: hands over the gamepads and sends changed telemetry. */
    public void eventLoop(Gamepad one, Gamepad two) {
        opMode.newGamepadDataAvailable(one, two);
        opMode.internalOnEventLoopIteration();
    }

    /** What the OpMode crashed with, or null. */
    public Throwable crash() {
        return opMode.exception != null ? opMode.exception : opMode.noClassDefFoundError;
    }

    public boolean isFinished() {
        return opMode.opModeThreadFinished;
    }

    public Gamepad gamepad(int number) {
        return number == 1 ? opMode.gamepad1 : opMode.gamepad2;
    }
}
