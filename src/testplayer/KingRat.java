package testplayer;
import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class KingRat {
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
    public static void run(RobotController rc) throws GameActionException {

        MapLocation forwardLoc = rc.getLocation().add(Direction.NORTH);
        if (rc.getGlobalCheese() >= 750) 
        {
            for (MapInfo tile : rc.senseNearbyMapInfos()) 
            {
                if (rc.canBuildRat(tile.getMapLocation())) 
                {
                    rc.buildRat(tile.getMapLocation());
                    break;
                }
            }
        }
    }
}