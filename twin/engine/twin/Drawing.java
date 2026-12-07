package twin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What the game draws on the field, in field inches. Colors are CSS colors. */
public final class Drawing {
    final List<Object> shapes = new ArrayList<>();

    /** A box centered on (x, y). */
    public void box(double x, double y, double width, double height, String fill, String outline) {
        add("box", x, y, width, height, fill, outline);
    }

    public void circle(double x, double y, double radius, String fill, String outline) {
        add("circle", x, y, radius, fill, outline);
    }

    public void line(double x1, double y1, double x2, double y2, String color, double thickness) {
        add("line", x1, y1, x2, y2, color, thickness);
    }

    public void text(double x, double y, String text, double size, String color) {
        add("text", x, y, text, size, color);
    }

    private void add(Object... parts) {
        shapes.add(Arrays.asList(parts));
    }
}
