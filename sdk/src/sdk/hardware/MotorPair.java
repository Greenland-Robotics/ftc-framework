package sdk.hardware;

import java.util.Objects;

/**
 * Two motors driving one mechanism together, as one {@link Motor}: a flywheel, lift or arm with a
 * motor on each side. Both get the same power; position and speed come from the first one's
 * encoder, so plug the encoder cable into that one.
 * <pre>
 * shooter = register(new Flywheel(new MotorPair(
 *         hw.motor("shooterLeft").coast(),
 *         hw.motor("shooterRight").coast().reversed()), 28).maxRpm(6000));
 * </pre>
 * Set the directions ({@code .reversed()}) so both push the same way: if they fight, the
 * mechanism barely moves and the motors get hot.
 */
public class MotorPair implements Motor {
    private final Motor withEncoder;
    private final Motor other;

    /** {@code withEncoder} is the motor whose encoder is read. */
    public MotorPair(Motor withEncoder, Motor other) {
        this.withEncoder = Objects.requireNonNull(withEncoder, "withEncoder");
        this.other = Objects.requireNonNull(other, "other");
    }

    @Override
    public void setPower(double power) {
        withEncoder.setPower(power);
        other.setPower(power);
    }

    @Override
    public double position() {
        return withEncoder.position();
    }

    @Override
    public double velocity() {
        return withEncoder.velocity();
    }

    @Override
    public void resetPosition() {
        withEncoder.resetPosition();
    }
}
