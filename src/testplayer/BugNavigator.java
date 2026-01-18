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
    private static Direction lastMoveDir;
    private static int straightCount;

    public static boolean canMove(Direction dir, boolean breakDirt) throws GameActionException {
        if (rc.canMove(dir)) return true;
        if (breakDirt && rc.canRemoveDirt(rc.getLocation().add(dir))) return true;
        return false;
    }

    public static void moveTo(MapLocation target) throws GameActionException {
        moveTo(target, false, false);
    }

    public static void moveTo(MapLocation target, boolean breakDirt) throws GameActionException {
        moveTo(target, breakDirt, false);
    }

    public static void moveTo(MapLocation target, boolean breakDirt, boolean radar) throws GameActionException {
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
                if (radar) moveWithRadar(dir, breakDirt);
                else moveWithTurn(dir, breakDirt);
                traceCount = 0;
                return;
            }
            if (rc.canRemoveDirt(rc.getLocation().add(dir)) && breakDirt){
                if (radar) moveWithRadar(dir, breakDirt);
                else moveWithTurn(dir, breakDirt);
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

        // If you trace too much, reset already
        traceCount++;
        if (traceCount >= mapWidth + mapHeight){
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
        lastMoveDir = null;
        straightCount = 0;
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
                int dx = target.x - loc.x, dy = target.y - loc.y;
        int[] w = new int[8];
        // unroll loops
        // w[dir] = cos^2 * sign(cos)
        w[0] = dx * 0 + dy * 1;
        w[1] = dx * 1 + dy * 1;
        w[2] = dx * 1 + dy * 0;
        w[3] = dx * 1 + dy * -1;
        w[4] = dx * 0 + dy * -1;
        w[5] = dx * -1 + dy * -1;
        w[6] = dx * -1 + dy *0;
        w[7] = dx * -1 + dy * 1;
        
        w[0] *= w[0] * sign(w[0]);
        w[1] *= w[1] * sign(w[1]);
        w[2] *= w[2] * sign(w[2]);
        w[3] *= w[3] * sign(w[3]);
        w[4] *= w[4] * sign(w[4]);
        w[5] *= w[5] * sign(w[5]);
        w[6] *= w[6] * sign(w[6]);
        w[7] *= w[7] * sign(w[7]);
        
        w[1] /= 2;
        w[3] /= 2;
        w[5] /= 2;
        w[7] /= 2;

        int res = 0;
        res = Math.max(res, w[0]);
        res = Math.max(res, w[1]);
        res = Math.max(res, w[2]);
        res = Math.max(res, w[3]);
        res = Math.max(res, w[4]);
        res = Math.max(res, w[5]);
        res = Math.max(res, w[6]);
        res = Math.max(res, w[7]);

        if (res == w[0]) return Direction.NORTH;
        if (res == w[1]) return Direction.NORTHEAST;
        if (res == w[2]) return Direction.EAST;
        if (res == w[3]) return Direction.SOUTHEAST;
        if (res == w[4]) return Direction.SOUTH;
        if (res == w[5]) return Direction.SOUTHWEST;
        if (res == w[6]) return Direction.WEST;
        if (res == w[7]) return Direction.NORTHWEST;
        return Direction.CENTER;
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

    private static void moveWithRadar(Direction dir, boolean breakDirt) throws GameActionException {
        if (dir == Direction.CENTER || dir == null) return;
        if (!rc.onTheMap(rc.getLocation().add(dir))) return;

        if (dir == lastMoveDir) {
            straightCount++;
        } else {
            lastMoveDir = dir;
            straightCount = 0;
        }

        if ((straightCount & 1) == 0) {
            if (rc.canTurn()) rc.turn(dir);
            move(dir, breakDirt);
            return;
        }

        if ((straightCount & 3) == 1) {
            move(dir, breakDirt);
            if (rc.canTurn()) rc.turn(dir.rotateLeft());
            return;
        }

        if ((straightCount & 3) == 3) {
            move(dir, breakDirt);
            if (rc.canTurn()) rc.turn(dir.rotateRight());
        }
    }
}