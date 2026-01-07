package testplayer;

import java.util.Random;

import battlecode.common.Direction;
import battlecode.common.GameActionException;

public class Movement extends RobotPlayer {
    static Random rng = new Random(3663);
    static int lookdir = rng.nextInt(4);

    public static Direction getNewDir() {
        curLocation = rc.getLocation();
        int cur_x = curLocation.x;
        int cur_y = curLocation.y;
        int[] dist = new int[8];
        dist[0] = (mapHeight - cur_y + 1) >= 5 ? (mapHeight - cur_y + 1) : 0; // NORTH
        dist[2] = (mapWidth - cur_x + 1) >= 5 ? (mapWidth - cur_x + 1) : 0; // EAST
        dist[4] = cur_y >= 5 ? cur_y : 0; // SOUTH
        dist[6] = cur_x >= 5 ? cur_x : 0; // WEST
        dist[1] = (dist[0] + dist[2] + 1) / 2; // NORTHEAST
        dist[3] = (dist[2] + dist[4] + 1) / 2; // SOUTHEAST
        dist[5] = (dist[4] + dist[6] + 1) / 2; // SOUTHWEST
        dist[7] = (dist[6] + dist[0] + 1) / 2; // NORTHWEST
        for (int i = 0; i < 8; ++i) {
            dist[i] = dist[i] * dist[i];
        }
        int sum = 0;
        for (int i = 0; i < 8; ++i)
            sum += dist[i];
        int pick = rng.nextInt(sum);
        for (int i = 0; i < 8; ++i) {
            pick -= dist[i];
            if (pick <= 0) {
                return directions[i];
            }
        }
        return directions[0];
    }

    static Direction Fixdir = getNewDir();

    public static void doRandomMove() throws GameActionException {
        if (rc.isMovementReady()) {
            Direction dir = Fixdir;
            int rngnum = rng.nextInt(8);
            if (rngnum > 0) {
                if (rc.canMove(dir)) {
                    rc.move(dir);
                } else {
                    while (!rc.canMove(dir)) {
                        dir = getNewDir();
                    }
                    rc.move(dir);
                }
            } else {
                dir = getNewDir();
                while (!rc.canMove(dir)) {
                    dir = getNewDir();
                }
                rc.move(dir);
            }
            Fixdir = dir;
        }
        Direction looking = directions[lookdir * 2 + 1];
        lookdir = (lookdir + 1) % 4;
        if (rc.isTurningReady()) {
            rc.turn(looking);
        }
    }
}