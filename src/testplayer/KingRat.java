package testplayer;

import java.util.Random;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;
import battlecode.common.Team;
import battlecode.common.UnitType;

public class KingRat extends RobotPlayer {

    public static int catTrapsInBeginning = 10;
    public static int lateGameStartTurn = 1800;
    public static int lateGameReserve = 600; // Late game, reserve this much cheese to allow king rats to live
    
    static int buildRatThreshold = 1100; // Amount of cheese that building a rat is acceptable
    static int portionOnAttack = 1000; // Will spend (Global cheese) / portionOnAttack cheese for an attack
    static int catTrapThreshold = 400; // If sense cat and cheese >= this, spam cat traps
    static int maxTrapDistanceSqr = 4; // Will only place trap at place that's within this distance from cat
    static int lastRoundSinceCatTrap = -100; // Last round we placed a trap
    static int lastRoundSinceSpawn = -100; // Last round we spawned a baby rat
    static int ratTrapThreshold = 600; // Minimum cheese to build rat trap
    static int catTrapDelay = 3; // Minimum rounds between cat traps
    static int ratCostCap = 30; // Maximum rat cost (early game)
    static int lowRatNumber = 30;
    static int midRatNumber = 60;
    static int catTrapsPlaced = 0;
    static Direction curCatTrapDirection = Direction.NORTH;

    private static enum KingState {
        RUN_FROM_RAT, // Save ourself from enemy rat
        RUN_FROM_CAT, // Save ourself from a cat
        NORMAL
    }

    private static KingState state = KingState.NORMAL;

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

        int ratCost = rc.getCurrentRatCost();
        if (ratCost <= lowRatNumber) {
            buildRatThreshold = 400;
        } else if (ratCost <= midRatNumber) {
            buildRatThreshold = 600;
        } else {
            buildRatThreshold = 800;
        }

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

    public static void blockCatWithDirt(MapLocation catLocation) throws GameActionException {
        if (catLocation == null) return;

        MapLocation optimalLocation = null;
        int bestDist = Integer.MAX_VALUE;
        for (MapInfo tile : nearbyTiles){
            int dist = curLocation.distanceSquaredTo(tile.getMapLocation());
            if (dist < 4 || dist > 8) continue;
            if (!rc.canPlaceDirt(tile.getMapLocation())) continue;
            dist = curLocation.distanceSquaredTo(tile.getMapLocation()) + catLocation.distanceSquaredTo(tile.getMapLocation());
            if (dist < bestDist){
                bestDist = dist;
                optimalLocation = tile.getMapLocation();
            }
        }
        if (optimalLocation == null) return;
        rc.setIndicatorDot(optimalLocation, 255, 0, 0);
        rc.placeDirt(optimalLocation);
    }

    public static void run() throws GameActionException {
        updateThresholds();

        // Late game spawning
        if(rc.getRoundNum() >= lateGameStartTurn){
            for (MapInfo tile : nearbyTiles) {
                MapLocation tileLocation = tile.getMapLocation();
                if (rc.canBuildRat(tileLocation) && globalCheeseAmount - rc.getCurrentRatCost() >= lateGameReserve) {
                    rc.buildRat(tileLocation);
                }
            }
        }
        
        switch (state) {
            case KingState.NORMAL -> Normal();
            case KingState.RUN_FROM_CAT -> RunFromCat();
            case KingState.RUN_FROM_RAT -> RunFromRat();
        }

        // Early game defense
        // Try placing cat traps around rat king to defend 
        if (coopStatus && catTrapsPlaced < 16) {
            MapLocation trapLocation1 = rc.getLocation().add(curCatTrapDirection).add(curCatTrapDirection);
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
        writeKingLocation();
    }

    private static void handleMovement(MapLocation catLocation, MapLocation enemyRatLocation) throws GameActionException {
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
        if (enemyRatLocation == null) return;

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
                for (Direction dir : Direction.values()) {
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
        if (placedTrap) return;
        // Try to attack instead
        if (rc.canAttack(enemyRatLocation)) rc.attack(enemyRatLocation);
    }
    
    private static void Normal() throws GameActionException {
        boolean foundEnemyRat = false;
        boolean foundCat = false;

        tryToSpawnRat();
        tryToPickUpCheese();
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();

            if (!rc.canSenseRobotAtLocation(tileLocation))
                continue;

            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            UnitType tileType = tileRobot.getType();
            Team tileTeam = tileRobot.getTeam();

            // Anticipate nearby cat
            if (tileType.isCatType()) {
                foundCat = true;
                break;
            }

            // Find enemy rat location
            if (!foundEnemyRat && tileTeam == myTeam.opponent()) {
                foundEnemyRat = true;
            }
        }

        // Transit NORMAL -> ?

        if (foundCat) state = KingState.RUN_FROM_CAT;
        else if (foundEnemyRat) state = KingState.RUN_FROM_RAT;
        if (state != KingState.NORMAL) return;
        
        // Movement here. Currently, we don't move if not in danger
        handleMovement(null, null);
    }

    private static void RunFromCat() throws GameActionException {
        boolean needCatTrap = false;
        MapLocation catLocation = null;

        // TODO: Spawn baby rat opposite to cat and bait
        tryToSpawnRat();
        tryToPickUpCheese();

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }

            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            UnitType tileType = tileRobot.getType();

            // Anticipate nearby cat
            if (tileType.isCatType()) {
                if (rc.getGlobalCheese() >= catTrapThreshold) needCatTrap = true;
                catLocation = tileLocation;
                break;
            }
        }

