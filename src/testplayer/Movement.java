package testplayer;

import java.util.Random;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;

public class Movement extends RobotPlayer {
    static Random rng = new Random(3663);
    static int lookdir = rng.nextInt(4);
    static int[] dist;
    static boolean flag = false;
    static Direction fixDir = Direction.CENTER;

    private static void updateDistribution(){
        curLocation = rc.getLocation();
        int curX = curLocation.x;
        int curY = curLocation.y;
        dist = new int[8];
        dist[0] = (mapHeight - curY + 1) >= 5 ? (mapHeight - curY + 1) : 0; // NORTH
        dist[2] = (mapWidth - curX + 1) >= 5 ? (mapWidth - curX + 1) : 0; // EAST
        dist[4] = curY >= 5 ? curY : 0; // SOUTH
        dist[6] = curX >= 5 ? curX : 0; // WEST
        dist[1] = (dist[0] + dist[2] + 1) / 2; // NORTHEAST
        dist[3] = (dist[2] + dist[4] + 1) / 2; // SOUTHEAST
        dist[5] = (dist[4] + dist[6] + 1) / 2; // SOUTHWEST
        dist[7] = (dist[6] + dist[0] + 1) / 2; // NORTHWEST
        for (int i = 0; i < 8; i++){
            dist[i] = dist[i] * dist[i];
        }
    }

    private static Direction getNewDir() {
        int sum = 0;
        for (int i = 0; i < 8; ++i){
            if (rc.canMove(directions[i]) && rc.onTheMap(curLocation.add(directions[i]))){
                sum += dist[i];
            }
        }
        int pick = rng.nextInt(sum);
        for (int i = 0; i < 8; ++i) {
            if (!rc.canMove(directions[i]) || !rc.onTheMap(curLocation.add(directions[i]))) continue;
            pick -= dist[i];
            if (pick <= 0) {
                return directions[i];
            }
        }
        return Direction.CENTER;
    }

    public static void doRandomMove() throws GameActionException {
        if (!flag){
            MapLocation curLocation = rc.getLocation();
            rng = new Random(curLocation.x * 36 + curLocation.y * 63 + turnCount*67);
            updateDistribution();
            flag = true;
            fixDir = getNewDir();
        }
        if (rc.isMovementReady()) {
            Direction dir = fixDir;
            int rngnum = rng.nextInt(8);
            if (rngnum > 0) {
                if (rc.canMove(dir)) {
                    moveWithTurn(dir);
                } else {
                    dir = getNewDir();
                    moveWithTurn(dir);
                }
            } else {
                updateDistribution();
                dir = getNewDir();
                moveWithTurn(dir);
            }
            fixDir = dir;
        }
    }

    private static void moveWithTurn(Direction dir) throws GameActionException {
        if (rc.onTheMap(rc.getLocation().add(dir)) && rc.canMove(dir)) {
            if (rc.canTurn()) rc.turn(dir);
            rc.move(dir);
        }
    }
}