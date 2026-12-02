package sdk.hardware;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import sdk.FakeMotor;

class MotorPairTest {
    private final FakeMotor withEncoder = new FakeMotor(1000);
    private final FakeMotor other = new FakeMotor(1000);
    private final MotorPair pair = new MotorPair(withEncoder, other);

    @Test
    void bothMotorsGetTheSamePower() {
        pair.setPower(0.6);
        assertEquals(0.6, withEncoder.power);
        assertEquals(0.6, other.power);
    }

    @Test
    void readsTheFirstMotorsEncoder() {
        withEncoder.position = 120;
        withEncoder.velocity = 300;
        other.position = 999;
        other.velocity = 999;
        assertEquals(120, pair.position());
        assertEquals(300, pair.velocity());
    }

    @Test
    void resetZeroesTheEncoderItReads() {
        withEncoder.position = 120;
        pair.resetPosition();
        assertEquals(0, pair.position());
    }

    @Test
    void needsBothMotors() {
        assertThrows(NullPointerException.class, () -> new MotorPair(null, other));
        assertThrows(NullPointerException.class, () -> new MotorPair(withEncoder, null));
    }
}