        // Transit RUN_FROM_CAT -> ?
        if (catLocation == null) state = KingState.NORMAL;
        if (state != KingState.RUN_FROM_CAT) return;
        
        if (coopStatus && needCatTrap && (curRound - lastRoundSinceCatTrap) >= catTrapDelay) {
            // Lay trap fortress to anticipate nearby cat
            MapLocation trapLocation = nearestCatTrapTo(catLocation);
            if (trapLocation != null) {
                rc.placeCatTrap(trapLocation);
                lastRoundSinceCatTrap = curRound;
            }
        }

        // Block cat, and try to move away
        blockCatWithDirt(catLocation);

        handleMovement(catLocation, null);
    }

    private static void RunFromRat() throws GameActionException {
        boolean foundCat = false;
        MapLocation enemyRatLocation = null;
        UnitType enemyType = null;

        tryToSpawnRat();
        tryToPickUpCheese();

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }

            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            UnitType tileType = tileRobot.getType();
            Team tileTeam = tileRobot.getTeam();

            // Anticipate nearby cat
            if (tileType.isCatType()) {
                foundCat = true;
                break;
            }

            // Find enemy rat location
            if (enemyRatLocation == null && tileType.isBabyRatType() && tileTeam == myTeam.opponent()) {
                enemyRatLocation = tileLocation;
                enemyType = tileType;
            }

            if (tileType.isRatKingType() && tileTeam == myTeam.opponent()) {
                enemyRatLocation = tileLocation;
                enemyType = tileType;
            }
        }

        handleEnemy(enemyRatLocation, enemyType);

        // Transit RUN_FROM_RAT -> ?
        if (foundCat) state = KingState.RUN_FROM_CAT;
        else if (enemyRatLocation == null) state = KingState.NORMAL;

        if (state != KingState.RUN_FROM_RAT) return;

        // Movement here
        handleMovement(null, enemyRatLocation);
    }

    // Returns nearest square to cat we can build cat trap on. Return null if distance >= maxTrapDist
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

        if(minDist > maxTrapDistanceSqr) closestTrapPosition = null;
        return closestTrapPosition;
    }

    private static void tryToSpawnRat() throws GameActionException {
        int spawnPosition = getSpawnPosition();
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            // Build rat if we're rich
            // Slightly controlled reproduction because we are not animals
            if (checkSpotForRatSpawn(tileLocation, spawnPosition)) {
                rc.buildRat(tileLocation);
                lastRoundSinceSpawn = curRound;
                return;
            }
        }
    }

    private static void tryToPickUpCheese() throws GameActionException {
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation)) {
                rc.pickUpCheese(tileLocation);
            }
        }
    }

    private static boolean checkSpotForRatSpawn(MapLocation tileLocation, int spawnPosition) throws GameActionException {
        return globalCheeseAmount >= buildRatThreshold
                    && checkPosition(tileLocation, spawnPosition) && rc.canBuildRat(tileLocation) && rc.getCurrentRatCost() <= ratCostCap;
    }
}