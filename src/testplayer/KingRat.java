package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;
import battlecode.common.RobotInfo;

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
        int GlobalCheese = rc.getGlobalCheese();
        for (MapInfo tile : rc.senseNearbyMapInfos()) {
            MapLocation TileLocation = tile.getMapLocation();
            if (GlobalCheese >= 500 && rc.canBuildRat(TileLocation)) {
                rc.buildRat(TileLocation);
            }
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(TileLocation)) {
                rc.pickUpCheese(TileLocation);
            }
            RobotInfo TileRobot = rc.senseRobotAtLocation(TileLocation);
            if (TileRobot == null)
                continue;

            if (TileRobot.getTeam() == rc.getTeam() && TileRobot.getType().isRatKingType()
                    && rc.canTransferCheese(TileLocation, rc.getAllCheese())) {
                rc.transferCheese(TileLocation, rc.getAllCheese());
            } else if (TileRobot.getTeam() != rc.getTeam() && rc.canAttack(TileLocation)) {
                rc.attack(TileLocation, rc.getGlobalCheese() / 1000);
            }

        }
    }
}