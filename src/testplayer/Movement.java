package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;

public class Movement extends RobotPlayer {

    static int randomid = (int) (Math.random() * directions.length);
    static Direction Fixdir = directions[myId % directions.length];

    public static Direction GetNewDir() {
        int rand = (int) (Math.random() * directions.length);
        return directions[rand];
    }

    public static void pingpong() throws GameActionException {
        if (rc.isMovementReady()) {
            Direction dir = Fixdir;
            int rngnum = (int) (Math.random() * 100);
            if (rngnum >= 4) {
                if (rc.canMove(dir)) {
                    rc.move(dir);
                } else {
                    while (!rc.canMove(dir)) {
                        dir = GetNewDir();
                    }
                    rc.move(dir);
                }
            } else {
                dir = GetNewDir();
                while (!rc.canMove(dir)) {
                    dir = GetNewDir();
                }
                rc.move(dir);
            }
            Fixdir = dir;
        }
    }
}
