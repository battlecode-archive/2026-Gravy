package testplayer;

import java.util.Random;

import battlecode.common.Clock;
import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.Message;
import battlecode.common.RobotController;
import battlecode.common.Team;

public class RobotPlayer {
    static int turnCount;
    public static RobotController rc;
    static final Direction[] directions = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST,
    };

    public static int mapWidth;
    public static int mapHeight;

    public static boolean coopStatus;
    public static int dirtAmount, globalCheeseAmount, rawCheeseAmount, curRound;
    public static MapLocation curLocation;
    public static MapLocation kingRatLocation;

    public static int symmetry = -1; // -1 = unknown, 0 = diagonal, 1 = vertical, 2 = horizontal
    public static int midX1, midX2, midY1, midY2;

    public static int myId;
    public static Team myTeam;
    public static Team opponentTeam;

    public static MapInfo[] nearbyTiles;
    public static Message[] nearbySqueaks;

    public static void init(RobotController robotController) {
        rc = robotController;

        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();
        midX1 = (mapWidth - 1) / 2;
        midX2 = (mapWidth) / 2;
        midY1 = (mapHeight - 1) / 2;
        midY2 = (mapHeight) / 2;

        myId = rc.getID();
        myTeam = rc.getTeam();
        opponentTeam = myTeam.opponent();
    }

    public static void writeKingLocation() throws GameActionException {
        MapLocation kingLoc = rc.getLocation();
        int x = kingLoc.x;
        int y = kingLoc.y;
        int val = x * 60 + y;
        int idx = readGlobalArray(0, 2);
        writeGlobalArray(3 + idx * 12, 14 + idx * 12, val);
        writeGlobalArray(0, 2, (idx + 1) % 5);

        kingRatLocation = kingLoc;
    }

    public static void updateGlobals() throws GameActionException {
        coopStatus = rc.isCooperation();
        dirtAmount = rc.getDirt();
        globalCheeseAmount = rc.getGlobalCheese();
        rawCheeseAmount = rc.getRawCheese();
        curLocation = rc.getLocation();
        curRound = rc.getRoundNum();
    }

    // Global array (640 bits) usage:
    // bit 0-62: Rat king position tracking

    // Returns int that starts from bit start to bit end (0-indexed)
    public static int readGlobalArray(int start, int end) throws GameActionException {
        int res;

        // same block
        if (start / 10 == end / 10) {
            res = rc.readSharedArray(start / 10);
            end %= 10;
            start %= 10;
            res = (res >> (9 - end)) & ((1 << (end - start + 1)) - 1);
            return res;
        }

        res = rc.readSharedArray(start / 10) & ((1 << (10 - start % 10)) - 1);
        for (int i = start / 10 + 1; i < end / 10; i++) {
            int t = rc.readSharedArray(i);
            res = (res << 10) + t;
        }
        res = (res << (end % 10 + 1)) + (rc.readSharedArray(end / 10) >> (9 - end % 10));
        return res;
    }

    // Writes into array from bit start to bit end (0-indexed)
    public static void writeGlobalArray(int start, int end, int val) throws GameActionException {
        int t = -1;
        for (int i = end; i >= start; i--) {
            if (t == -1) {
                t = rc.readSharedArray(i / 10);
            }
            if (val % 2 == 0) {
                t = (t & (1023 - (1 << (9 - i % 10)))); // Also trust that this works
            } else {
                t = (t | (1 << (9 - i % 10)));
            }
            if (i % 10 == 0 || i == start) {
                rc.writeSharedArray(i / 10, t);
                t = -1;
            }
            val /= 2;
        }
    }

    static final Random rng = new Random(6147);

    @SuppressWarnings("unused")
    private static void turn() throws GameActionException {
        turnCount = rc.getRoundNum();
        updateGlobals();
        if (symmetry == -1) {
            Symmetry.fetchSymmetry();
        }

        // Try/catch blocks stop unhandled exceptions, which cause your robot to
        // explode.
        try {
            globalTurn();

            if (rc.getType().isRatKingType()) {
                KingRat.run();
                writeKingLocation();
            } else if (rc.getType().isBabyRatType()) {
                BabyRat.run();
            }
        } catch (GameActionException e) {
            System.out.println("GameActionException");
            e.printStackTrace();
        } catch (Exception e) {
            System.out.println("Exception");
            e.printStackTrace();
        } finally {
            Clock.yield();
        }
    }

    // All units perform this before doing their role-specific actions
    public static void globalTurn() throws GameActionException {
        // Global behavior here

        nearbyTiles = rc.senseNearbyMapInfos();
        nearbySqueaks = rc.readSqueaks(curRound - 1); // Read squeaks from last round
    }

    public static void tryToBreakDirt() throws GameActionException {
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();

            if (!tile.isDirt())
                continue;
            if (!rc.canRemoveDirt(tileLocation))
                continue;

            rc.removeDirt(tileLocation);
            return;
        }
    }

    public static void run(RobotController rc) throws GameActionException {
        init(rc);

        while (true) {
            turn();
        }
    }
}