package twin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.xml.parsers.DocumentBuilderFactory;

import com.qualcomm.robotcore.hardware.AnalogInput;
import com.qualcomm.robotcore.hardware.AnalogInputController;
import com.qualcomm.robotcore.hardware.CRServoImplEx;
import com.qualcomm.robotcore.hardware.ColorSensor;
import com.qualcomm.robotcore.hardware.DcMotorImplEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.DigitalChannel;
import com.qualcomm.robotcore.hardware.DistanceSensor;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;
import com.qualcomm.robotcore.hardware.NormalizedColorSensor;
import com.qualcomm.robotcore.hardware.NormalizedRGBA;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.hardware.ServoImplEx;
import com.qualcomm.robotcore.hardware.TouchSensor;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.hardware.configuration.typecontainers.MotorConfigurationType;
import com.qualcomm.robotcore.hardware.configuration.typecontainers.ServoConfigurationType;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.AngularVelocity;
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;
import org.firstinspires.ftc.robotcore.external.navigation.YawPitchRollAngles;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Builds the hardware map from twin/robot.xml, the same robot configuration file the Driver
 * Station makes, so a name that is missing or spelled differently fails at INIT here too.
 */
final class RobotBuilder {
    /** Configured devices the twin can't pretend to be. */
    final List<String> unsupported = new ArrayList<>();
    private final World world;
    private final FakeHub hub;
    private final HardwareMap map;

    RobotBuilder(World world, FakeHub hub, HardwareMap map) {
        this.world = world;
        this.hub = hub;
        this.map = map;
    }

    void build(Path configuration) throws Exception {
        map.voltageSensor.put("Control Hub", FakeHub.fake(VoltageSensor.class,
                (method, args) -> method.getName().equals("getVoltage") ? (Object) MotorSim.BATTERY : FakeHub.zero(method.getReturnType())));
        DocumentBuilderFactory xml = DocumentBuilderFactory.newInstance();
        xml.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        read(xml.newDocumentBuilder().parse(configuration.toFile()).getDocumentElement());

        MotorSim[] wheels = new MotorSim[4];
        String[] places = {"leftFront", "rightFront", "leftBack", "rightBack"};
        for (int i = 0; i < 4; i++) {
            String name = world.settings.text("drive." + places[i], "").split("\\s+")[0];
            wheels[i] = world.motors.get(name);
            if (wheels[i] != null) wheels[i].isDrive = true;
        }
        world.robot = new Body(world.settings, wheels);
        for (MotorSim motor : world.motors.values()) if (!motor.isDrive) addToShaft(motor);
    }

