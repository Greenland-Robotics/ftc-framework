package twin;

/** A solid box on the field that robots and pieces can't go through, centered on (x, y), in inches. */
public final class Obstacle {
    public final double x;
    public final double y;
    public final double width;
    public final double height;

    public Obstacle(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }
}
