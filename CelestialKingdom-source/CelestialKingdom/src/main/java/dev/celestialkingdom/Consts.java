package dev.celestialkingdom;

public final class Consts {
    private Consts() {}

    public static final int CELL = 72;

    /** The Divine Palace island (a huge island floating above everything). */
    public static final int PALACE_Y = 200, PALACE_R = 62;

    /** The floating marble arrival platform. */
    public static final int ARRIVAL_X = 0, ARRIVAL_Y = 150, ARRIVAL_Z = -280, ARRIVAL_R = 14;

    /** The Gates of Heaven (z plane) and where arriving players first appear. */
    public static final int GATE_Z = -300, START_Z = -350;

    /** Palace hall: floor at PALACE_Y, interior x -24..24, z -22..30. Throne in the south, entrance in the north. */
    public static final int[][] PEDESTALS = {{-9, 14}, {-3, 14}, {3, 14}, {9, 14}};
    public static final int[][] PASSAGES = {{25, -8}, {25, 8}, {-25, -8}, {-25, 8}};
    public static final int DOOR_Z = 31;
    public static final int CHAMBER_CHEST_Z = 36;
    public static final int PORTAL_Z = -18;

    /** Drifting cloud islets: {startX, y, startZ, dirX, dirZ, length}. */
    public static final int[][] DRIFTERS = {
            {-28, 165, -230, 0, 1, 30},
            {28, 172, -190, 0, 1, 30},
            {-46, 185, -130, 1, 0, 24},
            {46, 178, -160, -1, 0, 24}
    };
}
