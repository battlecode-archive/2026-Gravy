package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.Message;
import battlecode.common.RobotInfo;
import battlecode.common.TrapType;

public class BabyRat extends RobotPlayer {

    // Thresholds:
    public static int cheeseReturnThresh; // Amount of cheese to collect before returning to king = A + (dist to king) /
                                          // B
    public static int ratTrapThreshold = 700;
    public static int cheeseReturnThreshA = 40;
    public static int cheeseReturnThreshB = 5;
    public static int baitingDistance = 36;
    public static int minRoundsBetweenTraps = 1;
    public static int breakDirtThresh = 800;
    public static int hypercheese = 140; // Above this much cheese, RETURN, don't do anything else.

    private static RatState ratStatus = RatState.SEARCHING;
    private static RatState originalState = RatState.SEARCHING;

    public static enum RatState {
        SEARCHING,
        RETURNING,
        CAMPING,
        ATTACKING,
        BAITING,
        AGGRESSIVE
    }

    private static MapLocation targetCheeseLocation = null;
    private static MapLocation targetLocation = null;

    // RATNAPPING values
    private static int turnsCarrying = 0;

    // SEARCHING values

    // RETURNING values
    private static boolean isReturningSymmetry = false;
    // CAMPING values
    public static int campTrapRadiusSqr; // If camp is this distance from center, place traps there. Init at RobotPlayer
    private static boolean gettingCheese = false;
    private static MapLocation cheeseCampLocation = null;
    private static MapLocation campingPosition = null;
    private static boolean isReturningToCamp = false;
    private static boolean isScoutingNearby = false;
    private static int scoutingTurns = 0;

    // ATTACKING values
    private static boolean comingToEnemyKing = false;
    private static boolean FoundEnemyKing = false;
    private static MapLocation enemyKingLocation = null;
    private static int lastRoundSinceRatTrap = -100;

    // BAITING values
    private static MapLocation baitCatLocation = null;
    private static boolean hasCatLookedAtMeAndGetRizzedByMyGlowingSqueak = false;
    private static int turnsCatDidNotGetRizzedAndILostAllMyAura = 0;

    // AGGRESSIVE values
    private static int targetIndex = -1;
    private static boolean hasGoneToSymLoc = false;
    private static int turnsMovingToTarget = 0;

    public static void init() {
        if (symmetry == -1)
            originalState = RatState.SEARCHING;
        else {
            if (myId % 2 == 0)
                originalState = RatState.AGGRESSIVE;
            else
                originalState = RatState.SEARCHING;
        }
        ratStatus = originalState;
    }

    public static void run() throws GameActionException {
        rc.setIndicatorString("Current state: " + ratStatus);
        // The further the rat is from the king, the more cheese it will try to collect
        // before
        cheeseReturnThresh = Math.min(cheeseReturnThreshA + distanceToKing() / cheeseReturnThreshB, 120);
        if (symmetry != -1 && originalState == RatState.SEARCHING) {
            if (myId % 2 == 0) {
                originalState = RatState.AGGRESSIVE;
                if (ratStatus == RatState.SEARCHING)
                    ratStatus = RatState.AGGRESSIVE;
            }
        }
        // rc.setIndicatorString("Cheese return threshold is " + cheeseReturnThresh + "
        // Current raw cheese amount is " + rawCheeseAmount);
        kingRatLocation = updateKingRatLocation();
        if (rc.getCarrying() != null) {
            turnsCarrying++;
            if (willThrowRat()) {
                rc.throwRat();
            }
        }

        // The functions also contain transitions
        switch (ratStatus) {
            case RatState.SEARCHING -> Searching();
            case RatState.RETURNING -> Returning();
            case RatState.CAMPING -> {
                rc.setIndicatorDot(rc.getLocation(), 255, 0, 0);
                Camping();
            }
            case RatState.ATTACKING -> Attacking();
            case RatState.BAITING -> Baiting();
            case RatState.AGGRESSIVE -> Aggressive();
        }

        if (symmetry == -1)
            Symmetry.checkSymmetry();
    }

    private static int distanceToKing() throws GameActionException {
        MapLocation kingLocation = updateKingRatLocation();
        if (kingLocation == null) {
            return 1000000;
        }
        return rc.getLocation().distanceSquaredTo(kingLocation);
    }

