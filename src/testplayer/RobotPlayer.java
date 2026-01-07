package testplayer;

import java.util.Random;

import battlecode.common.Clock;
import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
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

    // Thresholds:
    public static int cheeseReturnThresh = 10;

    public static int mapWidth;
    public static int mapHeight;

    public static boolean coopStatus;
    public static int dirtAmount, globalCheeseAmount, rawCheeseAmount;
    public static MapLocation curLocation;
    public static MapLocation kingRatLocation;

    public static int myId;
    public static Team myTeam;
    public static Team opponentTeam;

    public static MapInfo[] nearbyTiles;

    public static void init(RobotController robotController) {
        rc = robotController;

        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();

        myId = rc.getID();
        myTeam = rc.getTeam();
        opponentTeam = myTeam.opponent();
    }

    public static void writeKingLocation() throws GameActionException {
        MapLocation kingLoc = rc.getLocation();
        int x = kingLoc.x;
        int y = kingLoc.y;
        int value = x * 60 + y;
        writeGlobalArray(0, 11, value);
        kingRatLocation = kingLoc;
    }

    public static void updateGlobals() throws GameActionException {
        if (rc.getType().isRatKingType()) {
            writeKingLocation();
        }
        coopStatus = rc.isCooperation();
        dirtAmount = rc.getDirt();
        globalCheeseAmount = rc.getGlobalCheese();
        rawCheeseAmount = rc.getRawCheese();
        curLocation = rc.getLocation();
    }

    // Returns int that starts from bit start to bit end (0-indexed)
    public static int readGlobalArray(int start, int end) throws GameActionException {
        int res = 0;
        for (int i = start; i <= end; i++) {
            int t = rc.readSharedArray(i / 10);
            res = (res << 1) + ((t >> (9 - i % 10)) & 1); // Trust that this works
        }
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

        // Try/catch blocks stop unhandled exceptions, which cause your robot to
        // explode.
        try {
            globalTurn();

            if (rc.getType().isRatKingType()) {
                KingRat.run();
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
        // Movement.pingPong();
        nearbyTiles = rc.senseNearbyMapInfos();
    }

    public static void run(RobotController rc) throws GameActionException {
        init(rc);

        while (true) {
            turn();
        }
    }
}