package twin;

/**
 * One sensor. The game can set what it sees ({@code world.sensor("beam").see(1)}); otherwise the
 * page has a control for it, so you can test what your code does.
 */
public final class SensorSim {
    enum Kind { TOUCH, DIGITAL, DISTANCE, COLOR, ANALOG }

    final String name;
    final Kind kind;
    double value;
    String color = "none";

    SensorSim(String name, Kind kind) {
        this.name = name;
        this.kind = kind;
        this.value = kind == Kind.DISTANCE || kind == Kind.COLOR ? 50 : 0;
    }

    /** Touch and digital: 1 is pressed / blocked. Distance and color: centimeters. Analog: volts. */
    public void see(double value) {
        this.value = value;
    }

    /** Color sensors: none, red, yellow, green, blue or purple. */
    public void seeColor(String color) {
        this.color = color;
    }

    /** Red, green, blue, 0..1. */
    float[] rgb() {
        switch (color) {
            case "red": return new float[] {0.6f, 0.1f, 0.1f};
            case "yellow": return new float[] {0.6f, 0.5f, 0.1f};
            case "green": return new float[] {0.1f, 0.6f, 0.2f};
            case "blue": return new float[] {0.1f, 0.2f, 0.6f};
            case "purple": return new float[] {0.45f, 0.1f, 0.6f};
            default: return new float[] {0.02f, 0.02f, 0.02f};
        }
    }
}
