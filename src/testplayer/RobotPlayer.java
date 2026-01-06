package testplayer;

import java.util.Random;

import battlecode.common.Clock;
import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.RobotController;

public class RobotPlayer {
    // java.util.Random. Constant seed for debugging.
    static final Random rng = new Random(6147);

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

    @SuppressWarnings("unused")
    public static void run(RobotController rc) throws GameActionException {
        // You can use indicators to save debug notes in replays.
        rc.setIndicatorString("Hello world!");

        while (true) {
            // Unhandled exceptions cause you to explode.
            try {
                if (rc.getType().isRatKingType()) {
                    KingRat.run(rc);
                } 
                else if (rc.getType().isBabyRatType()) {
                    BabyRat.run(rc);
                }

                // ---------- COMMON BEHAVIOR ----------
                // Try to move forward one step.
                if (rc.canMoveForward()) {
                    System.out.println("Trying to move " + rc.getDirection());
                    rc.moveForward();
                } 
                else {
                    System.out.println("Couldn't move forward at location " + rc.getLocation() + " facing " + rc.getDirection());
                    // If we can't move forward, try to turn a random direction.
                    int randomDirection = rng.nextInt(8);
                    
                    if (rc.canTurn()) {
                        rc.turn(directions[randomDirection]);
                    }
                }

            } catch (GameActionException e) {
                // Nice try but no moving outside bounds for quick and easy escape fucking idiot.
                // Remember, uncaught exceptions cause your robot to explode!
                System.out.println("GameActionException");
                e.printStackTrace();
            } catch (Exception e) {
                // Oh no! It looks like our code tried to do something bad. This isn't a
                // GameActionException, so it's more likely to be a bug in our code.
                System.out.println("Exception");
                e.printStackTrace();
            } finally {
                // Signify we've done everything we want to do, thereby ending our turn.
                // This will make our code wait until the next turn, and then perform this loop again.
                Clock.yield();
            }
        }
    }
}