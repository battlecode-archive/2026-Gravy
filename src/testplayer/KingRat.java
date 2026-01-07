package testplayer;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    public static void run() throws GameActionException {
        int globalCheese = rc.getGlobalCheese();
        boolean needCatTrap = false;
        MapLocation catLocation = null;

        for (MapInfo tile : rc.senseNearbyMapInfos()) {
            MapLocation tileLocation = tile.getMapLocation();
            if (globalCheese >= 1000 && rc.canBuildRat(tileLocation)) {
                rc.buildRat(tileLocation);
            }
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation)) {
                rc.pickUpCheese(tileLocation);
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot == null)
                continue;

            Team tileTeam = tileRobot.getTeam();
            UnitType tileType = tileRobot.getType();

            if (tileTeam != rc.getTeam() && rc.canAttack(tileLocation)) {
                rc.attack(tileLocation, rc.getGlobalCheese() / 1000); // Attack opponent rat
            }

            // Anticipate nearby cat
            if (tileType.isCatType() && rc.getGlobalCheese() >= 200) {
                needCatTrap = true;
                catLocation = tileLocation;
                break;
            }
        }

        // Lay trap fortress to anticipate nearby cat
        if (needCatTrap == true && catLocation != null) {
            int minDist = 1000000000;
            MapLocation trapLocation = null;
            for (MapInfo tile : rc.senseNearbyMapInfos()) {
                MapLocation tileLocation = tile.getMapLocation();
                if (rc.canPlaceCatTrap(tileLocation) && catLocation.distanceSquaredTo(tileLocation) < minDist) {
                    minDist = catLocation.distanceSquaredTo(tileLocation);
                    trapLocation = tileLocation;
                }
            }
            if (trapLocation != null) {
                rc.placeCatTrap(trapLocation);
            }
        }
    }
}