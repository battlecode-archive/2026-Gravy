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

    public static int mapWidth;
    public static int mapHeight;

    public static boolean coopStatus;
    public static int dirtAmount, globalCheeseAmount, rawCheeseAmount;
    public static MapLocation curLocation;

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
        coopStatus = rc.isCooperation();
        dirtAmount = rc.getDirt();
        globalCheeseAmount = rc.getGlobalCheese();
        rawCheeseAmount = rc.getRawCheese();
        curLocation = rc.getLocation();
    }

    static final Random rng = new Random(6147);

    @SuppressWarnings("unused")
    private static void turn() {
        turnCount = rc.getRoundNum(); 
        updateGlobals();

        // Try/catch blocks stop unhandled exceptions, which cause your robot to explode.
        try {
            if (rc.getType().isRatKingType()) {
                KingRat.run();
            } else if (rc.getType().isBabyRatType()) {
                BabyRat.run();
            }

            // Global behavior here
            Movement.pingPong(rc);
        } 
        catch (GameActionException e) {
            System.out.println("GameActionException");
            e.printStackTrace();
        } 
        catch (Exception e) {
            System.out.println("Exception");
            e.printStackTrace();
        } 
        finally {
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