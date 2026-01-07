package testplayer;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    static int buildRatThreshold = 1000; // Amount of cheese that building a rat is acceptable
    static int portionOnAttack = 1000; // Will spend (Global cheese) / portionOnAttack cheese for an attack
    static int catTrapThreshold = 400; // If sense cat and cheese >= this, spam cat traps
    static int maxTrapDistanceSqr = 6; // Will only place trap at place that's within this distance from cat

    public static void run() throws GameActionException {
        int globalCheese = rc.getGlobalCheese();
        boolean needCatTrap = false;
        MapLocation attackLocation = null;
        MapLocation catLocation = null;

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            // Build rat if we're rich
            if (globalCheese >= buildRatThreshold && rc.canBuildRat(tileLocation)) {
                rc.buildRat(tileLocation);
            }
            // Pick up cheese because cheese is delicious
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation)) {
                rc.pickUpCheese(tileLocation);
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot == null)
                continue;

            Team tileTeam = tileRobot.getTeam();
            UnitType tileType = tileRobot.getType();

            if (tileTeam != rc.getTeam() && rc.canAttack(tileLocation)) {
                attackLocation = tileLocation; // Try to attack location
            }

            // Anticipate nearby cat
            if (tileType.isCatType() && rc.getGlobalCheese() >= catTrapThreshold) {
                needCatTrap = true;
                catLocation = tileLocation;
                break;
            }
        }

        // Prioritize trapping over attacking
        if (needCatTrap == true && catLocation != null) {
            // Lay trap fortress to anticipate nearby cat
            int minDist = 1000000000;
            MapLocation trapLocation = null;
            for (MapInfo tile : nearbyTiles) {
                MapLocation tileLocation = tile.getMapLocation();
                if (rc.canPlaceCatTrap(tileLocation) && catLocation.distanceSquaredTo(tileLocation) < minDist) {
                    minDist = catLocation.distanceSquaredTo(tileLocation);
                    trapLocation = tileLocation;
                }
            }
            if (minDist <= maxTrapDistanceSqr && trapLocation != null) {
                rc.placeCatTrap(trapLocation);
            }
        } else if (attackLocation != null)
            rc.attack(attackLocation, rc.getGlobalCheese() / portionOnAttack); // Attack opponent rat

        rc.setIndicatorString("" + globalCheese);
        Movement.doRandomMove();
    }
}