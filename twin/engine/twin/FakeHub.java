package twin;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorControllerEx;
import com.qualcomm.robotcore.hardware.HardwareDevice;
import com.qualcomm.robotcore.hardware.PIDCoefficients;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.hardware.PwmControl;
import com.qualcomm.robotcore.hardware.ServoControllerEx;
import com.qualcomm.robotcore.hardware.configuration.typecontainers.MotorConfigurationType;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

/**
 * Stands in for the Control Hub's motor and servo ports. The FTC SDK's own motor and servo
 * classes run on top of it, so setDirection, run modes and brake behave like on the robot. Talking
 * to a real hub takes a few milliseconds each time; so does this, or loops would be unrealistically fast.
 */
final class FakeHub {
    private static final double COMMAND_MS = 2;
    private static final double I2C_MS = 3;

    private final World world;
    private final List<MotorSim> motors = new ArrayList<>();
    private final List<MotorConfigurationType> types = new ArrayList<>();
    private final List<PIDFCoefficients[]> gains = new ArrayList<>();
    private final List<ServoSim> servos = new ArrayList<>();
    private final BitSet alreadyRead = new BitSet();
    /** While the twin itself sets things up, nothing should take time. */
    volatile boolean instant = true;

    final DcMotorControllerEx motorPorts = fake(DcMotorControllerEx.class, this::motorCall);
    final ServoControllerEx servoPorts = fake(ServoControllerEx.class, this::servoCall);

    interface Call {
        Object run(Method method, Object[] args);
    }

    FakeHub(World world) {
        this.world = world;
    }

    int plugIn(MotorSim motor) {
        motors.add(motor);
        types.add(null);
        gains.add(new PIDFCoefficients[] {new PIDFCoefficients(10, 3, 0, 0), new PIDFCoefficients(10, 0.05, 0, 0)});
        return motors.size() - 1;
    }

    int plugIn(ServoSim servo) {
        servos.add(servo);
        return servos.size() - 1;
    }

    // ---- Time ----

    private void pause(double millis) {
        if (instant) return;
        long until = System.nanoTime() + (long) (millis * 1e6);
        long left;
        while ((left = until - System.nanoTime()) > 0) {
            // parkNanos, not sleep: a real command isn't cut short when the OpMode is told to stop
            if (Thread.currentThread().isInterrupted()) return;
            java.util.concurrent.locks.LockSupport.parkNanos(left);
        }
    }

    void i2c(int bytes) {
        pause(I2C_MS + bytes * 0.025);
    }

    /** Encoders come in one bulk read per loop, until one is read again (Hardware turns this on). */
    private synchronized void bulkRead(int what) {
        if (alreadyRead.isEmpty() || alreadyRead.get(what)) {
            alreadyRead.clear();
            pause(COMMAND_MS);
        }
        alreadyRead.set(what);
    }

    // ---- Motors ----

