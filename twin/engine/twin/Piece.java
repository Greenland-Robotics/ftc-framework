package twin;

/** A game piece: a ball (or anything round enough) rolling on the floor or flying. Inches and seconds. */
public final class Piece {
    public final String kind;
    public final String color;
    public final double radius;
    public double x;
    public double y;
    /** Height of its bottom above the floor. */
    public double z;
    public double vx;
    public double vy;
    public double vz;

    public Piece(String kind, String color, double radius, double x, double y) {
        this.kind = kind;
        this.color = color;
        this.radius = radius;
        this.x = x;
        this.y = y;
    }

    public boolean isFlying() {
        return z > 0 || vz > 0;
    }
}
