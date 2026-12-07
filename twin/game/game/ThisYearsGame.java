package game;

import twin.Drawing;
import twin.Game;
import twin.Piece;
import twin.World;

/**
 * This season's game, for the digital twin. Right now it is an empty practice field with a few
 * balls to push around and one parking zone, to show how it works.
 *
 * <p>To set up the real game, open Claude Code in this repository and type {@code /new-game}. It
 * reads the published game manual (or asks you to explain the game) and writes this file. To do it
 * by hand, see twin/README.md.
 */
public class ThisYearsGame implements Game {
    @Override
    public String name() {
        return "Practice field";
    }

    /** Delete this method once the real game is in. */
    @Override
    public boolean isSetUp() {
        return false;
    }

    @Override
    public void reset(World world) {
        // Red starts against the left wall, blue against the right one, both facing the middle
        boolean red = world.alliance().equals("red");
        world.placeRobot(red ? 9 : 135, 72, red ? 0 : 180);
        for (int i = 0; i < 5; i++) {
            world.pieces.add(new Piece("ball", "#f2b705", 1.5, 72, 36 + 18 * i));
        }
    }

    @Override
    public void step(World world, double dt) {
        boolean parked = Math.hypot(world.robot().x() - 120, world.robot().y() - 120) < 12;
        world.score.put("Parked", parked ? 5 : 0);
    }

    @Override
    public void draw(World world, Drawing drawing) {
        drawing.box(120, 120, 24, 24, "rgba(80,200,120,0.25)", "#50c878");
        drawing.text(120, 120, "Park here", 4, "#50c878");
    }
}
