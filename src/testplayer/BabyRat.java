package testplayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.Message;
import battlecode.common.RobotInfo;
import battlecode.common.TrapType;

public class BabyRat extends RobotPlayer {

    // Thresholds:
    public static int ratTrapThreshold = 1000;
    public static int baitingDistance = 36;
    public static int minRoundsBetweenTraps = 2;
    public static int breakDirtThresh = 1250;
    public static int hypercheese = 20; // Above this much cheese, RETURN, don't do anything else.
    public static int aggressiveThresh = 50;
    public static int enemyHealthToTrap = 20;
    public static int baitLocationThresh = 200;
    public static int diffHealthThreshToAttack = 11;
    public static int minHealthToPlaceTrap = 25;
    public static int minMinesToAssign = 3;
    public static int maxCheeseAmount = 120;

    private static RatState ratStatus = RatState.SEARCHING;
    private static RatState originalState = RatState.SEARCHING;

    public static enum RatState {
        SEARCHING,
        RETURNING,
        ATTACKING,
        BAITING,
        AGGRESSIVE,
        TO_ASSIGNED_MINE,
        PROMOTING,
        PREPARED_PROMOTING, // This promoting is prepared and deliberate unlike a desperation to get points
    }

    private static MapLocation targetCheeseLocation = null;
    private static MapLocation targetLocation = null;
    private static MapLocation originalKingLocation = null;
    private static MapLocation targetEnemyLocation = null;
    private static boolean breakDirt = false;

    // RATNAPPING values
    private static int turnsCarrying = 0;

    // SEARCHING values
    private static boolean isReturningEnemyLocation = false;
    private static int enemyLocMessage = -1;

    // RETURNING values
    private static boolean isReturningSymmetry = false;
    private static final int SQUEAK_RADIUS_SQR = 16;

    // CAMPING values
    public static int campTrapRadiusSqr; // If camp is this distance from center, place traps there. Init at RobotPlayer
    private static boolean gettingCheese = false;
    private static MapLocation cheeseCampLocation = null;
    private static MapLocation campingPosition = null;
    private static boolean isReturningToCamp = false;
    private static boolean isScoutingNearby = false;
    private static int scoutingTurns = 0;

    // ATTACKING values
    private static boolean FoundEnemyKing = false;
    private static MapLocation enemyKingLocation = null;
    private static int lastRoundSinceRatTrap = -100;

    // BAITING values
    private static MapLocation baitCatLocation = null;
    private static int delayTurns = 0;
    private static MapLocation catLocation = null;

    // AGGRESSIVE values
    private static int targetIndex = -1;
    private static boolean hasGoneToSymLoc = false;
    private static int turnsMovingToTarget = 0;
    private static MapLocation oldSymLocation = null;

    // TO_ASSIGNED_MINE values
    private static MapLocation assignedMine = null;
    private static boolean hasGoneToFirstMine = false;

    public static void init() throws GameActionException {
        if (symmetry == -1 || currentRatCost <= aggressiveThresh) {
            if (numMines < minMinesToAssign) {
                originalState = RatState.SEARCHING;
            } else {
                if (myId % 3 != 0)
                    originalState = RatState.SEARCHING;
                else
                    originalState = RatState.TO_ASSIGNED_MINE;
            }
        } else {
            if (myId % 2 == 1)
                originalState = RatState.AGGRESSIVE;
            else {
                if (myId % 3 == 0 || numMines == 0)
                    originalState = RatState.SEARCHING;
                else
                    originalState = RatState.TO_ASSIGNED_MINE;
            }
        }
        ratStatus = originalState;
        originalKingLocation = updateKingRatLocation();
        SymmetryManager.setBase(originalKingLocation);
    }

    // PROMOTING values
    private static MapLocation promoteLocation = null;

    public static void run() throws GameActionException {
        rc.setIndicatorString("I'm still a baby!");
        // === GLOBAL BEHAVIOR ===
        tryToPickUpCheese();
        allCheeseAmount = rc.getRawCheese() + rc.getGlobalCheese(); // RACE CONDITIONS YALL THESE THINGS COST 1 BYTECODE
        // update symmetry
        if (symmetry == -1) {
            SymmetryManager.fetchSymmetry();
        }
        breakDirt = allCheeseAmount >= breakDirtThresh;

        // If found symmetry and has enough rats, start aggressiveness
        if (symmetry != -1 && currentRatCost > aggressiveThresh && SymmetryManager.hasFoundSymmetryGlobally()
                && (originalState == RatState.SEARCHING || originalState == RatState.TO_ASSIGNED_MINE)) {
            if (myId % 2 == 1) {
                originalState = RatState.AGGRESSIVE;
            } else {
                if (myId % 3 != 0 || numMines == 0)
                    originalState = RatState.SEARCHING;
                else
                    originalState = RatState.TO_ASSIGNED_MINE;
            }
        }

        // revert if too less rats
        if (originalState == RatState.AGGRESSIVE && currentRatCost <= aggressiveThresh) {
            if (numMines < minMinesToAssign) {
                originalState = RatState.SEARCHING;
            } else {
                if (myId % 3 != 0)
                    originalState = RatState.SEARCHING;
                else {
                    originalState = RatState.TO_ASSIGNED_MINE;
                }
            }
            if (ratStatus == RatState.AGGRESSIVE) {
                ratStatus = originalState;
                targetIndex = -1;
                targetLocation = null;
            }
        }

        if (originalState == RatState.SEARCHING && numMines >= minMinesToAssign) {
            if (myId % 3 != 0)
                originalState = RatState.SEARCHING;
            else
                originalState = RatState.TO_ASSIGNED_MINE;
        }

        if (ratStatus == RatState.AGGRESSIVE || ratStatus == RatState.SEARCHING
                || ratStatus == RatState.TO_ASSIGNED_MINE) {
            if (ratStatus != originalState) {
                ratStatus = originalState;
                targetIndex = -1;
                targetLocation = null;
            }
        }

        kingRatLocation = updateKingRatLocation();
        // Try to throw enemy
        if (rc.getCarrying() != null) {
            turnsCarrying++;
            if (willThrowRat()) {
                rc.throwRat();
            }
        }

        if (rc.getRoundNum() >= 1900) {
            boolean promoted = readGlobalArray(promoteStats.hasBuiltBit, promoteStats.hasBuiltBit) == 1;
            if(promoted){
                ratStatus = RatState.AGGRESSIVE;
            }
            else{
                ratStatus = RatState.PROMOTING;
            }
        }
        updateCheeseMinesList();

        // === STATE-SPECIFIC BEHAVIOR ===
        // The functions also contain transitions
        switch (ratStatus) {
            case RatState.SEARCHING -> Searching();
            case RatState.RETURNING -> Returning();
            case RatState.ATTACKING -> Attacking();
            case RatState.BAITING -> Baiting();
            case RatState.AGGRESSIVE -> Aggressive();
            case RatState.TO_ASSIGNED_MINE -> toAssignedMine();
            case RatState.PROMOTING -> Promoting();
            case RatState.PREPARED_PROMOTING -> PreparedPromoting();
        }

        if (symmetry == -1)
            SymmetryManager.checkSym();

        // rc.setIndicatorString("Current rat state " + ratStatus);
        // rc.setIndicatorString("Num mines is " + numMines);
        // if (hasFoundEnemyKingGlobally()) {
        // MapLocation enemyKingLoca = getEnemyKingLocation();
        // rc.setIndicatorString("Enemy king location globally is " + enemyKingLoca.x +
        // ", " + enemyKingLoca.y);
        // }
    }

