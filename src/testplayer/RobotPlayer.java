package testplayer;

import java.util.Random;

import battlecode.common.Clock;
import battlecode.common.GameActionException;
import battlecode.common.RobotController;

public class RobotPlayer extends Globals {
    static int turnCount = 0;

    static final Random rng = new Random(6147);

    @SuppressWarnings("unused")
    private static void turn(RobotController rc) {
        turnCount += 1; // We have now been alive for one more turn!

        // Try/catch blocks stop unhandled exceptions, which cause your robot to
        // explode.
        try {

            if (rc.getType().isRatKingType()) {
                KingRat.run();
            } else if (rc.getType().isBabyRatType()) {
                BabyRat.run();
            }

            Movement.pingpong();
        } catch (GameActionException e) {
            // System.out.println("GameActionException");
            // e.printStackTrace();
        } catch (Exception e) {
            // System.out.println("Exception");
            // e.printStackTrace();
        } finally {
            Clock.yield();
        }
    }

    public static void run(RobotController rc) throws GameActionException {
        Globals.init(rc);

        while (true) {
            turn(rc);
        }
    }
}