    private Object motorCall(Method method, Object[] args) {
        int port = (Integer) args[0];
        MotorSim motor = motors.get(port);
        boolean angular = args.length > 1 && args[args.length - 1] instanceof AngleUnit;
        switch (method.getName()) {
            case "setMotorType":
                types.set(port, (MotorConfigurationType) args[1]);
                return null;
            case "getMotorType":
                return types.get(port);
            case "setMotorMode":
                if (motor.mode == args[1]) return null;
                pause(COMMAND_MS);
                synchronized (world) {
                    motor.mode = (DcMotor.RunMode) args[1];
                    motor.targetVelocity = Double.NaN;
                    if (motor.mode == DcMotor.RunMode.STOP_AND_RESET_ENCODER) {
                        motor.zero = motor.ticks;
                        motor.power = 0;
                    }
                }
                return null;
            case "getMotorMode":
                return motor.mode;
            case "setMotorPower":
                pause(COMMAND_MS);
                synchronized (world) {
                    motor.power = (Double) args[1];
                    motor.targetVelocity = Double.NaN;
                }
                return null;
            case "getMotorPower":
                return motor.power;
            case "setMotorVelocity":
                pause(COMMAND_MS);
                synchronized (world) {
                    double speed = (Double) args[1];
                    if (angular) speed = ((AngleUnit) args[2]).toDegrees(speed) / 360 * motor.ticksPerTurn;
                    if (motor.mode != DcMotor.RunMode.RUN_TO_POSITION) motor.mode = DcMotor.RunMode.RUN_USING_ENCODER;
                    motor.targetVelocity = speed;
                    motor.power = speed == 0 ? 0 : Math.copySign(1, speed);
                }
                return null;
            case "getMotorVelocity":
                bulkRead(port * 4);
                synchronized (world) {
                    // The hub reports speeds in steps of 20 ticks per second
                    double speed = Math.round(motor.ticksPerSecond() / 20) * 20;
                    return angular ? ((AngleUnit) args[1]).fromDegrees(speed / motor.ticksPerTurn * 360) : (Object) speed;
                }
            case "getMotorCurrentPosition":
                bulkRead(port * 4 + 1);
                synchronized (world) {
                    return (int) Math.round(motor.ticks - motor.zero);
                }
            case "isBusy":
                bulkRead(port * 4 + 2);
                synchronized (world) {
                    return motor.mode == DcMotor.RunMode.RUN_TO_POSITION
                            && Math.abs(motor.targetPosition - (motor.ticks - motor.zero)) > motor.tolerance;
                }
            case "setMotorTargetPosition":
                synchronized (world) {
                    motor.targetPosition = (Integer) args[1];
                    if (args.length > 2) motor.tolerance = (Integer) args[2];
                }
                return null;
            case "getMotorTargetPosition":
                return motor.targetPosition;
            case "setMotorZeroPowerBehavior":
                synchronized (world) {
                    motor.brake = args[1] == DcMotor.ZeroPowerBehavior.BRAKE;
                }
                return null;
            case "getMotorZeroPowerBehavior":
                return motor.brake ? DcMotor.ZeroPowerBehavior.BRAKE : DcMotor.ZeroPowerBehavior.FLOAT;
            case "getMotorPowerFloat":
                return motor.coasting();
            case "isMotorEnabled":
                return true;
            case "getMotorCurrent":
                pause(COMMAND_MS);
                synchronized (world) {
                    return 0.3 + 8.9 * Math.abs(motor.drive() - motor.rpm / motor.freeRpm);   // 9.2 A stalled
                }
            case "setPIDFCoefficients":
                gains.get(port)[args[1] == DcMotor.RunMode.RUN_TO_POSITION ? 1 : 0] = (PIDFCoefficients) args[2];
                return null;
            case "getPIDFCoefficients":
                return gains.get(port)[args[1] == DcMotor.RunMode.RUN_TO_POSITION ? 1 : 0];
            case "getPIDCoefficients":
                PIDFCoefficients g = gains.get(port)[args[1] == DcMotor.RunMode.RUN_TO_POSITION ? 1 : 0];
                return new PIDCoefficients(g.p, g.i, g.d);
            case "resetDeviceConfigurationForOpMode":
                synchronized (world) {
                    motor.mode = DcMotor.RunMode.RUN_WITHOUT_ENCODER;
                    motor.targetVelocity = Double.NaN;
                    motor.power = 0;
                    motor.brake = true;
                }
                return null;
            default:
                return zero(method.getReturnType());
        }
    }

    // ---- Servos ----

    private Object servoCall(Method method, Object[] args) {
        if (args == null || args.length == 0 || !(args[0] instanceof Integer)) return zero(method.getReturnType());
        ServoSim servo = servos.get((Integer) args[0]);
        switch (method.getName()) {
            case "setServoPosition":
                // The SDK doesn't send a position the servo already has
                if (!Double.isNaN(servo.target) && servo.target == (Double) args[1] && servo.enabled) return null;
                pause(COMMAND_MS);
                synchronized (world) {
                    servo.target = (Double) args[1];
                    servo.enabled = true;
                }
                return null;
            case "getServoPosition":
                return servo.target;
            case "setServoPwmEnable":
                servo.enabled = true;
                return null;
            case "setServoPwmDisable":
                servo.enabled = false;
                return null;
            case "isServoPwmEnabled":
                return servo.enabled;
            case "getServoPwmRange":
                return PwmControl.PwmRange.defaultRange;
            default:
                return zero(method.getReturnType());
        }
    }

    // ---- Fakes ----

    static <T> T fake(Class<T> type, Call call, Class<?>... more) {
        Class<?>[] types = new Class<?>[more.length + 1];
        types[0] = type;
        System.arraycopy(more, 0, types, 1, more.length);
        return type.cast(Proxy.newProxyInstance(FakeHub.class.getClassLoader(), types, (proxy, method, args) -> {
            Object answer = common(proxy, method, args);
            if (answer != method) return answer;
            return call.run(method, args == null ? new Object[0] : args);
        }));
    }

    /** Answers calls every device has; returns {@code method} itself for the others. */
    private static Object common(Object proxy, Method method, Object[] args) {
        boolean plain = args == null || args.length == 0;
        switch (method.getName()) {
            case "hashCode": return System.identityHashCode(proxy);
            case "equals": return proxy == args[0];
            case "toString": return "digital twin device";
            case "getManufacturer": return HardwareDevice.Manufacturer.Other;
            case "getDeviceName": return "Digital twin";
            case "getConnectionInfo": return "digital twin";
            case "getVersion": return 1;
            case "close": return null;
            case "resetDeviceConfigurationForOpMode":
                return plain ? null : method;
            default: return method;
        }
    }

    /** A device call that does nothing. */
    static Object nothing(Object proxy, Method method, Object[] args) {
        Object answer = common(proxy, method, args);
        return answer != method ? answer : zero(method.getReturnType());
    }

    static Object zero(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        if (type == float.class) return 0f;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        return null;
    }
}