    private void read(Element element) {
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (!(child instanceof Element)) continue;
            Element device = (Element) child;
            String tag = device.getTagName();
            if (tag.endsWith("UsbDevice") || tag.equals("LynxModule") || tag.equals("ServoHub")) read(device);
            else if (device.hasAttribute("name")) add(tag.toLowerCase(Locale.ROOT), device.getAttribute("name"));
        }
    }

    private void add(String type, String name) {
        if (type.contains("continuousrotationservo") || type.contains("crservo")) addServo(name, true);
        else if (type.contains("servo")) addServo(name, false);
        else if (type.contains("motor")) addMotor(name);
        else if (type.contains("pinpoint")) {
            world.pinpoint = new Pinpoint(world.settings, hub);
            map.put(name, world.pinpoint.driver());
        } else if (type.contains("imu")) addImu(name);
        else if (type.contains("touch")) addSensor(name, SensorSim.Kind.TOUCH);
        else if (type.contains("color")) addSensor(name, SensorSim.Kind.COLOR);
        else if (type.contains("range") || type.contains("distance")) addSensor(name, SensorSim.Kind.DISTANCE);
        else if (type.contains("digital")) addSensor(name, SensorSim.Kind.DIGITAL);
        else if (type.contains("analog")) addSensor(name, SensorSim.Kind.ANALOG);
        else unsupported.add(name);
    }

    private void addMotor(String name) {
        Settings settings = world.settings;
        String key = "motor." + name;
        boolean reversed = settings.says(key, "reversed");
        double rpm = settings.number(key, "rpm", 312);
        double ticks = settings.number(key, "ticks", 537.7);
        for (String place : new String[] {"leftFront", "rightFront", "leftBack", "rightBack"}) {
            String drive = "drive." + place;
            if (!settings.text(drive, "").split("\\s+")[0].equals(name)) continue;
            reversed = settings.says(drive, "reversed");
            rpm = settings.number("drive.rpm", 312);
            ticks = settings.number("drive.ticks", 537.7);
        }
        MotorSim motor = new MotorSim(name, rpm, ticks, reversed);
        world.motors.put(name, motor);
        MotorConfigurationType type = new MotorConfigurationType();
        type.setMaxRPM(rpm);
        type.setTicksPerRev(ticks);
        type.setAchieveableMaxRPMFraction(0.85);
        map.dcMotor.put(name, new DcMotorImplEx(hub.motorPorts, hub.plugIn(motor), DcMotorSimple.Direction.FORWARD, type));
    }

    private void addToShaft(MotorSim motor) {
        String key = "motor." + motor.name;
        String shared = world.settings.word(key, "shaft", "");
        if (!shared.isEmpty()) {
            for (Shaft shaft : world.shafts) {
                if (world.settings.word("motor." + shaft.motors.get(0).name, "shaft", "").equals(shared)) {
                    shaft.motors.add(motor);
                    return;
                }
            }
        }
        Shaft shaft = new Shaft();
        shaft.motors.add(motor);
        shaft.spinUp = world.settings.number(key, "spinup", 0.15);
        shaft.gravity = world.settings.number(key, "gravity", 0);
        shaft.friction = world.settings.number(key, "friction", 0.03);
        shaft.min = world.settings.number(key, "min", Double.NEGATIVE_INFINITY);
        shaft.max = world.settings.number(key, "max", Double.POSITIVE_INFINITY);
        world.shafts.add(shaft);
    }

    private void addServo(String name, boolean continuous) {
        String key = "servo." + name;
        ServoSim servo = new ServoSim(name, continuous, world.settings.number(key, "travel", 0.75),
                world.settings.number(key, "start", 0.5));
        world.servos.put(name, servo);
        int port = hub.plugIn(servo);
        if (continuous) {
            map.crservo.put(name, new CRServoImplEx(hub.servoPorts, port, new ServoConfigurationType()));
        } else {
            map.servo.put(name, new ServoImplEx(hub.servoPorts, port, Servo.Direction.FORWARD, new ServoConfigurationType()));
        }
    }

    private void addSensor(String name, SensorSim.Kind kind) {
        SensorSim sensor = new SensorSim(name, kind);
        world.sensors.put(name, sensor);
        FakeHub.Call call = (method, args) -> {
            switch (method.getName()) {
                case "isPressed": return sensor.value > 0;
                case "getValue": return sensor.value;
                case "getState": return sensor.value <= 0;        // Beam breaks and switches read low when tripped
                case "getMode": return DigitalChannel.Mode.INPUT;
                case "getDistance":
                    hub.i2c(2);
                    return ((DistanceUnit) args[0]).fromCm(sensor.value);
                case "getGain": return 1f;
                case "getNormalizedColors":
                    hub.i2c(8);
                    NormalizedRGBA seen = new NormalizedRGBA();
                    seen.red = sensor.rgb()[0];
                    seen.green = sensor.rgb()[1];
                    seen.blue = sensor.rgb()[2];
                    seen.alpha = Math.max(seen.red, Math.max(seen.green, seen.blue));
                    return seen;
                case "red": return Math.round(sensor.rgb()[0] * 1000);
                case "green": return Math.round(sensor.rgb()[1] * 1000);
                case "blue": return Math.round(sensor.rgb()[2] * 1000);
                default: return FakeHub.zero(method.getReturnType());
            }
        };
        switch (kind) {
            case TOUCH: map.put(name, FakeHub.fake(TouchSensor.class, call)); break;
            case DIGITAL: map.put(name, FakeHub.fake(DigitalChannel.class, call)); break;
            case DISTANCE: map.put(name, FakeHub.fake(DistanceSensor.class, call)); break;
            case ANALOG:
                map.put(name, new AnalogInput(FakeHub.fake(AnalogInputController.class, (method, args) ->
                        method.getName().equals("getAnalogInputVoltage") ? (Object) sensor.value
                                : method.getName().equals("getMaxAnalogInputVoltage") ? (Object) 3.3
                                : FakeHub.zero(method.getReturnType())), 0));
                break;
            default: map.put(name, FakeHub.fake(NormalizedColorSensor.class, call, ColorSensor.class, DistanceSensor.class));
        }
    }

    private void addImu(String name) {
        double[] zero = {Double.NaN};
        map.put(name, FakeHub.fake(IMU.class, (method, args) -> {
            hub.i2c(8);
            synchronized (world) {
                double heading = world.robot.heading;
                if (Double.isNaN(zero[0])) zero[0] = heading;   // Yaw is 0 where the robot was switched on
                switch (method.getName()) {
                    case "initialize": return true;
                    case "resetYaw":
                        zero[0] = heading;
                        return null;
                    case "getRobotYawPitchRollAngles":
                        return new YawPitchRollAngles(AngleUnit.RADIANS, AngleUnit.normalizeRadians(heading - zero[0]), 0, 0, System.nanoTime());
                    case "getRobotAngularVelocity":
                        AngleUnit unit = (AngleUnit) args[0];
                        return new AngularVelocity(unit, 0, 0, (float) unit.fromRadians(world.robot.omega), System.nanoTime());
                    default:
                        throw new UnsupportedOperationException("The digital twin's IMU has no " + method.getName()
                                + "(); use getRobotYawPitchRollAngles()");
                }
            }
        }));
    }
}
