package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    public static void run() throws GameActionException {

        MapLocation forwardLoc = rc.getLocation().add(Direction.NORTH);
        int GlobalCheese = rc.getGlobalCheese();
        boolean needCatTrap = false;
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

            Team TileTeam = TileRobot.getTeam();
            UnitType TileType = TileRobot.getType();
            if (TileTeam == rc.getTeam() && TileType.isRatKingType()
                    && rc.canTransferCheese(TileLocation, rc.getAllCheese())) {
                rc.transferCheese(TileLocation, rc.getAllCheese());
            } else if (TileTeam != rc.getTeam() && rc.canAttack(TileLocation)) {
                rc.attack(TileLocation, rc.getGlobalCheese() / 1000);
            }

            if (TileType.isCatType() && rc.getGlobalCheese() >= 200) {
                needCatTrap = true;
                break;
            }
        }
        if (needCatTrap == true) {
            for (MapInfo tile : rc.senseNearbyMapInfos()) {
                if (rc.canPlaceCatTrap(tile.getMapLocation())) {
                    rc.placeCatTrap(tile.getMapLocation());
                    break;
                }
            }
        }
    }
}