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
                KingRat.run(rc);
            } else if (rc.getType().isBabyRatType()) {
                BabyRat.run(rc);
            }

            // Try to move forward one step.
            if (rc.canMoveForward()) {
                System.out.println("Turn " + turnCount + ": Trying to move " + rc.getDirection());
                rc.moveForward();
            } else {
                System.out.println("couldn't move forward on turn " + turnCount + " at location " + rc.getLocation()
                        + " facing " + rc.getDirection());
                // If we can't move forward, try to turn a random direction.
                int randomDirection = rng.nextInt(8);

                if (rc.canTurn()) {
                    rc.turn(directions[randomDirection]);
                }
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

    public static void run(RobotController rc) throws GameActionException {
        Globals.init(rc);

        while (true) {
            // This code runs during the entire lifespan of the robot, which is why it is in
            // an infinite
            // loop. If we ever leave this loop and return from run(), the robot dies! At
            // the end of the
            // loop, we call Clock.yield(), signifying that we've done everything we want to
            // do.
            turn(rc);
            // End of loop: go back to the top. Clock.yield() has ended, so it's time for
            // another turn!
        }
    }
}