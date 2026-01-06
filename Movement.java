package testplayer;
import battlecode.common.*;

public class Movement {
    static int turnCount = 0;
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
            if (rngnum >= 4) {
                if (rc.canMove(dir)) {
                    rc.move(dir);
                }
                else {
                    while (!rc.canMove(dir)) {
                        dir = GetNewDir();
                    }
                    rc.move(dir);
                }
            }
            else {
                dir = GetNewDir();
                while (!rc.canMove(dir)){
                    dir = GetNewDir();
                }
                rc.move(dir);
            }
            Fixdir = dir;
        }
    }
}