    private static boolean isCatNearby() throws GameActionException {
        for (MapInfo tile : nearbyTiles) {
            if (!rc.canSenseRobotAtLocation(tile.getMapLocation())) {
                continue;
            }
            MapLocation tileLocation = tile.getMapLocation();
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isCatType() && tileLocation.distanceSquaredTo(rc.getLocation()) <= 16) {
                return true;
            }
        }
        return false;
    }

    private static MapLocation isEnemyKingNearby() throws GameActionException {
        if (nearbySqueaks.length > 0) {
            if (!FoundEnemyKing) {
                for (Message msg : nearbySqueaks) {
                    if (msg.getBytes() == 67) {
                        MapLocation callerPos = msg.getSource();
                        Direction toCaller = curLocation.directionTo(callerPos);
                        if (rc.canTurn())
                            rc.turn(toCaller);
                        if (rc.canMove(toCaller))
                            move(toCaller);
                        comingToEnemyKing = true;
                        break;
                    }
                }
            }
        }
        int minDist = 1000000;
        MapLocation nearestKing = null;
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isRatKingType() && tileRobot.getTeam() != myTeam) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (dist < minDist) {
                    minDist = dist;
                    nearestKing = tileLocation;
                }
                FoundEnemyKing = true;
                comingToEnemyKing = false;
            }
        }
        return nearestKing;
    }

    private static MapLocation findCampPosition(MapLocation cheeseMineLocation) throws GameActionException {
        System.out.println("Finding camp position near cheese at: " + cheeseMineLocation.x + ", "
                + cheeseMineLocation.y);
        // Manually check 4 positions around the cheese mine
        int countRats = 4;
        boolean aboveClear = false, belowClear = false, leftClear = false, rightClear = false;

        MapLocation above = new MapLocation(cheeseMineLocation.x, cheeseMineLocation.y + 1);
        if (rc.canSenseLocation(above) && !rc.canSenseRobotAtLocation(above)) {
            countRats--;
            aboveClear = true;
        }

        MapLocation below = new MapLocation(cheeseMineLocation.x, cheeseMineLocation.y - 1);
        if (rc.canSenseLocation(below) && !rc.canSenseRobotAtLocation(below)) {
            countRats--;
            belowClear = true;
        }

        MapLocation left = new MapLocation(cheeseMineLocation.x - 1, cheeseMineLocation.y);
        if (rc.canSenseLocation(left) && !rc.canSenseRobotAtLocation(left)) {
            countRats--;
            leftClear = true;
        }

        MapLocation right = new MapLocation(cheeseMineLocation.x + 1, cheeseMineLocation.y);
        if (rc.canSenseLocation(right) && !rc.canSenseRobotAtLocation(right)) {
            countRats--;
            rightClear = true;
        }

        if (countRats >= 1)
            return null;

        if (aboveClear) {
            return above;
        } else if (belowClear) {
            return below;
        } else if (leftClear) {
            return left;
        } else if (rightClear) {
            return right;
        }
        return null;
    }

    private static boolean isWithinSight(MapLocation curLocation, MapLocation enemyLocation, Direction enemyDirection) {
        if (curLocation.distanceSquaredTo(enemyLocation) > 20)
            return false;

        Direction dirToCur = enemyLocation.directionTo(curLocation);
        if (dirToCur == null)
            return false;

        return dirToCur == enemyDirection
                || dirToCur == enemyDirection.rotateLeft()
                || dirToCur == enemyDirection.rotateRight();
    }

    // Check if there is an ally within throwing range
    private static boolean isGoodThrowingAngle() throws GameActionException {
        Direction dir = rc.getDirection();
        MapLocation loc = rc.getLocation().add(dir);
        MapInfo check1 = rc.senseMapInfo(loc);
        if (check1.isPassable() && !rc.canSenseRobotAtLocation(loc)){
            while (true) {
                loc = loc.add(dir);
                if (!rc.canSenseLocation(loc)) break;
                MapInfo tile = rc.senseMapInfo(loc);
                if (!tile.isPassable()){
                    return true;
                }
                if (rc.canSenseRobotAtLocation(loc)) {
                    RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                    if (locInfo.getTeam() == myTeam) {
                        return false;
                    } else {
                        return true;
                    }
                }
            }
        }
        
        dir = dir.rotateLeft();
        loc = rc.getLocation().add(dir);
        check1 = rc.senseMapInfo(loc);
        if (check1.isPassable() && !rc.canSenseRobotAtLocation(loc)){
           while (true) {
                loc = loc.add(dir);
                if (!rc.canSenseLocation(loc)) break;
                MapInfo tile = rc.senseMapInfo(loc);
                if (!tile.isPassable()){
                    if (rc.canTurn()){
                        rc.turn(dir);
                        Movement.fixDir = dir;
                        return true;
                    }
                }
                if (rc.canSenseRobotAtLocation(loc)) {
                    RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                    if (locInfo.getTeam() == myTeam) {
                        return false;
                    } else {
                        if (rc.canTurn()){
                            rc.turn(dir);
                            Movement.fixDir = dir;
                            return true;
                        }
                    }
                }
            }
        }
 
        dir = dir.rotateRight().rotateRight();
        loc = rc.getLocation().add(dir);
        check1 = rc.senseMapInfo(loc);
        if (check1.isPassable() && !rc.canSenseRobotAtLocation(loc)){
           while (true) {
                loc = loc.add(dir);
                if (!rc.canSenseLocation(loc)) break;
                MapInfo tile = rc.senseMapInfo(loc);
                if (!tile.isPassable()){
                    if (rc.canTurn()){
                        rc.turn(dir);
                        Movement.fixDir = dir;
                        return true;
                    }
                }
                if (rc.canSenseRobotAtLocation(loc)) {
                    RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                    if (locInfo.getTeam() == myTeam) {
                        return false;
                    } else {
                        if (rc.canTurn()){
                            rc.turn(dir);
                            Movement.fixDir = dir;
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    private static boolean willThrowRat() throws GameActionException {
        if (!rc.canThrowRat())
            return false;
        if (turnsCarrying >= 9) {
            return true;
        } else {
            if (isGoodThrowingAngle())
                return true;
            else
                return false;
        }
    }

    // Try to attack and trap nearby enemy baby rats & cats
    private static void tryAttackingEnemies() throws GameActionException {

        MapLocation closestEnemyLocation = null, catLocation = null;
        RobotInfo enemyInfo = null;
        int minBabyDist = 1000000, minCatDist = 1000000;

        curLocation = rc.getLocation();

        // Find nearest enemy

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isBabyRatType() && tileRobot.getTeam() != myTeam) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (dist <= 8 && dist < minBabyDist) {
                    closestEnemyLocation = tileLocation;
                    enemyInfo = tileRobot;
                    minBabyDist = dist;
                }
            } else if (tileRobot.getType().isCatType()) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (dist < minCatDist) {
                    catLocation = tileLocation;
                    minCatDist = dist;
                }
            }
        }

        // boolean hasStrafed = false;

        if (closestEnemyLocation != null) {
            // rc.setIndicatorString("I see an enemy rat at " + closestEnemyLocation.x + ","
            // + closestEnemyLocation.y);
            Direction enemyDirection = enemyInfo.getDirection();

            // Prioritize throwing over trapping

            // Try strafing
            if (rc.isMovementReady()) {
                // Not next to our rat
                if (curLocation.distanceSquaredTo(closestEnemyLocation) > 2) {
                    Direction dirToEnemy = curLocation.directionTo(closestEnemyLocation);
                    // Try moving in the direction where there is no enemy
                    Direction moveDirection = dirToEnemy;
                    for (Direction dir : new Direction[] { dirToEnemy.rotateLeft(), dirToEnemy,
                            dirToEnemy.rotateRight() }) {
                        MapLocation newLocation = curLocation.add(dir);
                        if (rc.canMove(dir) && !isWithinSight(newLocation, closestEnemyLocation, enemyDirection)) {
                            moveDirection = dir;
                            break;
                        }
                    }
                    // rc.setIndicatorString("I see an enemy rat at " + closestEnemyLocation.x + ",
                    // "
                    // + closestEnemyLocation.y + "and strafing in direction " + moveDirection);
                    if (rc.canMove(moveDirection))
                        move(moveDirection);
                } else {
                    if (isWithinSight(curLocation, closestEnemyLocation, enemyDirection)) {
                        Direction moveDirection = null;
                        for (Direction dir : directions) {
                            MapLocation newLocation = curLocation.add(dir);
                            if (rc.canMove(dir) && !isWithinSight(newLocation, closestEnemyLocation, enemyDirection)
                                    && newLocation.distanceSquaredTo(closestEnemyLocation) <= 2) {
                                moveDirection = dir;
                                break;
                            }
                        }
                        if (moveDirection != null && rc.canMove(moveDirection)) {
                            // rc.setIndicatorString("I see an enemy rat at " + closestEnemyLocation.x + ",
                            // "
                            // + closestEnemyLocation.y + "and strafing in direction " + moveDirection);
                            move(moveDirection);
                        }
                    }
                }
            }

            // If strafing didn't work out
            // if (rc.isMovementReady()) {
            // BugNavigator.moveTo(closestEnemyLocation, true);
            // }

            // Try attacking & throwing if enemy rat is close
            curLocation = rc.getLocation();
            Direction dirToEnemy = curLocation.directionTo(closestEnemyLocation);
            if (!rc.canSenseLocation(closestEnemyLocation) && rc.canTurn() && rc.getDirection() != dirToEnemy) {
                rc.turn(dirToEnemy);
            }

            if (curLocation.distanceSquaredTo(closestEnemyLocation) <= 2) {
                if (rc.canCarryRat(closestEnemyLocation)) {
                    rc.carryRat(closestEnemyLocation);
                    turnsCarrying = 0;
                    if (rc.canThrowRat() && willThrowRat()) {
                        rc.throwRat();
                        turnsCarrying = 0;
                    }
                }
            }

            // Try to trap if possible
            if (allCheeseAmount >= ratTrapThreshold && curRound - lastRoundSinceRatTrap >= minRoundsBetweenTraps) {
                for (Direction dir : directions) {
                    MapLocation trapLocation = closestEnemyLocation.add(dir);
                    if (rc.canPlaceRatTrap(trapLocation)) {
                        rc.placeRatTrap(trapLocation);
                        lastRoundSinceRatTrap = curRound;
                        break;
                    }
                }
            }

            if (rc.canAttack(closestEnemyLocation)) {
                rc.attack(closestEnemyLocation);
            }
        }

        if (catLocation != null && rc.canAttack(catLocation)) {
            rc.attack(catLocation);
        }
    }

    private static MapLocation updateKingRatLocation() throws GameActionException {
        // Read king rat location from shared array
        int kingValue = readGlobalArray(3, 14);
        int kingX = kingValue / 60;
        int kingY = kingValue % 60;
        return new MapLocation(kingX, kingY);
    }

    private static void Searching() throws GameActionException {

        // If there is no cheese at target anymore, reset targetCheeseLocation
        if (targetCheeseLocation != null) {
            if (rc.canSenseLocation(targetCheeseLocation)) {
                MapInfo tileInfo = rc.senseMapInfo(targetCheeseLocation);
                if (tileInfo.getCheeseAmount() == 0) {
                    targetCheeseLocation = null;
                }
            }
        }

        // Pick up cheese at targetCheeseLocation and reset to null
        if (targetCheeseLocation != null && rc.canPickUpCheese(targetCheeseLocation)) {
            rc.pickUpCheese(targetCheeseLocation);
            targetCheeseLocation = null;
        }

        // Look for cheese mines to camp at
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.hasCheeseMine()) {
                campingPosition = findCampPosition(tileLocation);
                if (campingPosition != null) {
                    gettingCheese = false;
                    isReturningToCamp = true;
                    cheeseCampLocation = tileLocation;
                    targetCheeseLocation = null;
                    scoutingTurns = 0;
                    isScoutingNearby = false;
                    break;
                }
            }
            if (tile.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(tileLocation)) {
                    rc.pickUpCheese(tileLocation);
                } else if (targetCheeseLocation == null) {
                    targetCheeseLocation = tileLocation;
                }
            }
        }

        tryAttackingEnemies();

        if (targetCheeseLocation == null) {
            boolean breakDirt = allCheeseAmount > breakDirtThresh;
            Movement.doRandomMove(breakDirt);
        } else {
            BugNavigator.moveTo(targetCheeseLocation, true);
        }

        curLocation = rc.getLocation();

        // Transit SEARCHING -> ?
        boolean hasFoundSymmetryGlobally = Symmetry.hasFoundSymmetryGlobally();

        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese)
            ratStatus = RatState.RETURNING;
        // Bait cat away from king
        else if (isCatNearby() && distanceToKing() >= baitingDistance) {
            ratStatus = RatState.BAITING;
            hasCatLookedAtMeAndGetRizzedByMyGlowingSqueak = false;
            turnsCatDidNotGetRizzedAndILostAllMyAura = 0;
        }
        // Carrying too much cheese, return to king
        else if (rawCheeseAmount >= cheeseReturnThresh || (symmetry != -1 && !hasFoundSymmetryGlobally)) {
            if (symmetry != -1 && !hasFoundSymmetryGlobally)
                isReturningSymmetry = true;
            ratStatus = RatState.RETURNING;
        } else if (campingPosition != null)
            ratStatus = RatState.CAMPING; // Camp at mine
        // Found enemy king, start attacking
        else if (isEnemyKingNearby() != null)
            ratStatus = RatState.ATTACKING;
    }

    private static void Returning() throws GameActionException {
        kingRatLocation = updateKingRatLocation();

        // Try collecting cheese along the way
        for (MapInfo tile : nearbyTiles) {
            if (tile.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(tile.getMapLocation())) {
                    rc.pickUpCheese(tile.getMapLocation());
                    break;
                }
            }
        }

        Direction toKingRat = curLocation.directionTo(kingRatLocation);
        if (curLocation.distanceSquaredTo(kingRatLocation) <= 8 && rc.getDirection() != toKingRat && rc.canTurn()) {
            rc.turn(toKingRat);
        }
        boolean transferedCheese = false, transferedSymmetry = false;
        if (!isReturningSymmetry) {
            if (rc.canTransferCheese(kingRatLocation, rawCheeseAmount)) {
                rc.transferCheese(kingRatLocation, rawCheeseAmount);
                if (!Symmetry.hasFoundSymmetryGlobally()) {
                    int symSqueak = Symmetry.writeBrokenSymmetry();
                    if (symSqueak > 0)
                        rc.squeak(symSqueak);
                }

                transferedCheese = true;
                gettingCheese = false;
                targetCheeseLocation = null;
                campingPosition = null;
                cheeseCampLocation = null;
                isReturningToCamp = false;
                isScoutingNearby = false;
                scoutingTurns = 0;
            }
        } else {
            if (curLocation.distanceSquaredTo(kingRatLocation) <= 16) {
                if (!Symmetry.hasFoundSymmetryGlobally()) {
                    int symSqueak = Symmetry.writeBrokenSymmetry();
                    if (symSqueak > 0)
                        rc.squeak(symSqueak);
                    transferedSymmetry = true;
                    gettingCheese = false;
                    targetCheeseLocation = null;
                    campingPosition = null;
                    cheeseCampLocation = null;
                    isReturningToCamp = false;
                    isScoutingNearby = false;
                    scoutingTurns = 0;
                }
            }
        }
        if (isReturningSymmetry && Symmetry.hasFoundSymmetryGlobally()) {
            transferedSymmetry = true;
        }

        rc.setIndicatorDot(rc.getLocation(), 0, 255, 0);
        // rc.setIndicatorString("returning to king at " + kingRatLocation.x + ", " +
        // kingRatLocation.y);
        BugNavigator.moveTo(kingRatLocation, true);

        tryAttackingEnemies();

        // Transit RETURNING -> ?
        boolean transitionedToBait = false;
        if (rc.getRawCheese() < hypercheese) {
            // DO NOT BAIT CAT OVER TO OUR HOME, except when we have a fuck ton of cheese
            if (isCatNearby() && distanceToKing() >= baitingDistance) {
                ratStatus = RatState.BAITING;
                hasCatLookedAtMeAndGetRizzedByMyGlowingSqueak = false;
                turnsCatDidNotGetRizzedAndILostAllMyAura = 0;
                transitionedToBait = true;
            }
        }
        // Transfered, or cannot find king rat location (lmao get orphaned), switch back
        // to searching
        if (!transitionedToBait && (!isReturningSymmetry && transferedCheese)
                || (isReturningSymmetry && transferedSymmetry) || kingRatLocation == null
                || (!isReturningSymmetry && rc.getRawCheese() == 0)) {
            ratStatus = RatState.SEARCHING;
            isReturningSymmetry = false;
        }
        // Only -> SEARCHING for SEARCHING has transitions to all other states with the
        // proper conditions
    }

    private static void Camping() throws GameActionException {
        // Try attacking first
        tryAttackingEnemies();

        boolean cantFindCheese = false;
        boolean cantFindCamp = false;

        // Not best practice but:
        // - Who the fuck can untangle a million fucking early returns without a million
        // ifs as well
        // - I want guaranteed action at the end. You don't give me a goto I have to
        // invent my own.
        outer: do {
            // After getting a piece of cheese, scout nearby tiles for more cheese
            if (isScoutingNearby == true) {
                boolean foundCheese = false;
                for (MapInfo tile : nearbyTiles) {
                    if (tile.getCheeseAmount() > 0) {
                        foundCheese = true;
                        targetCheeseLocation = tile.getMapLocation();
                        break;
                    }
                }
                // If cheese is found, stop scouting and go pick it up
                if (foundCheese == true) {
                    isScoutingNearby = false;
                    scoutingTurns = 0;
                    gettingCheese = true;
                } else { // Continue scouting
                    scoutingTurns++;
                    // if after a full rotation no cheese is found, stop scouting and try to return
                    // to the original camp
                    if (scoutingTurns >= 5) {
                        isScoutingNearby = false;
                        scoutingTurns = 0;
                        gettingCheese = false;
                        targetCheeseLocation = null;
                        curLocation = rc.getLocation();
                        Direction toCamp = curLocation.directionTo(cheeseCampLocation);
                        if (rc.canTurn() && toCamp != Direction.CENTER)
                            rc.turn(curLocation.directionTo(cheeseCampLocation));
                        cantFindCheese = true;
                    } else {
                        // rotate left
                        if (rc.canTurn())
                            rc.turn(rc.getDirection().rotateLeft().rotateLeft());
                    }
                    break outer;
                }
            }

            if (gettingCheese == false) {

                // If we are not already at the cheese camp location, move there
                if (rc.getLocation().distanceSquaredTo(cheeseCampLocation) > 1) {

                    // Turn to the direction of the cheese camp
                    Direction toCamp = rc.getLocation().directionTo(cheeseCampLocation);
                    if (rc.canTurn() && toCamp != Direction.CENTER)
                        rc.turn(toCamp);

                    // Find new cheese camp location if we don't have one yet
                    if (campingPosition == null
                            || (rc.canSenseLocation(campingPosition) && rc.canSenseRobotAtLocation(campingPosition))) {
                        campingPosition = findCampPosition(cheeseCampLocation);
                        if (campingPosition == null) {
                            cantFindCamp = true;
                            break outer;
                        }
                    }

                    BugNavigator.moveTo(campingPosition, true);

                    // Try to pick up any cheese on the way
                    for (MapInfo tile : nearbyTiles) {
                        if (tile.getCheeseAmount() > 0) {
                            if (rc.canPickUpCheese(tile.getMapLocation())) {
                                rc.pickUpCheese(tile.getMapLocation());
                            }
                        }
                    }

                    break outer;
                } else {
                    if (isReturningToCamp == true && rc.getLocation().distanceSquaredTo(campingPosition) > 0) {
                        BugNavigator.moveTo(campingPosition, true);
                        break outer;
                    }
                    // We have reached the cheese camp location
                    isReturningToCamp = false;

                    // Check if we are turning the wrong way
                    MapLocation ratLocation = rc.getLocation();
                    if (rc.canTurn()) {
                        if (ratLocation.y == cheeseCampLocation.y + 1) { // We are above the mine
                            if (rc.getDirection() != Direction.NORTHEAST) {
                                rc.turn(Direction.NORTHEAST);
                            }
                        } else if (ratLocation.y == cheeseCampLocation.y - 1) { // We are below the mine
                            if (rc.getDirection() != Direction.SOUTHWEST) {
                                rc.turn(Direction.SOUTHWEST);
                            }
                        } else if (ratLocation.x == cheeseCampLocation.x + 1) { // We are to the right of the mine
                            if (rc.getDirection() != Direction.SOUTHEAST) {
                                rc.turn(Direction.SOUTHEAST);
                            }
                        } else if (ratLocation.x == cheeseCampLocation.x - 1) { // We are to the left of the mine
                            if (rc.getDirection() != Direction.NORTHWEST) {
                                rc.turn(Direction.NORTHWEST);
                            }
                        }
                    }

                    // Spam traps because we are colonists
                    if (trappableCamp(cheeseCampLocation)
                            && rc.getRawCheese() + rc.getGlobalCheese() >= ratTrapThreshold) {
                        MapLocation nearestTrap = nearestRatTrapTo(cheeseCampLocation);
                        if (nearestTrap != null)
                            rc.placeRatTrap(nearestTrap);
                    }
                }

                // Find cheese to pick up
                for (MapInfo tile : rc.senseNearbyMapInfos()) {
                    if (tile.getCheeseAmount() > 0) {
                        if (rc.canPickUpCheese(tile.getMapLocation())) {
                            rc.pickUpCheese(tile.getMapLocation());
                        } else {
                            targetCheeseLocation = tile.getMapLocation();
                            gettingCheese = true;
                            campingPosition = null;
                            break;
                        }
                    }
                }

                // Rotate around cheese mine if no cheese found
                if (gettingCheese == false) {
                    Direction dir = rc.getLocation().directionTo(cheeseCampLocation).rotateLeft();
                    if (rc.canTurn() && rc.canMove(dir) && dir != Direction.CENTER) {
                        rc.turn(dir);
                        rc.moveForward();
                    }
                }
            }

            // Pick up targeted cheese
            if (gettingCheese == true && targetCheeseLocation != null) {
                Direction toTargetCheese = rc.getLocation().directionTo(targetCheeseLocation);
                if (toTargetCheese != Direction.CENTER && rc.canTurn())
                    rc.turn(toTargetCheese);
                if (rc.canSenseLocation(targetCheeseLocation)
                        && rc.senseMapInfo(targetCheeseLocation).getCheeseAmount() == 0) {
                    gettingCheese = false;
                    targetCheeseLocation = null;
                    break outer;
                }
                BugNavigator.moveTo(targetCheeseLocation, true);
                if (rc.canPickUpCheese(targetCheeseLocation)) {
                    rc.pickUpCheese(targetCheeseLocation);
                    isScoutingNearby = true;
                    gettingCheese = false;
                }
            }
        } while (false);

        // Transit CAMPING -> ?

        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese)
            ratStatus = RatState.RETURNING;
        // We have some better things to do than camping
        else if (isCatNearby() && distanceToKing() >= baitingDistance) {
            ratStatus = RatState.BAITING; // Cat baiting over camping
            hasCatLookedAtMeAndGetRizzedByMyGlowingSqueak = false;
            turnsCatDidNotGetRizzedAndILostAllMyAura = 0;
        }
        // Carrying too much cheese, return to king
        else if (rawCheeseAmount >= cheeseReturnThresh)
            ratStatus = RatState.RETURNING;
        // Can no longer camp, return to searching
        else if (cantFindCamp || cantFindCheese)
            ratStatus = RatState.SEARCHING;
    }

    // private static int squeakLocation() throws GameActionException {
        
    // }

    private static void Attacking() throws GameActionException {
        tryAttackingEnemies();

        // Update enemy king rat location
        enemyKingLocation = isEnemyKingNearby();
        if (enemyKingLocation != null) {
            // rc.setIndicatorString("Enemy king rat location: " + enemyKingLocation.x + ",
            // " + enemyKingLocation.y);
            rc.setIndicatorDot(enemyKingLocation, 0, 0, 0);
        }

        // Transit ATTACKING -> SEARCHING
        // Check if enemy king rat location is known & visible. Else -> SEARCHING
        if (enemyKingLocation == null || !rc.canSenseLocation(enemyKingLocation)) {
            FoundEnemyKing = false;
            comingToEnemyKing = false;
            ratStatus = originalState;
            return;
        }

        // Find nearest trap position
        if (allCheeseAmount >= ratTrapThreshold && (curRound - lastRoundSinceRatTrap) >= minRoundsBetweenTraps) {
            MapLocation closestTrapPosition = nearestRatTrapTo(enemyKingLocation);

            if (closestTrapPosition != null) {
                rc.placeRatTrap(closestTrapPosition);
                lastRoundSinceRatTrap = curRound;
                rc.squeak(67);
            }
        }

        if (curLocation.distanceSquaredTo(enemyKingLocation) > 2) {
            // Move closer to enemy king rat
            BugNavigator.moveTo(enemyKingLocation, true);
        }
        if (rc.canTurn())
            rc.turn(curLocation.directionTo(enemyKingLocation));

        // If can attack enemy king rat, do so
        if (rc.canAttack(enemyKingLocation)) {
            rc.attack(enemyKingLocation);
            rc.squeak(67);
        }
    }

    private static void Baiting() throws GameActionException {
        // Try attacking first
        tryAttackingEnemies();

        rc.setIndicatorDot(rc.getLocation(), 0, 124, 255);
        if (baitCatLocation == null) {
            MapLocation kingLocation = updateKingRatLocation();
            if (kingLocation == null) {
                // If we can't find the king rat, just pick a default location
                baitCatLocation = new MapLocation(0, 0);
            } else {
                // Try each corners
                int maxDistance = -1;

                for (int x : new int[] { 0, mapWidth - 1 }) {
                    for (int y : new int[] { 0, mapHeight - 1 }) {
                        MapLocation corner = new MapLocation(x, y);
                        int distance = corner.distanceSquaredTo(kingLocation);
                        if (distance > maxDistance) {
                            maxDistance = distance;
                            baitCatLocation = corner;
                        }
                    }
                }
            }
        }

        rc.squeak(36);

        boolean catGotBoredAndRanAway = true;
        BugNavigator.moveTo(baitCatLocation);

        // Transit BAITING -> ?
        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese)
            ratStatus = RatState.RETURNING;
        else if (isEnemyKingNearby() != null) {
            ratStatus = RatState.ATTACKING; // Go attack enemy king, cat will hopefully follow us to the enemy king.
        } else if (nearbySqueaks.length > 1 || rc.getLocation().distanceSquaredTo(baitCatLocation) <= 16
                || turnsCatDidNotGetRizzedAndILostAllMyAura >= 5 || catGotBoredAndRanAway) {

            // If there are other rats already squeaking, switch back to searching
            int minId = 1_000_000_000;
            for (Message message : nearbySqueaks) {
                if (message.getSenderID() < minId)
                    minId = message.getSenderID();
            }

            // We leave only the rat with minimum id to bait
            if (myId != minId) {
                ratStatus = originalState;
            }
        }
    }

    private static void Aggressive() throws GameActionException {
        if (targetLocation == null) {
            MapLocation ratKingLocation = updateKingRatLocation();
            if (symmetry == -1) { // If symmetry is not found
                if (hasGoneToSymLoc == false) { // Distribute to symmetric locations evenly
                    targetLocation = Symmetry.getSymmetricLocation(ratKingLocation, myId % 3);
                } else { // After visiting symmetric location, manually search other positions
                    targetIndex = Movement.getNewTarget();
                    targetLocation = targets[targetIndex];
                }
            } else {
                if (hasGoneToSymLoc == false) { // Go to symmetric location
                    targetLocation = Symmetry.getSymmetricLocation(ratKingLocation, symmetry);
                } else { // Search other positions
                    targetIndex = Movement.getNewTarget();
                    targetLocation = targets[targetIndex];
                }
            }
            // Reset counter;
            turnsMovingToTarget = 0;
        }

        if (rawCheeseAmount <= 100) {
            for (MapInfo tile : nearbyTiles) {
                MapLocation tileLocation = tile.getMapLocation();
                if (tile.getCheeseAmount() > 0) {
                    if (rc.canPickUpCheese(tileLocation)) {
                        rc.pickUpCheese(tileLocation);
                    }
                }
            }
        }

        tryAttackingEnemies();

        turnsMovingToTarget++;
        boolean breakDirt = allCheeseAmount > breakDirtThresh;
        BugNavigator.moveTo(targetLocation, breakDirt);

        curLocation = rc.getLocation();
        // rc.setIndicatorString("current distance to target: " +
        // curLocation.distanceSquaredTo(targetLocation));
        if (curLocation.distanceSquaredTo(targetLocation) <= 2 || turnsMovingToTarget >= 100
                || (rc.canSenseLocation(targetLocation) && rc.senseMapInfo(targetLocation).isWall())) {
            if (targetIndex != -1)
                visitedTargets[targetIndex] = true;
            targetIndex = -1;
            targetLocation = null;
            hasGoneToSymLoc = true;
        }

        // Transition to other states
        if (isCatNearby() && distanceToKing() >= baitingDistance) {
            ratStatus = RatState.BAITING;
            hasCatLookedAtMeAndGetRizzedByMyGlowingSqueak = false;
            turnsCatDidNotGetRizzedAndILostAllMyAura = 0;
        } else if (isEnemyKingNearby() != null) {
            ratStatus = RatState.ATTACKING;
        }
    }

    // Determine if this camp is good enough to place traps at
    private static boolean trappableCamp(MapLocation campLocation) throws GameActionException {
        // Not center enough
        MapLocation centerLocation = new MapLocation(mapWidth / 2, mapHeight / 2);
        int distToCenter = centerLocation.distanceSquaredTo(campLocation);

        if (distToCenter > campTrapRadiusSqr)
            return false;

        for (MapInfo tile : rc.senseNearbyMapInfos()) {
            if (tile.getTrap() == TrapType.RAT_TRAP) {
                return false; // Already has trap
            }
        }
        return true;
    }
}