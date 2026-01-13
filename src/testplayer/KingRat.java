package testplayer;

import java.util.Random;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.Message;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    static int buildRatThreshold = 1100; // Amount of cheese that building a rat is acceptable
    static int portionOnAttack = 1000; // Will spend (Global cheese) / portionOnAttack cheese for an attack
    static int catTrapThreshold = 400; // If sense cat and cheese >= this, spam cat traps
    static int maxTrapDistanceSqr = 4; // Will only place trap at place that's within this distance from cat
    static int lastRoundSinceCatTrap = -100; // Last round we placed a trap
    static int lastRoundSinceSpawn = -100; // Last round we spawned a baby rat
    static int ratTrapThreshold = 600; // Minimum cheese to build rat trap
    static int catTrapDelay = 3; // Minimum rounds between cat traps
    static int ratCostCap = 30; // Maximum rat cost (early game)
    static int buildDefendingRatThresh = 200;
    static int lowRatNumber = 30;
    static int midRatNumber = 60;
    static int catTrapsPlaced = 0;
    static Direction curCatTrapDirection = Direction.NORTH;

    public static Random rng = new Random(6767);

    // Positional spawn rates to avoid spawning too many rats on one side
    static int aboveSpawnRate = 25, belowSpawnRate = 25, leftSpawnRate = 25, rightSpawnRate = 25;

    static int lowHealth = 150, mediumHealth = 300;

    private static int getSpawnPosition() throws GameActionException {
        int pick = rng.nextInt(100);
        // rc.setIndicatorString("Current pick: " + pick);
        if (pick < aboveSpawnRate) {
            return 0; // Above
        } else if (pick < aboveSpawnRate + belowSpawnRate) {
            return 1; // Below
        } else if (pick < aboveSpawnRate + belowSpawnRate + leftSpawnRate) {
            return 2; // Left
        } else {
            return 3; // Right
        }
    }

    private static boolean checkPosition(MapLocation loc, int spawnPosition) throws GameActionException {
        switch (spawnPosition) {
            case 0: // Above
                return loc.y > curLocation.y;
            case 1: // Below
                return loc.y < curLocation.y;
            case 2: // Left
                return loc.x < curLocation.x;
            case 3: // Right
                return loc.x > curLocation.x;
            default:
                return false;
        }
    }

    private static void updateThresholds() throws GameActionException {
        rng = new Random(curLocation.x * 36 + curLocation.y * 63 + turnCount * 67);

        // Divide the map into 9 sections and adjust spawn rates accordingly
        if (curLocation.x < mapWidth / 3 && curLocation.y > 2 * mapHeight / 3) { // Top-left
            aboveSpawnRate = 10;
            leftSpawnRate = 10;
            belowSpawnRate = 40;
            rightSpawnRate = 40;
        } else if (curLocation.x > 2 * mapWidth / 3 && curLocation.y > 2 * mapHeight / 3) { // Top-right
            aboveSpawnRate = 10;
            rightSpawnRate = 10;
            belowSpawnRate = 40;
            leftSpawnRate = 40;
        } else if (curLocation.x < mapWidth / 3 && curLocation.y < mapHeight / 3) { // Bottom-left
            belowSpawnRate = 10;
            leftSpawnRate = 10;
            aboveSpawnRate = 40;
            rightSpawnRate = 40;
        } else if (curLocation.x > 2 * mapWidth / 3 && curLocation.y < mapHeight / 3) { // Bottom-right
            belowSpawnRate = 10;
            rightSpawnRate = 10;
            aboveSpawnRate = 40;
            leftSpawnRate = 40;
        } else if (curLocation.x < mapWidth / 3) { // Middle-left
            leftSpawnRate = 13;
            aboveSpawnRate = 29;
            belowSpawnRate = 29;
            rightSpawnRate = 29;
        } else if (curLocation.x > 2 * mapWidth / 3) { // Middle-right
            rightSpawnRate = 13;
            aboveSpawnRate = 29;
            belowSpawnRate = 29;
            leftSpawnRate = 29;
        } else if (curLocation.y > 2 * mapHeight / 3) { // Middle-top
            aboveSpawnRate = 13;
            leftSpawnRate = 29;
            rightSpawnRate = 29;
            belowSpawnRate = 29;
        } else if (curLocation.y < mapHeight / 3) { // Middle-bottom
            belowSpawnRate = 13;
            leftSpawnRate = 29;
            rightSpawnRate = 29;
            aboveSpawnRate = 29;
        } else { // Center
            aboveSpawnRate = 25;
            belowSpawnRate = 25;
            leftSpawnRate = 25;
            rightSpawnRate = 25;
        }

        // Build more mid-game to explode
        if (midGameThresh > curRound && curRound > earlyGameThresh) {
            buildRatThreshold = 750;
            ratCostCap = 100;
        } else if (curRound > midGameThresh) {
            ratCostCap = 150;
        }

        if (currentRatCost <= lowRatNumber) {
            if (currentRatCost == 10) {
                buildRatThreshold = 0;
            } else {
                buildRatThreshold = 400;
            }
        } else if (currentRatCost <= midRatNumber) {
            // if (curRound <= earlyGameThresh)
            // buildRatThreshold = Math.min(buildRatThreshold, 800);
            // else
            // buildRatThreshold = Math.min(buildRatThreshold, 600);
            buildRatThreshold = 600;
        } else {
            buildRatThreshold = 800;
        }

        // rc.setIndicatorString("Spawn rate is: " + aboveSpawnRate + ", " +
        // belowSpawnRate + ", " + leftSpawnRate + ", " + rightSpawnRate);

        int health = rc.getHealth();
        if (health <= lowHealth) {
            ratTrapThreshold = 300;
            catTrapThreshold = 300;
            catTrapDelay = 0;
        } else if (health <= mediumHealth) {
            ratTrapThreshold = 500;
            catTrapThreshold = 350;
            catTrapDelay = 1;
        } else {
            ratTrapThreshold = 700;
            catTrapThreshold = 400;
            catTrapDelay = 3;
        }
    }

    private static void updateSymmetryBroken() throws GameActionException {
        for (Message message : nearbySqueaks) {
            int value = message.getBytes();
            if (value > 10)
                continue;
            System.out.println(value);
            if ((readGlobalArray(63 + 0, 63 + 0) == 0) && (value & 1) != 0) {
                writeGlobalArray(63 + 0, 63 + 0, 1);
                System.out.println("King received broken symmetry 0");
            }
            if ((readGlobalArray(63 + 1, 63 + 1) == 0) && (value & 2) != 0) {
                writeGlobalArray(63 + 1, 63 + 1, 1);
                System.out.println("King received broken symmetry 1");
            }
            if ((readGlobalArray(63 + 2, 63 + 2) == 0) && (value & 4) != 0) {
                writeGlobalArray(63 + 2, 63 + 2, 1);
                System.out.println("King received broken symmetry 2");
            }
        }
    }

    private static void updateEnemyKingLocation() throws GameActionException {
        for (Message message : nearbySqueaks) {
            int value = message.getBytes();
            if (value <= 9)
                continue;
            System.out.println(value);
            MapLocation enemyKingLocation = decodeEnemyLocation(value);
            int writeValue = enemyKingLocation.x * 60 + enemyKingLocation.y;
            writeGlobalArray(67, 78, writeValue);
            if (!hasFoundEnemyKingGlobally())
                writeGlobalArray(66, 66, 1);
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

    // Currently useless function that evaluates how good a rat trap would be at a
    // location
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

    public static void blockCatWithDirt(MapLocation catLocation) throws GameActionException {
        if (catLocation == null)
            return;

        MapLocation optimalLocation = null;
        int bestDist = Integer.MAX_VALUE;
        for (MapInfo tile : nearbyTiles) {
            int dist = curLocation.distanceSquaredTo(tile.getMapLocation());
            if (dist < 4 || dist > 8)
                continue;
            if (!rc.canPlaceDirt(tile.getMapLocation()))
                continue;
            dist = curLocation.distanceSquaredTo(tile.getMapLocation())
                    + catLocation.distanceSquaredTo(tile.getMapLocation());
            if (dist < bestDist) {
                bestDist = dist;
                optimalLocation = tile.getMapLocation();
            }
        }
        if (optimalLocation == null)
            return;
        rc.setIndicatorDot(optimalLocation, 255, 0, 0);
        rc.placeDirt(optimalLocation);
    }

    public static void run() throws GameActionException {
        // update symmetry
        if (symmetry == -1) {
            SymmetryManager.fetchSymmetry();
        }

        updateThresholds();
        updateSymmetryBroken();
        updateEnemyKingLocation();

        boolean needCatTrap = false;
        MapLocation enemyRatLocation = null;
        MapLocation catLocation = null;
        boolean hasBuiltRat = false;
        UnitType enemyType = null;

        int spawnPosition = getSpawnPosition();

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            // Build rat if we're rich
            // Slightly controlled reproduction because we are not animals
            if (hasBuiltRat == false && globalCheeseAmount >= buildRatThreshold
                    && checkPosition(tileLocation, spawnPosition) && rc.canBuildRat(tileLocation)
                    && currentRatCost <= ratCostCap) {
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

        // Prioritize trapping over attacking
        if (coopStatus == true && needCatTrap == true && catLocation != null
                && (curRound - lastRoundSinceCatTrap) >= catTrapDelay) {
            // Lay trap fortress to anticipate nearby cat
            MapLocation trapLocation = nearestCatTrapTo(catLocation);
            if (trapLocation != null && rc.canPlaceCatTrap(trapLocation)) {
                rc.placeCatTrap(trapLocation);
                lastRoundSinceCatTrap = curRound;
            }
        }

        // Try placing cat traps around rat king to defend
        if (coopStatus == true && catTrapsPlaced < 8) {
            MapLocation trapLocation1 = curLocation.add(curCatTrapDirection).add(curCatTrapDirection);

            // rc.setIndicatorString("Trying trap location " + trapLocation1.x + ", " +
            // trapLocation1.y + " Current direction is " + curCatTrapDirection);
            if (rc.canPlaceCatTrap(trapLocation1)) {
                rc.placeCatTrap(trapLocation1);
                catTrapsPlaced++;
            } else {
                MapLocation trapLocation2 = trapLocation1.add(curCatTrapDirection);
                if (rc.canPlaceCatTrap(trapLocation2)) {
                    rc.placeCatTrap(trapLocation2);
                    catTrapsPlaced++;
                }
            }
            curCatTrapDirection = curCatTrapDirection.rotateLeft();
        }

        // Place rat trap near enemy rat if there is one and there are no cats nearby
        handleEnemy(enemyRatLocation, enemyType);

        blockCatWithDirt(catLocation);

        // Finally, handle movement
        handleMovement(catLocation, enemyRatLocation);

        rc.setIndicatorString(
                "Current global cheese: " + rc.getGlobalCheese() + " Current rat cost is " + currentRatCost);
        // if (hasFoundEnemyKingGlobally()) {
        // MapLocation enemyLocation = getEnemyKingLocation();
        // rc.setIndicatorString("Enemy king location is " + enemyLocation.x + ", " +
        // enemyLocation.y);
        // }
        // rc.setIndicatorString("Hasfoundenemy king " + readGlobalArray(66, 66));
        writeKingLocation();
    }

    private static void handleMovement(MapLocation catLocation, MapLocation enemyRatLocation)
            throws GameActionException {
        if (catLocation != null) {
            // Run away from cat if there is one nearby
            Direction oppToCat = rc.getLocation().directionTo(catLocation).opposite();
            if (rc.canMove(oppToCat)) {
                move(oppToCat, true);
            } else if (rc.canMove(oppToCat.rotateLeft())) {
                move(oppToCat.rotateLeft(), true);
            } else if (rc.canMove(oppToCat.rotateRight())) {
                move(oppToCat.rotateRight(), true);
            }
        } else if (enemyRatLocation != null) {
            // Move towards enemy rat if there is one nearby
            Direction toEnemyRat = rc.getLocation().directionTo(enemyRatLocation).opposite();
            if (rc.canMove(toEnemyRat)) {
                move(toEnemyRat, true);
            } else if (rc.canMove(toEnemyRat.rotateLeft())) {
                move(toEnemyRat.rotateLeft(), true);
            } else if (rc.canMove(toEnemyRat.rotateRight())) {
                move(toEnemyRat.rotateRight(), true);
            } else if (rc.canMove(toEnemyRat.rotateLeft().rotateLeft())) {
                move(toEnemyRat.rotateLeft().rotateLeft(), true);
            } else if (rc.canMove(toEnemyRat.rotateRight().rotateRight())) {
                move(toEnemyRat.rotateRight().rotateRight(), true);
            }
        } else {
            // Movement.doRandomMove();
        }
    }

    private static void handleEnemy(MapLocation enemyRatLocation, UnitType enemyType) throws GameActionException {
        if (enemyRatLocation == null)
            return;

        if (enemyType.isBabyRatType()) {
            if (globalCheeseAmount - currentRatCost >= buildDefendingRatThresh) {
                // rc.setIndicatorString("Enemy baby rat at " + enemyRatLocation.x + ", " +
                // enemyRatLocation.y);
                MapLocation spawnLocation = null;
                for (Direction dir : directions) {
                    MapLocation tileLocation = enemyRatLocation.add(dir);
                    if (rc.canBuildRat(tileLocation) && !isWithinSight(tileLocation, enemyRatLocation,
                            rc.senseRobotAtLocation(enemyRatLocation).getDirection())) {
                        spawnLocation = tileLocation;
                        break;
                    }
                }
                if (spawnLocation != null) {
                    rc.setIndicatorString("Spawn at " + spawnLocation.x + ", " + spawnLocation.y);
                    rc.turn(spawnLocation.directionTo(enemyRatLocation));
                    rc.buildRat(spawnLocation);
                } else {
                    rc.setIndicatorString("Spawn at " + null);
                }
            }
        }

        // Try placing trap
        boolean placedTrap = false;
        if (globalCheeseAmount >= ratTrapThreshold) {
            // Try to place trap
            if (enemyType.isRatKingType()) {
                MapLocation trapLocation = nearestRatTrapTo(enemyRatLocation, 8);
                if (trapLocation != null) {
                    rc.placeRatTrap(trapLocation);
                    placedTrap = true;
                }
            } else {
                int minDist = 1000000;
                MapLocation trapLocation = null;
                // Find the trap placement closest to the king (more optimal i guess)
                for (Direction dir : directions) {
                    MapLocation tileLocation = enemyRatLocation.add(dir);
                    int dist = tileLocation.distanceSquaredTo(curLocation);
                    if (rc.canPlaceRatTrap(tileLocation) && dist < minDist) {
                        minDist = dist;
                        trapLocation = tileLocation;
                    }
                }
                if (trapLocation != null) {
                    rc.placeRatTrap(trapLocation);
                    placedTrap = true;
                }
            }
        }

        // Placed trap, can't do anything else
        if (placedTrap)
            return;
        // Try to attack instead
        if (rc.canAttack(enemyRatLocation))
            rc.attack(enemyRatLocation);
    }

    // Returns nearest square to cat we can build cat trap on. Return null if
    // distance >= maxTrapDist
    private static MapLocation nearestCatTrapTo(MapLocation referenceLocation) {
        int minDist = 1000000000;
        MapLocation closestTrapPosition = null;
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            int tileDist = tileLocation.distanceSquaredTo(referenceLocation);
            if (minDist > tileDist && rc.canPlaceCatTrap(tileLocation)) {
                minDist = tileDist;
                closestTrapPosition = tileLocation;
            }
        }

        if (minDist > maxTrapDistanceSqr)
            closestTrapPosition = null;
        return closestTrapPosition;
    }
}