package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;

public class Movement {
    static int lookdir = 0;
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
    static int randomid = (int)(Math.random() * directions.length);
    static Direction Fixdir = directions[randomid];
    public static Direction GetNewDir(){
        int rand = (int)(Math.random() * directions.length);
        return directions[rand];
    }
    public static void pingpong(RobotController rc) throws GameActionException {
        if (rc.isMovementReady()) {
            Direction dir = Fixdir;
            int rngnum = (int)(Math.random() * 100);
            if (rngnum >= 1) {
                if (rc.canMove(dir)) {
                    rc.move(dir);
                }
                else {
                    if (!rc.canMove(dir)) {
                        dir = GetNewDir();
                    }
                    rc.move(dir);
                }
            }
            else {
                dir = GetNewDir();
                if (!rc.canMove(dir)){
                    dir = GetNewDir();
                }
                rc.move(dir);
            }
            Fixdir = dir;
        }
        Direction Looking = directions[lookdir * 2 + 1];
        lookdir = (lookdir + 1) % 4;
        if (rc.isTurningReady()) {
            rc.turn(Looking);
        }
    }
}
