package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    static int buildRatThreshold = 900; // Amount of cheese that building a rat is acceptable
    static int portionOnAttack = 1000; // Will spend (Global cheese) / portionOnAttack cheese for an attack
    static int catTrapThreshold = 400; // If sense cat and cheese >= this, spam cat traps
    static int maxTrapDistanceSqr = 4; // Will only place trap at place that's within this distance from cat
    static int lastRoundSinceCatTrap = -100; // Last round we placed a trap
    static int lastRoundSinceSpawn = -100; // Last round we spawned a baby rat
    static int ratTrapThreshold = 600; // Minimum cheese to build rat trap
    static int catTrapDelay = 3; // Minimum rounds between cat traps

    static int lowHealth = 150, mediumHealth = 300;

    private static void updateThresholds() throws GameActionException {
        int health = rc.getHealth();
        if (health <= lowHealth) {
            ratTrapThreshold = 400;
            catTrapThreshold = 300;
            catTrapDelay = 0;
        } else if (health <= mediumHealth) {
            ratTrapThreshold = 500;
            catTrapThreshold = 350;
            catTrapDelay = 1;
        } else {
            ratTrapThreshold = 600;
            catTrapThreshold = 400;
            catTrapDelay = 3;
        }
    }

    public static void writeKingLocation() throws GameActionException {
        MapLocation kingLoc = rc.getLocation();
        int x = kingLoc.x;
        int y = kingLoc.y;
        int val = x * 60 + y;
        int idx = readGlobalArray(0, 2);
        writeGlobalArray(3 + idx * 12, 14 + idx * 12, val);
        writeGlobalArray(0, 2, (idx + 1) % 5);

        kingRatLocation = kingLoc;
    }

    // Writes into array from bit start to bit end (0-indexed)
    public static void writeGlobalArray(int start, int end, int val) throws GameActionException {
        int t = -1;
        for (int i = end; i >= start; i--) {
            if (t == -1) {
                t = rc.readSharedArray(i / 10);
            }
            if (val % 2 == 0) {
                t = (t & (1023 - (1 << (9 - i % 10)))); // Also trust that this works
            } else {
                t = (t | (1 << (9 - i % 10)));
            }
            if (i % 10 == 0 || i == start) {
                rc.writeSharedArray(i / 10, t);
                t = -1;
            }
            val /= 2;
        }
    }

    // Currently useless function that evaluates how good a rat trap would be at a location
    public static int ratTrapMacro(MapLocation trapLocation) throws GameActionException {
        if (globalCheeseAmount < ratTrapThreshold) {
            return -1;
        }
        int trapValue = 0;
        for (MapInfo tile : rc.senseNearbyMapInfos(trapLocation, 2)) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getTeam() == myTeam) {
                continue;
            }
            UnitType tileType = tileRobot.getType();
            if (tileType.isBabyRatType()) {
                trapValue += 10;
            } else if (tileType.isRatKingType()) {
                trapValue += 40;
            }
        }
        return trapValue;
    }

    public static void run() throws GameActionException {
        updateThresholds();

        writeKingLocation();
        boolean needCatTrap = false;
        MapLocation enemyRatLocation = null;
        MapLocation catLocation = null;
        boolean hasBuiltRat = false;
        UnitType enemyType = null;

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            // Build rat if we're rich
            // Slightly controlled reproduction because we are not animals
            if (hasBuiltRat == false && globalCheeseAmount >= buildRatThreshold && curRound - lastRoundSinceSpawn >= 2
                    && rc.canBuildRat(tileLocation)) {
                rc.buildRat(tileLocation);
                lastRoundSinceSpawn = curRound;
                hasBuiltRat = true;
            }
            // Pick up cheese because cheese is delicious
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation)) {
                rc.pickUpCheese(tileLocation);
            }

            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }

            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            UnitType tileType = tileRobot.getType();
            Team tileTeam = tileRobot.getTeam();

            // Anticipate nearby cat
            if (tileType.isCatType() && rc.getGlobalCheese() >= catTrapThreshold) {
                needCatTrap = true;
                catLocation = tileLocation;
                break;
            }

            // Find enemy rat location
            if (enemyRatLocation == null && tileType.isBabyRatType() && tileTeam != myTeam) {
                enemyRatLocation = tileLocation;
                enemyType = tileType;
            }

            if (tileType.isRatKingType() && tileTeam != myTeam) {
                enemyRatLocation = tileLocation;
                enemyType = tileType;
            }
        }

        if (catLocation != null) {
            rc.setIndicatorString("Cat spotted at " + catLocation.x + ", " + catLocation.y);
        }
        // Prioritize trapping over attacking
        // System.out.print(curRound + " " + lastRoundSinceTrap + " ");
        if (needCatTrap == true && catLocation != null && (curRound - lastRoundSinceCatTrap) >= 3) {
            // Lay trap fortress to anticipate nearby cat
            int minDist = 1000000000;
            MapLocation trapLocation = null;
            for (MapInfo tile : nearbyTiles) {
                MapLocation tileLocation = tile.getMapLocation();
                int dist = catLocation.distanceSquaredTo(tileLocation);
                if (rc.canPlaceCatTrap(tileLocation) && dist < minDist) {
                    minDist = dist;
                    trapLocation = tileLocation;
                }
            }
            if (minDist <= maxTrapDistanceSqr && trapLocation != null) {
                rc.placeCatTrap(trapLocation);
                lastRoundSinceCatTrap = curRound;
            }
        }

        // Place rat trap near enemy rat if there is one and there are no cats nearby (prioritize cats)
        if (enemyRatLocation != null && globalCheeseAmount >= ratTrapThreshold && !needCatTrap) {
            int radius = enemyType.isRatKingType() ? 8 : 2;
            int minDist = 1000000000;
            MapLocation trapLocation = null;
            for (MapInfo tile : rc.senseNearbyMapInfos(enemyRatLocation, radius)) {
                MapLocation tileLocation = tile.getMapLocation();
                int dist = enemyRatLocation.distanceSquaredTo(tileLocation);
                if (dist < minDist && rc.canPlaceRatTrap(tileLocation)) {
                    minDist = dist;
                    trapLocation = tileLocation;
                }
            }
            if (trapLocation != null) {
                rc.placeRatTrap(trapLocation);
            }
        }

        // rc.setIndicatorString("Current global cheese: " + globalCheeseAmount);

        if (catLocation != null) {
            // Run away from cat if there is one nearby
            Direction oppToCat = rc.getLocation().directionTo(catLocation).opposite();
            if (rc.canMove(oppToCat)) {
                rc.move(oppToCat);
            } else if (rc.canMove(oppToCat.rotateLeft())) {
                rc.move(oppToCat.rotateLeft());
            } else if (rc.canMove(oppToCat.rotateRight())) {
                rc.move(oppToCat.rotateRight());
            }
        } else if (enemyRatLocation != null) {
            // Move towards enemy rat if there is one nearby
            Direction toEnemyRat = rc.getLocation().directionTo(enemyRatLocation).opposite();
            if (rc.canMove(toEnemyRat)) {
                rc.move(toEnemyRat);
            } else if (rc.canMove(toEnemyRat.rotateLeft())) {
                rc.move(toEnemyRat.rotateLeft());
            } else if (rc.canMove(toEnemyRat.rotateRight())) {
                rc.move(toEnemyRat.rotateRight());
            }
        } else {
            Movement.doRandomMove();
        }
        // if (symmetry == -1 && Clock.getBytecodesLeft() >= 10000) {
        // Symmetry.checkSymmetry();
        // }
    }
}