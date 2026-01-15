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
    private static int rotateCount;
    private static int traceCount;

    public static boolean canMove(Direction dir, boolean breakDirt) throws GameActionException {
        if (rc.canMove(dir)) return true;
        if (breakDirt && rc.canRemoveDirt(rc.getLocation().add(dir))) return true;
        return false;
    }

    public static void moveTo(MapLocation target) throws GameActionException {
        moveTo(target, false);
    }

    public static void moveTo(MapLocation target, boolean breakDirt) throws GameActionException {
        MapLocation loc = rc.getLocation();
        if (loc.equals(target)){
            return;
        }
        rc.setIndicatorDot(target, 0, 0, 255);
        if (!rc.isMovementReady())
            return;
        if (currentTarget == null || !currentTarget.equals(target)) {
            reset(target);
        }

        if (distance(loc, target) < minDistanceToTarget) {
            minDistanceToTarget = distance(loc, target);
            tracing = false;
        }

        if (!tracing) {
            Direction dir = dirTo(target);
            if (rc.onTheMap(rc.getLocation().add(dir)) && canMove(dir, breakDirt)) {
                moveWithTurn(dir, breakDirt);
                traceCount = 0;
                return;
            }
            if (rc.canRemoveDirt(rc.getLocation().add(dir)) && breakDirt){
                moveWithTurn(dir, breakDirt);
                traceCount = 0;
                return;
            }
            tracing = true;

            Direction L = dir, R = dir;
            int cntL = 0, cntR = 0;
            while ((!canMove(R, breakDirt) || !rc.onTheMap(loc.add(R))) && cntR <= 7) {
                R = R.rotateRight();
                cntR++;
            }
            while ((!canMove(L, breakDirt) || !rc.onTheMap(loc.add(L))) && cntL <= 7) {
                L = L.rotateLeft();
                cntL++;
            }
            if (cntL < cntR) {
                dir = L;
                side = true;
            } else if (cntL > cntR) {
                dir = R;
                side = false;
            }
            else if (checkRightBias(target)){
                dir = R;
                side = false;
            }
            else {
                dir = L;
                side = true;
            }
            tracingDir = dir;
            moveWithTurn(tracingDir, breakDirt);
            return;
        }

        if (tracingDir == null){
            tracing = false;
            return;
        }

        // realistically, why would a rat trace for more than 200 turns
        traceCount++;
        if (traceCount >= 200){
            reset(target);
            return;
        }
        if (!side) {
            tracingDir = tracingDir.rotateLeft();
            tracingDir = tracingDir.rotateLeft();
            for (int i = 0; i < 8; i++) {
                if (canMove(tracingDir, breakDirt) && rc.onTheMap(loc.add(tracingDir))) {
                    if (i == 0) rotateCount++;
                    else rotateCount = 0;
                    if (rotateCount > 4){
                        reset(target);
                        return;
                    }
                    moveWithTurn(tracingDir, breakDirt);
                    return;
                }
                tracingDir = tracingDir.rotateRight();
            }
            tracingDir = tracingDir.rotateRight();
            tracingDir = tracingDir.rotateRight();
        } else {
            tracingDir = tracingDir.rotateRight();
            tracingDir = tracingDir.rotateRight();
            for (int i = 0; i < 8; i++) {
                if (canMove(tracingDir, breakDirt) && rc.onTheMap(loc.add(tracingDir))) {
                    if (i == 0) rotateCount++;
                    else rotateCount = 0;
                    if (rotateCount > 4){
                        reset(target);
                        return;
                    }
                    moveWithTurn(tracingDir, breakDirt);
                    return;
                }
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
        rotateCount = 0;
        traceCount = 0;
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

    private static boolean checkRightBias(MapLocation target){
        int[] dist = new int[8];
        MapLocation curLocation = rc.getLocation();
        int curX = curLocation.x, curY = curLocation.y;
        dist[0] = mapHeight - curY - 1;
        dist[2] = mapWidth - curX - 1;
        dist[4] = curY;
        dist[6] = curX;
        dist[1] = Math.min(dist[0], dist[2]);
        dist[3] = Math.min(dist[2], dist[4]);
        dist[5] = Math.min(dist[4], dist[6]);
        dist[7] = Math.min(dist[6], dist[0]);

        int curDir = 0;
        switch(dirTo(target)){
            case Direction.NORTH     -> {curDir = 0;}
            case Direction.NORTHEAST -> {curDir = 1;}
            case Direction.EAST      -> {curDir = 2;}
            case Direction.SOUTHEAST -> {curDir = 3;}
            case Direction.SOUTH     -> {curDir = 4;}
            case Direction.SOUTHWEST -> {curDir = 5;}
            case Direction.WEST      -> {curDir = 6;}
            case Direction.NORTHWEST -> {curDir = 7;}
            default -> {}
        }

        return dist[(curDir+2)%8] > dist[(curDir+6)%8];
    }

    private static void moveWithTurn(Direction dir, boolean breakDirt) throws GameActionException {
        if (dir == Direction.CENTER) return;
        if (dir == null){
            tracing = false;
            return;
        }
        if (rc.onTheMap(rc.getLocation().add(dir))) {
            if (rc.canTurn()) rc.turn(dir);
            move(dir, breakDirt);
        }
        if (distance(rc.getLocation(), currentTarget) < minDistanceToTarget) {
            minDistanceToTarget = distance(rc.getLocation(), currentTarget);
            tracing = false;
        } else {
            tracing = true;
        }
    }
}