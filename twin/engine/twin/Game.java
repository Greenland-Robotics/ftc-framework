package twin;

/**
 * One season's game. The twin runs {@code game.ThisYearsGame} (twin/game/game/ThisYearsGame.java):
 * set it up with the new-game skill in Claude Code, or by hand.
 */
public interface Game {
    /** The game's name, shown at the top of the page. */
    String name();

    /** The page's main color and its accent, as CSS colors, to match the game. */
    default String[] colors() {
        return new String[] {"#1f6feb", "#f2b705"};
    }

    /** False shows the "set up this year's game" help. */
    default boolean isSetUp() {
        return true;
    }

    /** Puts the field back to how a match starts: obstacles, pieces, and the robot (world.placeRobot). */
    void reset(World world);

    /** Runs {@code dt} seconds (a few milliseconds) of game rules: picking up, shooting, scoring. */
    void step(World world, double dt);

    /** Draws the field's markings and goals. The tiles, the pieces and the robot are drawn for you. */
    void draw(World world, Drawing drawing);
}
