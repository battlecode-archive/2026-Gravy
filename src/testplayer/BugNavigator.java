package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;

public class BugNavigator extends RobotPlayer {
    private static MapLocation currentTarget;

    private static int minDistanceToTarget;
    private static Direction tracingDir;
    private static boolean tracing;
    private static boolean side;

    public static void moveTo(MapLocation target) throws GameActionException {
        if (!rc.isMovementReady())
            return;
        if (rc.getLocation() == target)
            return;
        rc.setIndicatorDot(target, 0, 0, 255);
        MapLocation loc = rc.getLocation();
        if (loc == target)
            return;
        if (currentTarget == null || !currentTarget.equals(target)) {
            reset(target);
        }

        if (distance(loc, target) < minDistanceToTarget) {
            minDistanceToTarget = distance(loc, target);
            tracing = false;
        }

        // System.out.println("dist: " + distance(loc, target) + ", min dist: " + minDistanceToTarget);

        if (!tracing) {
            Direction dir = dirTo(target);
            if (rc.onTheMap(rc.getLocation().add(dir)) && rc.canMove(dir)) {
                moveWithTurn(dir);
                minDistanceToTarget = distance(loc, target);

                return;
            } else {
                // System.out.println("blocked");
                tracing = true;

                Direction L = dir, R = dir;
                int cntL = 0, cntR = 0;
                while (!rc.canMove(R) || !rc.onTheMap(loc.add(R))) {
                    R = R.rotateRight();
                    cntR++;
                }
                while (!rc.canMove(L) || !rc.onTheMap(loc.add(L))) {
                    L = L.rotateLeft();
                    cntL++;
                }
                if (cntL < cntR) {
                    dir = L;
                    side = true;
                } else {
                    dir = R;
                    side = false;
                }
                tracingDir = dir;
                // System.out.println("Found dir: " + dir);
            }
        }

        // System.out.println("Tracing is actually false, tracing_dir: " + tracing_dir);
        
        // If surrounded, we wait a turn.
        if (tracingDir == null) return;

        if (!side) {
            tracingDir = tracingDir.rotateLeft();
            tracingDir = tracingDir.rotateLeft();
            for (int i = 0; i < 8; i++) {
                // System.out.println("Checking " + tracing_dir);
                if (rc.canMove(tracingDir) && rc.onTheMap(loc.add(tracingDir))) {
                    moveWithTurn(tracingDir);
                    // System.out.println("I moved in " + tracing_dir);
                    return;
                }
                // System.out.println("can't move in dir " + tracing_dir);
                tracingDir = tracingDir.rotateRight();
            }
            tracingDir = tracingDir.rotateRight();
            tracingDir = tracingDir.rotateRight();
        } else {
            tracingDir = tracingDir.rotateRight();
            tracingDir = tracingDir.rotateRight();
            for (int i = 0; i < 8; i++) {
                // System.out.println("Checking " + tracing_dir);
                if (rc.canMove(tracingDir) && rc.onTheMap(loc.add(tracingDir))) {
                    moveWithTurn(tracingDir);
                    // System.out.println("I moved in " + tracing_dir);
                    return;
                }
                // System.out.println("can't move in dir " + tracing_dir);
                tracingDir = tracingDir.rotateLeft();
            }
            tracingDir = tracingDir.rotateLeft();
            tracingDir = tracingDir.rotateLeft();
        }
    }

    public static void reset(MapLocation target) {
        currentTarget = target;
        minDistanceToTarget = distance(rc.getLocation(), target);
        tracingDir = null;
        tracing = false;
    }

    private static int sign(int n) {
        if (n > 0)
            return 1;
        if (n < 0)
            return -1;
        return 0;
    }

    private static Direction dirTo(MapLocation target) {
        MapLocation loc = rc.getLocation();
        return Direction.fromDelta(sign(target.x - loc.x), sign(target.y - loc.y));
    }

    private static int distance(MapLocation a, MapLocation b) {
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    private static void moveWithTurn(Direction dir) throws GameActionException {
        if (rc.onTheMap(rc.getLocation().add(dir)) && rc.canMove(dir)) {
            if (rc.canTurn()) rc.turn(dir);
            // System.out.println("turn " + dir);
            rc.move(dir);
        }
        if (distance(rc.getLocation(), currentTarget) < minDistanceToTarget) {
            minDistanceToTarget = distance(rc.getLocation(), currentTarget);
            // System.out.println("New best");
            tracing = false;
        } else {
            tracing = true;
        }
    }
}