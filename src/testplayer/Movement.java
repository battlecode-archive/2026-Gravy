package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;

public class Movement extends RobotPlayer {
    static int lookdir = 0;

    static int randomId = (int) (Math.random() * directions.length);
    static Direction fixedDir = directions[randomId];

    public static Direction getNewDir() {
        int rand = (int) (Math.random() * directions.length);
        return directions[rand];
    }

    public static void pingPong() throws GameActionException {
        if (rc.isMovementReady()) {
            Direction dir = fixedDir;
            int rngNum = (int) (Math.random() * 100);

            if (rngNum >= 1) {
                if (rc.canMove(dir)) {
                    rc.move(dir);
                } else {
                    if (!rc.canMove(dir)) {
                        dir = getNewDir();
                    }
                    if (rc.canMove(dir))
                        rc.move(dir);
                }
            } else {
                dir = getNewDir();
                if (!rc.canMove(dir)) {
                    dir = getNewDir();
                }
                if (rc.canMove(dir))
                    rc.move(dir);
            }
            fixedDir = dir;
        }
        Direction looking = directions[lookdir * 2 + 1];
        lookdir = (lookdir + 1) % 4;
        if (rc.isTurningReady()) {
            rc.turn(looking);
        }
    }
}
