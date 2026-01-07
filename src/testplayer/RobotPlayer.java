package testplayer;

import java.util.Random;

import battlecode.common.Clock;
import battlecode.common.Direction;
import battlecode.common.GameActionException;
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

    public static void init(RobotController robotController) {
        rc = robotController;

        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();

        myId = rc.getID();
        myTeam = rc.getTeam();
        opponentTeam = myTeam.opponent();
    }

    public static void updateGlobals() {
        if (rc.getType().isRatKingType()) {
            kingRatLocation = rc.getLocation();
        }
        coopStatus = rc.isCooperation();
        dirtAmount = rc.getDirt();
        globalCheeseAmount = rc.getGlobalCheese();
        rawCheeseAmount = rc.getRawCheese();
        curLocation = rc.getLocation();
    }

    public static int readGlobalArray(int start, int end) {
        // Uncomment below if 1-indexed
        // start--;
        // end--;
        int res = 0;
        for (int i = start; i <= end; i++) {
            try {
                int t = rc.readSharedArray(i / 10);
                res = (res << 1) + ((t >> (9 - i % 10)) & 1);
            } catch (GameActionException e) {
                System.out.println("GameActionException");
                e.printStackTrace();
            }
        }
        return res;
    }

    public static void writeGlobalArray(int start, int end, int val) {
        System.out.println(val);
        // Uncomment below if 1-indexed
        // start--;
        // end--;
        int t = -1;
        for (int i = end; i >= start; i--) {
            try {
                t = rc.readSharedArray(i / 10);
            } catch (GameActionException e) {
                System.out.println("GameActionException");
                e.printStackTrace();
            }
            if (val % 2 == 0) {
                t = (t & (1023 - (1 << (9 - i % 10))));
            } else {
                t = (t | (1 << (9 - i % 10)));
            }
            try {
                rc.writeSharedArray(i / 10, t);
            } catch (GameActionException e) {
                System.out.println("GameActionException");
                e.printStackTrace();
            }
            val /= 2;
        }
    }

    static final Random rng = new Random(6147);

    @SuppressWarnings("unused")
    private static void turn() {
        turnCount = rc.getRoundNum();
        updateGlobals();

        // Try/catch blocks stop unhandled exceptions, which cause your robot to
        // explode.
        try {
            if (rc.getType().isRatKingType()) {
                KingRat.run();
            } else if (rc.getType().isBabyRatType()) {
                BabyRat.run();
            }

            // Global behavior here
            Movement.pingPong();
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

    public static void run(RobotController rc) throws GameActionException {
        init(rc);

        while (true) {
            turn();
        }
    }
}