    private static int distanceToKing() throws GameActionException {
        MapLocation kingLocation = updateKingRatLocation();
        if (kingLocation == null) {
            return 1000000;
        }
        return rc.getLocation().distanceSquaredTo(kingLocation);
    }

    private static MapLocation isCatNearby() throws GameActionException {
        for (MapInfo tile : nearbyTiles) {
            if (!rc.canSenseRobotAtLocation(tile.getMapLocation())) {
                continue;
            }
            MapLocation tileLocation = tile.getMapLocation();
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isCatType() && tileLocation.distanceSquaredTo(rc.getLocation()) <= 16) {
                return tileLocation;
            }
        }
        return null;
    }

    private static MapLocation isEnemyKingNearby() throws GameActionException {
        curLocation = rc.getLocation();
        int minDist = 1000000;
        MapLocation nearestKing = null;
        // String ret = "";
        for (MapInfo tile : rc.senseNearbyMapInfos()) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            // ret += tileLocation.x + ", " + tileLocation.y + "; ";
            if (tileRobot.getType().isRatKingType() && tileRobot.getTeam() != myTeam) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (dist < minDist) {
                    minDist = dist;
                    nearestKing = tileLocation;
                }
                FoundEnemyKing = true;
            }
        }
        // rc.setIndicatorString(ret);
        if (nearestKing != null)
            return nearestKing;
        if (last5RoundSqueaks.length > 0) {
            for (Message msg : last5RoundSqueaks) {
                DecodedMessage message = readSqueak(msg.getBytes());
                if (message.type != MessageType.ENEMY_KING_RAT_LOCATION)
                    continue;
                return decodeLocation(message.messageContent);
            }
        }
        return null;
    }

    private static int numberBaitingRats() throws GameActionException {
        int count = 0;
        for (Message msg : nearbySqueaks) {
            if (readSqueak(msg.getBytes()).type == MessageType.BAITING)
                count++;
        }
        return count;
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

    // Check if there is an ally within throwing range
    private static boolean isGoodThrowingAngle() throws GameActionException {
        MapLocation loc = rc.getLocation();
        Direction dir = rc.getDirection();
        while (true) {
            loc = loc.add(dir);
            if (!rc.canSenseLocation(loc))
                break;
            MapInfo tile = rc.senseMapInfo(loc);
            if (!tile.isPassable()) {
                return true;
            }
            if (rc.canSenseRobotAtLocation(loc)) {
                RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                if (locInfo.getTeam() == myTeam) {
                    return false;
                } else {
                    return true;
                }
            } else {
                MapInfo locInfo = rc.senseMapInfo(loc);
                if (!locInfo.isPassable())
                    return true;
            }
        }
        dir = dir.rotateLeft();
        loc = rc.getLocation();
        while (true) {
            loc = loc.add(dir);
            if (!rc.canSenseLocation(loc))
                break;
            MapInfo tile = rc.senseMapInfo(loc);
            if (!tile.isPassable()) {
                if (rc.canTurn()) {
                    rc.turn(dir);
                    Movement.fixDir = dir;
                    return true;
                } else
                    return false;
            }
            if (rc.canSenseRobotAtLocation(loc)) {
                RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                if (locInfo.getTeam() == myTeam) {
                    return false;
                } else {
                    if (rc.canTurn()) {
                        rc.turn(dir);
                        Movement.fixDir = dir;
                        return true;
                    } else
                        return false;
                }
            } else {
                MapInfo locInfo = rc.senseMapInfo(loc);
                if (!locInfo.isPassable())
                    return true;
            }
        }
        dir = dir.rotateRight().rotateRight();
        loc = rc.getLocation();
        while (true) {
            loc = loc.add(dir);
            if (!rc.canSenseLocation(loc))
                break;
            MapInfo tile = rc.senseMapInfo(loc);
            if (!tile.isPassable()) {
                if (rc.canTurn()) {
                    rc.turn(dir);
                    Movement.fixDir = dir;
                    return true;
                } else
                    return false;
            }
            if (rc.canSenseRobotAtLocation(loc)) {
                RobotInfo locInfo = rc.senseRobotAtLocation(loc);
                if (locInfo.getTeam() == myTeam) {
                    return false;
                } else {
                    if (rc.canTurn()) {
                        rc.turn(dir);
                        Movement.fixDir = dir;
                        return true;
                    } else
                        return false;
                }
            } else {
                MapInfo locInfo = rc.senseMapInfo(loc);
                if (!locInfo.isPassable())
                    return true;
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

    private static MapLocation fetchNearbyEnemy() throws GameActionException {
        curLocation = rc.getLocation();
        MapLocation closestEnemyLocation = null;
        int minDist = 1000000;
        for (Message msg : nearbySqueaks) {
            DecodedMessage message = readSqueak(msg.getBytes());
            if (msg.getSenderID() == myId || message.type != MessageType.ENEMY_BABY_RAT_LOCATION)
                continue;
            MapLocation loc = decodeLocation(message.messageContent);
            System.out.println("Enemy is at " + loc.x + ", " + loc.y);
            int dist = curLocation.distanceSquaredTo(loc);
            if (dist < minDist) {
                minDist = dist;
                closestEnemyLocation = loc;
            }
        }
        return closestEnemyLocation;
    }

    // Fetch the closest enemy that isn't carried
    private static MapLocation getClosestAvailableEnemyBabyRat() throws GameActionException {
        MapLocation closestEnemyLocation = null;
        int minBabyDist = 1000000;
        RobotInfo carryInfo = rc.getCarrying();
        int carryID = -1;
        if (carryInfo != null)
            carryID = carryInfo.getID();

        curLocation = rc.getLocation();

        // Find nearest enemy

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isBabyRatType() && tileRobot.getTeam() != myTeam && tileRobot.getID() != carryID) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (dist <= 13 && dist < minBabyDist) {
                    closestEnemyLocation = tileLocation;
                    minBabyDist = dist;
                }
            }
        }
        return closestEnemyLocation;
    }

    private static boolean canTurnToLocation(MapLocation loc, Direction myDirection, MapLocation targetLocation)
            throws GameActionException {
        if (isWithinSight(targetLocation, loc, myDirection)) {
            return true;
        }
        if (!rc.canTurn())
            return false;
        else
            return true;
    }

    // Check if you can strafe out of enemy vision
    private static Direction canStrafe(MapLocation myLocation, MapLocation enemyLocation, Direction enemyDirection)
            throws GameActionException {
        if (!rc.isMovementReady())
            return null;
        Direction moveDirection = null, curDirection = rc.getDirection();
        for (Direction dir : directions) {
            MapLocation newLocation = myLocation.add(dir);
            if (rc.canMove(dir) && !isWithinSight(newLocation, enemyLocation, enemyDirection)
                    && newLocation.distanceSquaredTo(enemyLocation) <= 2
                    && canTurnToLocation(newLocation, curDirection, enemyLocation)) {
                moveDirection = dir;
                break;
            }
        }
        return moveDirection;
    }

    private static int numTrapsNearLocation(MapLocation loc) throws GameActionException {
        int count = 0;
        for (Direction dir : directions) {
            MapLocation adjLocation = loc.add(dir);
            if (rc.canSenseLocation(adjLocation)) {
                MapInfo adjInfo = rc.senseMapInfo(adjLocation);
                if (adjInfo.getTrap() == TrapType.RAT_TRAP) {
                    count++;
                }
            }
        }
        return count;
    }

    // Return true if there IS a wall between a and b (excluding endpoints
    // optionally).
    // Callers expect: true == wall present, false == clear sight.
    private static boolean checkWallsBetween(MapLocation a, MapLocation b) throws GameActionException {
        int x0 = a.x, y0 = a.y;
        int x1 = b.x, y1 = b.y;
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = (x0 < x1) ? 1 : -1;
        int sy = (y0 < y1) ? 1 : -1;
        int err = dx - dy;

        int x = x0, y = y0;
        while (true) {
            // skip checking the source tile; optionally skip target as well if you want
            if (!(x == x0 && y == y0) && !(x == x1 && y == y1)) {
                MapLocation loc = new MapLocation(x, y);
                if (rc.canSenseLocation(loc)) {
                    if (rc.senseMapInfo(loc).isWall()) {
                        return true;
                    }
                } else {
                    return true;
                }
            }

            if (x == x1 && y == y1)
                break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
        return false;
    }

    private static MapLocation getClosestEnemy() throws GameActionException {
        MapLocation closestEnemyLocation = null;
        int minBabyDist = 1000000;

        curLocation = rc.getLocation();

        int carryID = -1;
        RobotInfo carryInfo = rc.getCarrying();
        if (carryInfo != null)
            carryID = carryInfo.getID();

        // Find nearest enemy
        nearbyTiles = rc.senseNearbyMapInfos();

        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isBabyRatType() && tileRobot.getTeam() != myTeam && tileRobot.getID() != carryID) {
                int dist = tileLocation.distanceSquaredTo(curLocation);
                if (Math.max(Math.abs(curLocation.x - tileLocation.x), Math.abs(curLocation.y - tileLocation.y)) <= 3
                        && dist < minBabyDist) {
                    closestEnemyLocation = tileLocation;
                    minBabyDist = dist;
                }
            }
        }
        return closestEnemyLocation;
    }

    // Try to attack and trap nearby enemy baby rats & cats
    private static void tryAttackingEnemies(MapLocation closestEnemyLocation) throws GameActionException {
        // boolean hasStrafed = false;
        int carryID = -1;
        RobotInfo carryInfo = rc.getCarrying();
        if (carryInfo != null)
            carryID = carryInfo.getID();

        if (closestEnemyLocation != null) {
            boolean hasWallsBetween = checkWallsBetween(curLocation, closestEnemyLocation);
            RobotInfo enemyInfo = rc.senseRobotAtLocation(closestEnemyLocation);
            int distToEnemy = curLocation.distanceSquaredTo(closestEnemyLocation);
            sendSqueak(MessageType.ENEMY_BABY_RAT_LOCATION, encodeLocation(closestEnemyLocation));
            // rc.setIndicatorString("Current closest enemy is " + closestEnemyLocation.x +
            // ", " + closestEnemyLocation.y);
            Direction enemyDirection = enemyInfo.getDirection();
            int enemyHealth = enemyInfo.getHealth();
            int numTrapsNearEnemy = numTrapsNearLocation(closestEnemyLocation);
            Direction strafeDirection = canStrafe(curLocation, closestEnemyLocation, enemyDirection);
            Direction toEnemy = curLocation.directionTo(closestEnemyLocation);
            // if (strafeDirection == null) {
            // rc.setIndicatorString("Strafe direction is null");
            // } else
            // rc.setIndicatorString("Strafe direction is " + strafeDirection);

            if (rc.canCarryRat(closestEnemyLocation)) {
                // Case 1: Close enough & health is low enough to attack + carry without
                // strafing
                rc.setIndicatorString("Case 1");
                rc.carryRat(closestEnemyLocation);
            } else if (strafeDirection != null) {
                // Case 3: Can strafe out of enemy vision & carry
                rc.setIndicatorString("Case 3");
                rc.move(strafeDirection);
                curLocation = rc.getLocation();
                if (!rc.canSenseLocation(closestEnemyLocation)) {
                    toEnemy = curLocation.directionTo(closestEnemyLocation);
                    if (rc.canTurn()) {
                        rc.turn(toEnemy);
                    }
                }
                if (rc.canCarryRat(closestEnemyLocation))
                    rc.carryRat(closestEnemyLocation);
            } else if (distToEnemy <= 8 && enemyHealth < myHealth
                    && (rc.canMove(toEnemy) || rc.canMove(toEnemy.rotateLeft()) || rc.canMove(toEnemy.rotateRight()))
                    && carryID == -1 && rc.isActionReady()) {
                // Case 2: Can carry rat without strafing
                rc.setIndicatorString("Case 2");
                if (rc.canMove(toEnemy))
                    rc.move(toEnemy);
                else if (rc.canMove(toEnemy.rotateLeft()))
                    rc.move(toEnemy.rotateLeft());
                else
                    rc.move(toEnemy.rotateRight());
                curLocation = rc.getLocation();
                if (!rc.canSenseLocation(closestEnemyLocation) && rc.canTurn()) {
                    rc.turn(curLocation.directionTo(closestEnemyLocation));
                }
                if (rc.canCarryRat(closestEnemyLocation)) {
                    rc.carryRat(closestEnemyLocation);
                }
            } else if (Math.max(Math.abs(curLocation.x - closestEnemyLocation.x),
                    Math.abs(curLocation.y - closestEnemyLocation.y)) == 3 && !hasWallsBetween) {
                // Enemy is far away then move to enemy & place rat trap in between
                rc.setIndicatorString("Case 4");
                if (myHealth >= enemyHealth) {
                    BugNavigator.moveTo(closestEnemyLocation);
                    if (allCheeseAmount >= ratTrapThreshold
                            && curRound - lastRoundSinceRatTrap >= minRoundsBetweenTraps) {
                        for (Direction dir : directions) {
                            MapLocation newLocation = curLocation.add(dir);
                            if (rc.canPlaceRatTrap(newLocation)
                                    && newLocation.distanceSquaredTo(closestEnemyLocation) <= 2
                                    && numTrapsNearEnemy == 0
                                    && enemyHealth >= minHealthToPlaceTrap) {
                                rc.placeRatTrap(newLocation);
                                lastRoundSinceRatTrap = curRound;
                                break;
                            }
                        }
                    }
                } else {
                    Direction oppToEnemy = toEnemy.opposite();
                    if (rc.canMove(oppToEnemy.rotateLeft())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateLeft());
                    } else if (rc.canMove(oppToEnemy.rotateRight())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateRight());
                    } else if (rc.canMove(oppToEnemy)) {
                        // If can't maneuver sideways, maneuver diagonally
                        rc.move(oppToEnemy);
                    }
                }
            } else if (distToEnemy <= 8 && !hasWallsBetween) { // THIS IS NOT A TUNABLE VARIABLE
                // If can't strafe and enemy is close enough
                rc.setIndicatorString("Case 5");
                if (distToEnemy <= 2) {
                    // Enemy is right next to us
                    // Since we can't carry the rat --> rat has >= health --> maneuver
                    // Enemy rat MUST BE diagonal to our rat & is looking diagonally
                    // I think side maneuver is better because it messes with toDirection
                    int diffHealth = enemyHealth - myHealth;
                    if (rc.canAttack(closestEnemyLocation) && diffHealth <= diffHealthThreshToAttack) {
                        rc.attack(closestEnemyLocation, 2);
                    }

                    if (rc.isActionReady() && curRound - lastRoundSinceRatTrap >= minRoundsBetweenTraps
                            && numTrapsNearEnemy == 0 && enemyHealth >= minHealthToPlaceTrap) {
                        MapLocation closestTrapLocation = null;
                        int minDist = 1000000;
                        for (Direction dir : directions) {
                            MapLocation trapLocation = closestEnemyLocation.add(dir);
                            if (rc.canPlaceRatTrap(trapLocation)) {
                                int dist = trapLocation.distanceSquaredTo(closestEnemyLocation);
                                if (dist < minDist) {
                                    minDist = dist;
                                    closestTrapLocation = trapLocation;
                                }
                            }
                        }
                        if (closestTrapLocation != null) {
                            rc.placeRatTrap(closestTrapLocation);
                        }
                    }

                    Direction oppToEnemy = toEnemy.opposite();
                    if (rc.canMove(oppToEnemy.rotateLeft())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateLeft());
                    } else if (rc.canMove(oppToEnemy.rotateRight())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateRight());
                    } else if (rc.canMove(oppToEnemy)) {
                        // If can't maneuver sideways, maneuver diagonally
                        rc.move(oppToEnemy);
                    }

                    curLocation = rc.getLocation();
                } else {
                    rc.setIndicatorString("Case 5.2");
                    if (rc.isActionReady() && curRound - lastRoundSinceRatTrap >= minRoundsBetweenTraps
                            && numTrapsNearEnemy == 0 && enemyHealth >= minHealthToPlaceTrap) {
                        MapLocation closestTrapLocation = null;
                        int minDist = 1000000;
                        for (Direction dir : directions) {
                            MapLocation trapLocation = closestEnemyLocation.add(dir);
                            if (rc.canPlaceRatTrap(trapLocation)) {
                                int dist = trapLocation.distanceSquaredTo(closestEnemyLocation);
                                if (dist < minDist) {
                                    minDist = dist;
                                    closestTrapLocation = trapLocation;
                                }
                            }
                        }
                        if (closestTrapLocation != null) {
                            rc.placeRatTrap(closestTrapLocation);
                        }
                    }

                    Direction oppToEnemy = toEnemy.opposite();
                    rc.setIndicatorString("Opposite to enemy direction is " + oppToEnemy);
                    if (rc.canMove(oppToEnemy.rotateLeft())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateLeft());
                    } else if (rc.canMove(oppToEnemy.rotateRight())) {
                        // Try maneuvering sideways
                        rc.move(oppToEnemy.rotateRight());
                    } else if (rc.canMove(oppToEnemy)) {
                        // If can't maneuver sideways, maneuver diagonally
                        rc.move(oppToEnemy);
                    }
                }
            }
        }
        if (rc.getCarrying() != null) {
            turnsCarrying++;
            if (willThrowRat()) {
                rc.throwRat();
            }
        }
        if (catLocation != null && rc.canAttack(catLocation)) {
            rc.attack(catLocation, 2);
        }
    }

    private static MapLocation updateKingRatLocation() throws GameActionException {
        int minDist = 1_000_000_000;
        MapLocation nearestKing = null;
        // Read king rat location from shared array
        for (int st = 3; st <= 3+12; st += 12) {
            int kingValue = readGlobalArray(st, st + 12 - 1);
            if (kingValue == 0) continue; // This fatass cannot fit into (0, 0)
            MapLocation kingPos = decodeLocation(kingValue);

            int dist = kingPos.distanceSquaredTo(rc.getLocation());
            if (dist <= minDist) {
                minDist = dist;
                nearestKing = kingPos;
            }
        }

        return nearestKing;
    }

    private static MapLocation getBaitLocation() throws GameActionException {
        MapLocation kingLocation = updateKingRatLocation();
        if (kingLocation == null) {
            // If we can't find the king rat, just pick a default location
            return new MapLocation(0, 0);
        } else {
            // Try each corners
            int maxDistance = -1;
            MapLocation loc = null;
            for (int x : new int[] { 0, mapWidth - 1 }) {
                for (int y : new int[] { 0, mapHeight - 1 }) {
                    MapLocation corner = new MapLocation(x, y);
                    int distance = corner.distanceSquaredTo(kingLocation);
                    if (distance > maxDistance
                            && curLocation.distanceSquaredTo(corner) < catLocation.distanceSquaredTo(corner)
                            && distance > baitLocationThresh) {
                        maxDistance = distance;
                        loc = corner;
                    }
                }
            }
            return loc;
        }
    }

    private static void squeakMineLocationToKing() throws GameActionException {
        if (cheeseMineLocations.isEmpty())
            return;
        if (rc.getLocation().distanceSquaredTo(kingRatLocation) > SQUEAK_RADIUS_SQR)
            return;

        // Deleting element in the middle of the list... Playing god today are we ?
        // Prioritize communicating closest mines first
        int id = -1;
        int minDist = 1_000_000_000;
        MapLocation closestMineLocation = null;
        for (int i = 0; i < cheeseMineLocations.size(); i++) {
            MapLocation mineLocation = cheeseMineLocations.get(i);
            System.out.println("Trying position " + mineLocation.x + ", " + mineLocation.y);
            boolean hasAppearedInGlobalArray = findLocationinGlobal(mineLocation);
            if (hasAppearedInGlobalArray) continue;
            int distanceToKing = mineLocation.distanceSquaredTo(kingRatLocation);
            if (minDist > distanceToKing) {
                minDist = distanceToKing;
                id = i;
                closestMineLocation = mineLocation;
            }
        }

        if (id == -1) return;
        System.out.println("I will squeak position " + closestMineLocation.x + ", " + closestMineLocation.y);
        sendSqueak(MessageType.CHEESE_MINE, encodeLocation(closestMineLocation));
        cheeseMineLocations.remove(id);
    }

    private static void tryHelpPromoting() throws GameActionException {
        MapLocation mineLocation = decodeLocation(readGlobalArray(promoteStats.buildLocationSt, promoteStats.buildLocationEnd));
        boolean transition = readGlobalArray(promoteStats.hasBuiltBit, promoteStats.hasBuiltBit) == 0
        && readGlobalArray(promoteStats.buildLocationSt, promoteStats.buildLocationEnd) > 0
        && rc.getLocation().distanceSquaredTo(mineLocation) <= promoteStats.helpRadius
        && rc.getID() % PromoteStats.proportionRat == 0
        && goodEconomyFor2Kings();
        if (transition) {
            ratStatus = RatState.PREPARED_PROMOTING;
        }
    }

    private static void Searching() throws GameActionException {
        MapLocation closestEnemyLocation = getClosestEnemy();
        tryAttackingEnemies(closestEnemyLocation);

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
            if (tile.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(tileLocation)) {
                    rc.pickUpCheese(tileLocation);
                } else if (targetCheeseLocation == null) {
                    targetCheeseLocation = tileLocation;
                }
            }
        }

        if (targetEnemyLocation == null)
            targetEnemyLocation = fetchNearbyEnemy();

        if (targetEnemyLocation != null) {
            BugNavigator.moveTo(targetEnemyLocation, true);
        } else if (targetCheeseLocation == null) {
            Movement.doRandomMove(breakDirt);
        } else {
            BugNavigator.moveTo(targetCheeseLocation, true);
        }

        if (targetEnemyLocation != null && rc.canSenseLocation(targetEnemyLocation)) {
            targetEnemyLocation = null;
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        curLocation = rc.getLocation();

        // Transit SEARCHING -> ?
        boolean hasFoundSymmetryGlobally = SymmetryManager.hasFoundSymmetryGlobally();

        MapLocation enemyKingLocation = isEnemyKingNearby();

        nearbyTiles = rc.senseNearbyMapInfos();
        catLocation = isCatNearby();
        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese) {
            ratStatus = RatState.RETURNING;
            targetCheeseLocation = null;
            // Bait cat away from king
        } else if (catLocation != null && distanceToKing() >= baitingDistance && numberBaitingRats() == 0) {
            MapLocation baitLocation = getBaitLocation();
            if (baitLocation != null) {
                ratStatus = RatState.BAITING;
                baitCatLocation = baitLocation;
                if (curLocation.distanceSquaredTo(catLocation) > 8) {
                    delayTurns = 2;
                } else {
                    delayTurns = 1;
                }
            }
        }
        // If has found symmetry
        else if (symmetry != -1 && !hasFoundSymmetryGlobally) {
            isReturningSymmetry = true;
            ratStatus = RatState.RETURNING;
            targetCheeseLocation = null;
        }
        // Found enemy king, start attacking
        else if (enemyKingLocation != null) {
            System.out.println("Enemy king is at " + enemyKingLocation.x + ", " + enemyKingLocation.y);
            // Has not found symmetry, attack
            if (!SymmetryManager.hasFoundSymmetryGlobally()) {
                ratStatus = RatState.ATTACKING;
                targetCheeseLocation = null;
            } else {
                System.out.println("Enemy king location is " + enemyKingLocation.x + ", " + enemyKingLocation.y);
                if (!hasFoundEnemyKingGlobally()) {
                    ratStatus = RatState.RETURNING;
                    targetCheeseLocation = null;
                    enemyLocMessage = encodeLocation(enemyKingLocation);
                    isReturningEnemyLocation = true;
                } else {
                    MapLocation oldEnemyLocation = getEnemyKingLocation();
                    if (enemyKingLocation.distanceSquaredTo(oldEnemyLocation) > 8) {
                        ratStatus = RatState.RETURNING;
                        targetCheeseLocation = null;
                        enemyLocMessage = encodeLocation(enemyKingLocation);
                        isReturningEnemyLocation = true;
                    } else {
                        ratStatus = RatState.ATTACKING;
                        targetCheeseLocation = null;
                    }
                }
            }
        }
        else tryHelpPromoting();
    }

    private static void Returning() throws GameActionException {
        kingRatLocation = updateKingRatLocation();
        MapLocation closestEnemyLocation = getClosestEnemy();
        // avoid unnecessary combat
        if (closestEnemyLocation != null) {
            if (curLocation.distanceSquaredTo(closestEnemyLocation) > 2 &&
                    !isWithinSight(curLocation, closestEnemyLocation,
                            rc.senseRobotAtLocation(closestEnemyLocation).getDirection())) {
                // Don't attack
            } else {
                tryAttackingEnemies(closestEnemyLocation);

                if (targetEnemyLocation == null) targetEnemyLocation = fetchNearbyEnemy();
                if (targetEnemyLocation != null) {
                    rc.setIndicatorString("Moving to closest enemy location at " + targetEnemyLocation.x + ", "
                            + targetEnemyLocation.y);
                    BugNavigator.moveTo(targetEnemyLocation, true);
                }
            }
        }
        // tryAttackingEnemies(closestEnemyLocation);

        // If there is no cheese at target anymore, reset targetCheeseLocation
        if (targetCheeseLocation != null) {
            if (rc.canSenseLocation(targetCheeseLocation)) {
                MapInfo tileInfo = rc.senseMapInfo(targetCheeseLocation);
                if (tileInfo.getCheeseAmount() == 0) {
                    targetCheeseLocation = null;
                }
            }
        }

        if (targetEnemyLocation != null && rc.canSenseLocation(targetEnemyLocation)) {
            targetEnemyLocation = null;
        }

        // Pick up cheese at targetCheeseLocation and reset to null
        if (targetCheeseLocation != null && rc.canPickUpCheese(targetCheeseLocation)) {
            rc.pickUpCheese(targetCheeseLocation);
            targetCheeseLocation = null;
        }

        nearbyTiles = rc.senseNearbyMapInfos();
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.getCheeseAmount() > 0 && rc.getRawCheese() <= maxCheeseAmount) {
                if (rc.canPickUpCheese(tileLocation)) {
                    rc.pickUpCheese(tileLocation);
                } else if (targetCheeseLocation == null) {
                    targetCheeseLocation = tileLocation;
                }
            }
        }

        nearbyTiles = rc.senseNearbyMapInfos();

        Direction toKingRat = curLocation.directionTo(kingRatLocation);
        if (curLocation.distanceSquaredTo(kingRatLocation) <= 8 && rc.getDirection() != toKingRat && rc.canTurn()) {
            rc.turn(toKingRat);
        }
        boolean transferedCheese = false, transferedSymmetry = false, transferredEnemyLocation = false;
        if (!isReturningSymmetry && !isReturningEnemyLocation) { // returning cheese
            if (rc.canTransferCheese(kingRatLocation, rawCheeseAmount)) {
                rc.transferCheese(kingRatLocation, rawCheeseAmount);
                if (!SymmetryManager.hasFoundSymmetryGlobally()) {
                    int symSqueak = SymmetryManager.writeBrokenSymmetry();
                    if (symSqueak > 0)
                        sendSqueak(MessageType.SYMMETRY, symSqueak);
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
        } else if (isReturningSymmetry) { // returning symmetry
            if (curLocation.distanceSquaredTo(kingRatLocation) <= 16) {
                if (!SymmetryManager.hasFoundSymmetryGlobally()) {
                    int symSqueak = SymmetryManager.writeBrokenSymmetry();
                    if (symSqueak > 0)
                        sendSqueak(MessageType.SYMMETRY, symSqueak);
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
        } else { // returning enemy location
            if (curLocation.distanceSquaredTo(kingRatLocation) <= 16) {
                if (!hasFoundEnemyKingGlobally()) {
                    sendSqueak(MessageType.ENEMY_KING_RAT_LOCATION, enemyLocMessage);
                    transferredEnemyLocation = true;
                    enemyLocMessage = -1;
                    isReturningEnemyLocation = false;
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
        if (isReturningSymmetry && SymmetryManager.hasFoundSymmetryGlobally()) {
            transferedSymmetry = true;
        }

        if (isReturningEnemyLocation && hasFoundEnemyKingGlobally()) {
            transferredEnemyLocation = true;
        }
        squeakMineLocationToKing(); // Prefer squeaking symmetry types over cheese mines

        rc.setIndicatorDot(rc.getLocation(), 0, 255, 0);
        if (targetCheeseLocation != null) {
            rc.setIndicatorString(
                    "Moving to target cheese location at " + targetCheeseLocation.x + ", " + targetCheeseLocation.y);
            BugNavigator.moveTo(targetCheeseLocation);
        } else {
            rc.setIndicatorString("Moving to king rat location at " + kingRatLocation.x + ", " + kingRatLocation.y);
            BugNavigator.moveTo(kingRatLocation, true);
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        // Transit RETURNING -> ?
        boolean transitionedToBait = false;
        nearbyTiles = rc.senseNearbyMapInfos();
        catLocation = isCatNearby();
        if (rc.getRawCheese() < hypercheese) {
            // DO NOT BAIT CAT OVER TO OUR HOME, except when we have a fuck ton of cheese
            if (catLocation != null && distanceToKing() >= baitingDistance && numberBaitingRats() == 0) {
                MapLocation baitLocation = getBaitLocation();
                if (baitLocation != null) {
                    ratStatus = RatState.BAITING;
                    targetCheeseLocation = null;
                    baitCatLocation = baitLocation;
                    if (curLocation.distanceSquaredTo(catLocation) > 8) {
                        delayTurns = 2;
                    } else {
                        delayTurns = 1;
                    }
                    transitionedToBait = true;
                }
            }
        }
        // Transfered, or cannot find king rat location (lmao get orphaned), switch back
        // to searching
        if (!transitionedToBait
                && (!isReturningSymmetry && !isReturningEnemyLocation && (transferedCheese || rc.getRawCheese() == 0))
                || (isReturningSymmetry && transferedSymmetry) || (isReturningEnemyLocation && transferredEnemyLocation)
                || kingRatLocation == null) {
            ratStatus = originalState;
            targetCheeseLocation = null;
            isReturningSymmetry = false;
        }
        else tryHelpPromoting();
        // Only -> SEARCHING for SEARCHING has transitions to all other states with the
        // proper conditions
    }

    private static void Attacking() throws GameActionException {
        MapLocation closestEnemyLocation = getClosestEnemy();
        tryAttackingEnemies(closestEnemyLocation);

        // Update enemy king rat location
        enemyKingLocation = isEnemyKingNearby();
        if (enemyKingLocation != null) {
            rc.setIndicatorDot(enemyKingLocation, 0, 0, 0);
        }

        // Transit ATTACKING -> SEARCHING
        // Check if enemy king rat location is known & visible. Else -> SEARCHING
        if (enemyKingLocation == null || !rc.canSenseLocation(enemyKingLocation)) {
            FoundEnemyKing = false;
            ratStatus = originalState;
            return;
        }

        int squeakMessage = encodeLocation(enemyKingLocation);

        // Find nearest trap position
        if (allCheeseAmount >= ratTrapThreshold && (curRound - lastRoundSinceRatTrap) >= minRoundsBetweenTraps) {
            MapLocation closestTrapPosition = nearestRatTrapTo(enemyKingLocation);

            if (closestTrapPosition != null) {
                rc.placeRatTrap(closestTrapPosition);
                lastRoundSinceRatTrap = curRound;
                sendSqueak(MessageType.ENEMY_KING_RAT_LOCATION, squeakMessage);
                System.out.println("Squeaked position " + squeakMessage);
                MapLocation enemyLocation = decodeLocation(squeakMessage);
                System.out.println("Enemy king location is at " + enemyLocation.x + ", " + enemyLocation.y);
            }
        }

        if (curLocation.distanceSquaredTo(enemyKingLocation) > 2) {
            // Move closer to enemy king rat
            BugNavigator.moveTo(enemyKingLocation, true);
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        Direction toEnemyKing = curLocation.directionTo(enemyKingLocation);
        if (toEnemyKing != Direction.CENTER && rc.canTurn())
            rc.turn(toEnemyKing);

        // If can attack enemy king rat, do so
        if (rc.canAttack(enemyKingLocation)) {
            rc.attack(enemyKingLocation, 2);
            sendSqueak(MessageType.ENEMY_KING_RAT_LOCATION, squeakMessage);
            System.out.println("Squeaked position " + squeakMessage);
            MapLocation enemyLocation = decodeLocation(squeakMessage);
            System.out.println("Enemy king location is at " + enemyLocation.x + ", " + enemyLocation.y);
        }
    }

    private static void Baiting() throws GameActionException {
        // Try attacking first
        MapLocation closestEnemyLocation = getClosestEnemy();
        tryAttackingEnemies(closestEnemyLocation);
        if (targetEnemyLocation == null) targetEnemyLocation = fetchNearbyEnemy();

        if (targetEnemyLocation != null) {
            BugNavigator.moveTo(targetEnemyLocation, true);
        }
        nearbyTiles = rc.senseNearbyMapInfos();

        rc.setIndicatorDot(rc.getLocation(), 0, 124, 255);

        if (baitCatLocation != null) {
            sendSqueak(MessageType.BAITING, 0);

            if (delayTurns > 0) {
                BugNavigator.moveTo(baitCatLocation);
                nearbyTiles = rc.senseNearbyMapInfos();
                delayTurns--;
            } else {
                if (rc.canTurn()) {
                    Direction toCat = rc.getLocation().directionTo(catLocation);
                    rc.turn(toCat);
                    catLocation = isCatNearby();
                }
                delayTurns++;
            }
        }
        if (targetEnemyLocation != null && rc.canSenseLocation(targetEnemyLocation)) {
            targetEnemyLocation = null;
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        int distToBaitLocation = rc.getLocation().distanceSquaredTo(baitCatLocation);
        // Transit BAITING -> ?
        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese) {
            baitCatLocation = null;
            ratStatus = RatState.RETURNING;
        } else if (isEnemyKingNearby() != null) {
            baitCatLocation = null;
            ratStatus = RatState.ATTACKING; // Go attack enemy king, cat will hopefully follow us to the enemy king.
        } else if (numberBaitingRats() > 1 || distToBaitLocation <= 16 || catLocation == null) {

            // If there are other rats already squeaking, switch back to searching
            int minId = 1_000_000_000;
            for (Message message : nearbySqueaks) {
                if (readSqueak(message.getBytes()).type != MessageType.BAITING)
                    continue;
                minId = Math.min(minId, message.getSenderID());
            }

            // We leave only the rat with minimum id to bait
            if (myId != minId || distToBaitLocation <= 16 || catLocation == null) {
                baitCatLocation = null;
                ratStatus = originalState;
            }
        } else tryHelpPromoting();
    }

    private static void Aggressive() throws GameActionException {
        MapLocation closestEnemyLocation = getClosestEnemy();
        tryAttackingEnemies(closestEnemyLocation);
        if (targetEnemyLocation == null) targetEnemyLocation = fetchNearbyEnemy();

        if (targetEnemyLocation != null) {
            rc.setIndicatorString(
                    "Closest Enemy location is " + targetEnemyLocation.x + ", " + targetEnemyLocation.y);
            BugNavigator.moveTo(targetEnemyLocation, true);
        }
        nearbyTiles = rc.senseNearbyMapInfos();

        rc.setIndicatorDot(rc.getLocation(), 255, 255, 255);
        MapLocation enemyKingRatLocation = getEnemyKingLocation();
        if (targetLocation == null) {
            if (hasGoneToSymLoc == false) { // Go to symmetric location
                if (enemyKingRatLocation == null)
                    targetLocation = SymmetryManager.getSymmetricLocation(originalKingLocation, symmetry);
                else
                    targetLocation = enemyKingRatLocation;
                oldSymLocation = targetLocation;
            } else { // Search other positions
                if (enemyKingRatLocation != null && oldSymLocation.distanceSquaredTo(enemyKingRatLocation) > 20) {
                    targetLocation = enemyKingRatLocation;
                    oldSymLocation = targetLocation;
                } else {
                    targetIndex = Movement.getNewTarget();
                    targetLocation = targets[targetIndex];
                }
            }
            // Reset counter;
            turnsMovingToTarget = 0;
        }
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.getCheeseAmount() > 0 && tile.getCheeseAmount() + rawCheeseAmount <= 50) {
                if (rc.canPickUpCheese(tileLocation)) {
                    rc.pickUpCheese(tileLocation);
                }
            }
        }

        turnsMovingToTarget++;
        BugNavigator.moveTo(targetLocation, breakDirt);

        if (targetEnemyLocation != null && rc.canSenseLocation(targetEnemyLocation)) {
            targetEnemyLocation = null;
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        curLocation = rc.getLocation();

        if (curLocation.distanceSquaredTo(targetLocation) <= 2 || turnsMovingToTarget >= 100
                || (rc.canSenseLocation(targetLocation) && rc.senseMapInfo(targetLocation).isWall())) {
            if (targetIndex != -1)
                visitedTargets[targetIndex] = true;
            targetIndex = -1;
            targetLocation = null;
            hasGoneToSymLoc = true;
        }
        // Transition to other states
        nearbyTiles = rc.senseNearbyMapInfos();
        catLocation = isCatNearby();
        if (catLocation != null && distanceToKing() >= baitingDistance && numberBaitingRats() == 0) {
            MapLocation baitLocation = getBaitLocation();
            if (baitLocation != null) {
                ratStatus = RatState.BAITING;
                baitCatLocation = baitLocation;
                if (curLocation.distanceSquaredTo(catLocation) > 8) {
                    delayTurns = 2;
                } else {
                    delayTurns = 1;
                }
            }
        } else if (isEnemyKingNearby() != null) {
            ratStatus = RatState.ATTACKING;
        } else tryHelpPromoting();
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

    private static void Promoting() throws GameActionException {
        if (promoteLocation == null) {
            int minDist = 100000000;
            MapLocation kingLocation = updateKingRatLocation();
            for (int i = 0; i <= 1; i++) {
                for (int j = 0; j <= 1; j++) {
                    MapLocation checking = new MapLocation(i * (mapWidth - 1), j * (mapHeight - 1));
                    if (kingLocation == null) {
                        continue;
                    }
                    int dist = checking.distanceSquaredTo(kingLocation);
                    if (dist < minDist) {
                        minDist = dist;
                        promoteLocation = checking;
                    }
                }
            }
        }
        if (curLocation.distanceSquaredTo(promoteLocation) > 49) {
            BugNavigator.moveTo(promoteLocation, true);
        } else {
            Direction toPromote = curLocation.directionTo(promoteLocation);
            if (rc.canTurn() && rc.getDirection() != toPromote) {
                rc.turn(toPromote);
            }
            while (true) {
                boolean canMoveCloser = false;
                int dist = curLocation.distanceSquaredTo(promoteLocation);
                if (rc.canMove(toPromote) && curLocation.add(toPromote).distanceSquaredTo(promoteLocation) < dist) {
                    rc.move(toPromote);
                    canMoveCloser = true;
                }

                toPromote = toPromote.rotateLeft();

                if (rc.canMove(toPromote) && curLocation.add(toPromote).distanceSquaredTo(promoteLocation) < dist) {
                    rc.move(toPromote);
                    canMoveCloser = true;
                }

                toPromote = toPromote.rotateRight().rotateRight();

                if (rc.canMove(toPromote) && curLocation.add(toPromote).distanceSquaredTo(promoteLocation) < dist) {
                    rc.move(toPromote);
                    canMoveCloser = true;
                }

                if (!canMoveCloser) {
                    break;
                }
            }
        }

        if (rc.canBecomeRatKing()) {
            rc.becomeRatKing();
        }
    }

    private static void toAssignedMine() throws GameActionException {
        rc.setIndicatorDot(curLocation, 255, 255, 0);
        MapLocation closestEnemyLocation = getClosestEnemy();
        tryAttackingEnemies(closestEnemyLocation);

        if (assignedMine == null) {
            assignedMine = getNewMine(hasGoneToFirstMine);
        }

        // rc.setIndicatorString("Current assigned mine is " + assignedMine.x + ", " +
        // assignedMine.y);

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
            if (tile.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(tileLocation)) {
                    rc.pickUpCheese(tileLocation);
                } else if (targetCheeseLocation == null) {
                    targetCheeseLocation = tileLocation;
                }
            }
        }

        if (targetEnemyLocation == null) targetEnemyLocation = fetchNearbyEnemy();

        if (targetEnemyLocation != null) {
            BugNavigator.moveTo(targetEnemyLocation, true);
        } else if (targetCheeseLocation == null) {
            BugNavigator.moveTo(assignedMine);
        } else {
            BugNavigator.moveTo(targetCheeseLocation, true);
        }

        if (targetEnemyLocation != null && rc.canSenseLocation(targetEnemyLocation)) {
            targetEnemyLocation = null;
        }

        if (closestEnemyLocation != null && rc.canTurn()) {
            Direction toEnemy = rc.getLocation().directionTo(closestEnemyLocation);
            if (toEnemy != Direction.CENTER)
                rc.turn(toEnemy);
        }

        if (rc.getLocation().distanceSquaredTo(assignedMine) <= 2) {
            assignedMine = null;
            hasGoneToFirstMine = true;
        }

        curLocation = rc.getLocation();

        // Transit TO_ASSIGNED_MINE -> ?
        boolean hasFoundSymmetryGlobally = SymmetryManager.hasFoundSymmetryGlobally();

        nearbyTiles = rc.senseNearbyMapInfos();
        catLocation = isCatNearby();
        // TOO Too much cheese, ABSOLUTE RETURN
        if (rc.getRawCheese() >= hypercheese) {
            ratStatus = RatState.RETURNING;
            targetCheeseLocation = null;
            // Bait cat away from king
        } else if (catLocation != null && distanceToKing() >= baitingDistance && numberBaitingRats() == 0) {
            MapLocation baitLocation = getBaitLocation();
            if (baitLocation != null) {
                ratStatus = RatState.BAITING;
                targetCheeseLocation = null;
                baitCatLocation = baitLocation;
                if (curLocation.distanceSquaredTo(catLocation) > 8) {
                    delayTurns = 2;
                } else {
                    delayTurns = 1;
                }
            }
        }
        // Carrying too much cheese, return to king
        else if (symmetry != -1 && !hasFoundSymmetryGlobally) {
            isReturningSymmetry = true;
            ratStatus = RatState.RETURNING;
            targetCheeseLocation = null;
        }
        else {
            // Check if this is dominated by a rat king
            if (assignedMine != null && assignedMine.distanceSquaredTo(kingRatLocation) <= promoteStats.pickCheeseRadius) ratStatus = RatState.SEARCHING;
        }
    }

    private static void PreparedPromoting() throws GameActionException {
        rc.setIndicatorDot(rc.getLocation(), 255, 0, 255);
        // If we have already promoted, transit -> SEARCHING
        if (!goodEconomyFor2Kings() || readGlobalArray(promoteStats.hasBuiltBit, promoteStats.hasBuiltBit) == 1) {
            ratStatus = originalState;
            return;
        }
        MapLocation mineLocation = decodeLocation(readGlobalArray(promoteStats.buildLocationSt, promoteStats.buildLocationEnd));
        rc.setIndicatorString("Current promotion location is " + mineLocation.x + ", " + mineLocation.y);
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.isDirt() 
            && tileLocation.distanceSquaredTo(curLocation) <= PromoteStats.breakDirtRadius
            && rc.canRemoveDirt(tileLocation)) rc.removeDirt(tileLocation);
        }
        if (rc.getLocation().distanceSquaredTo(mineLocation) <= PromoteStats.pickCheeseRadius) tryToPickUpCheese();

        if (rc.getLocation().distanceSquaredTo(mineLocation) > 2) BugNavigator.moveTo(mineLocation, true);
        if (rc.canBecomeRatKing() && rc.getLocation().distanceSquaredTo(mineLocation) <= 2) {
            promoteNewKing();
        }
    }

    private static void promoteNewKing() throws GameActionException {
        if (!rc.canBecomeRatKing()) return;
        rc.becomeRatKing();
        writeGlobalArray(promoteStats.hasBuiltBit, promoteStats.hasBuiltBit, 1);
        writeGlobalArray(promoteStats.buildLocationSt, promoteStats.buildLocationEnd, 0);
        int kingRats = readGlobalArray(0, 2);
        writeGlobalArray(0, 2, kingRats + 1);

        rc.setIndicatorString("" + readGlobalArray(0, 2));
    }

    private static MapLocation getNewMine(boolean willRNG) throws GameActionException {
        List<MapLocation> validMines = new ArrayList<>();
        for (int i = 0; i < numMines; i++) {
            MapLocation mineLocation = getMineLocation(i);
            boolean closeToKing = false;
            for(int j=3; j <= 3+12; j++) {
                if (readGlobalArray(j, j+12-1) == 0) continue;
                if (decodeLocation(readGlobalArray(j, j+12-1)).distanceSquaredTo(mineLocation) <= promoteStats.pickCheeseRadius) closeToKing = true;
            }
            System.out.println("Mine number " + i + " is " + mineLocation.x + ", " + mineLocation.y + " with distance " + mineLocation.distanceSquaredTo(kingRatLocation));
            if (closeToKing)
                continue;
            validMines.add(mineLocation);
        }
        int validLen = validMines.size();
        if (!willRNG) {
            return validMines.get(((myId / 3) % validLen));
        } else {
            rng = new Random(curLocation.x * 36 + curLocation.y * 63 + curRound * 67);
            int value = rng.nextInt(validLen);
            return validMines.get(value);
        }
    }

    /// Find all cheese mines within vision and update our remembered list
    private static void updateCheeseMinesList() {
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();

            if (!tile.hasCheeseMine())
                continue;
            recordCheeseMine(tileLocation);
        }
    }

    private static void tryToPickUpCheese() throws GameActionException {
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation) && rc.getRawCheese() <= hypercheese) {
                rc.pickUpCheese(tileLocation);
            }
        }
    }
}
