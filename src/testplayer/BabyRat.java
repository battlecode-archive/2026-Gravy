package testplayer;

import battlecode.common.Direction;
import battlecode.common.Message;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class BabyRat extends RobotPlayer {

    // Thresholds:
    public static int cheeseReturnThresh = 40; // Amount of cheese to collect before returning to king
    public static int ratTrapThreshold = 800;
    public static int cheeseReturnThreshA = 40;
    public static int cheeseReturnThreshB = 5;

    private static RatState ratStatus = RatState.SEARCHING;

    public static enum RatState {
        SEARCHING,
        RETURNING,
        CAMPING,
        ATTACKING,
        BAITING,
        SCOUTING
    }

    // SEARCHING values

    // RETURNING values

    // CAMPING values
    private static boolean gettingCheese = false;
    private static MapLocation targetCheeseLocation = null;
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

    public static void run() throws GameActionException {
        // The further the rat is from the king, the more cheese it will try to collect
        // before
        cheeseReturnThresh = Math.min(cheeseReturnThreshA + distanceToKing() / cheeseReturnThreshB, 120);

        // If the rat is searching / camping and it has reached the cheeseReturnThresh,
        // it will return to the king rat
        if (ratStatus != RatState.BAITING) {
            if (rawCheeseAmount >= cheeseReturnThresh) {
                ratStatus = RatState.RETURNING;
            }
        }

        if (ratStatus != RatState.ATTACKING) {
            // If a cat is nearby, switch to attacking state
            if (isCatNearby() && distanceToKing() >= 36) {
                ratStatus = RatState.BAITING;
            }
        }

        if (ratStatus == RatState.BAITING && nearbySqueaks.length > 0) {
            // If there are other rats already squeaking, switch back to searching
            ratStatus = RatState.SEARCHING;
        }

        if (ratStatus != RatState.CAMPING && ratStatus != RatState.RETURNING) {
            // Check for enemy king rat nearby
            enemyKingLocation = isEnemyKingNearby();
            if (enemyKingLocation != null) {
                ratStatus = RatState.ATTACKING;
            }
        }

        // rc.setIndicatorString("Current state is: " + ratStatus);

        if (ratStatus == RatState.SEARCHING) {
            Searching();
        } else if (ratStatus == RatState.RETURNING) {
            // System.out.println("Returning to King Rat at location: " + kingRatLocation.x
            // + ", " + kingRatLocation.y);
            Returning();
        } else if (ratStatus == RatState.CAMPING) {
            rc.setIndicatorDot(rc.getLocation(), 255, 0, 0);
            Camping();
        } else if (ratStatus == RatState.ATTACKING) {
            Attacking();
        } else if (ratStatus == RatState.BAITING) {
            Baiting();
        }

        // if (symmetry == -1 && Clock.getBytecodesLeft() >= 10000) {
        // Symmetry.checkSymmetry();
        // }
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
            RobotInfo tileRobot = rc.senseRobotAtLocation(tile.getMapLocation());
            if (tileRobot.getType().isCatType()) {
                return true;
            }
        }
        return false;
    }

    private static MapLocation isEnemyKingNearby() throws GameActionException {
        if(nearbySqueaks.length > 0){
            for(Message msg : nearbySqueaks){
                if(FoundEnemyKing || comingToEnemyKing) break;
                if(msg.getBytes() == 67){
                    BugNavigator.moveTo(msg.getSource());
                    comingToEnemyKing = true;
                    break;
                }
            }
        }
        for (MapInfo tile : nearbyTiles) {
            MapLocation tileLocation = tile.getMapLocation();
            if (!rc.canSenseRobotAtLocation(tileLocation)) {
                continue;
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot.getType().isRatKingType() && tileRobot.getTeam() != myTeam) {
                FoundEnemyKing = true;
                comingToEnemyKing = false;
                return tileLocation;
            }
        }
        return null;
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

        if (countRats >= 2)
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

    private static MapLocation updateKingRatLocation() throws GameActionException {
        // Read king rat location from shared array
        int kingValue = readGlobalArray(3, 14);
        int kingX = kingValue / 60;
        int kingY = kingValue % 60;
        return new MapLocation(kingX, kingY);
    }

    private static void Searching() throws GameActionException {

        // Look for cheese mines to camp at
        for (MapInfo tile : nearbyTiles) {
            if (tile.hasCheeseMine()) {
                campingPosition = findCampPosition(tile.getMapLocation());
                if (campingPosition != null) {
                    ratStatus = RatState.CAMPING;
                    gettingCheese = false;
                    isReturningToCamp = true;
                    cheeseCampLocation = tile.getMapLocation();
                    targetCheeseLocation = null;
                    scoutingTurns = 0;
                    isScoutingNearby = false;
                    break;
                }
            }
            if (tile.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(tile.getMapLocation())) {
                    rc.pickUpCheese(tile.getMapLocation());
                }
            }
        }

        Movement.doRandomMove();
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

        if (kingRatLocation == null) {
            // rc.setIndicatorString("King rat location is null");

            // Cannot find king rat location, switch back to searching
            ratStatus = RatState.SEARCHING;
            return;
        }

        // rc.setIndicatorString("Returning to King Rat at location" + kingRatLocation.x
        // + ", " + kingRatLocation.y);

        Direction toKingRat = rc.getLocation().directionTo(kingRatLocation);
        if (rc.canTurn())
            rc.turn(toKingRat);

        if (rc.canTransferCheese(kingRatLocation, rawCheeseAmount)) {
            rc.transferCheese(kingRatLocation, rawCheeseAmount);
            ratStatus = RatState.SEARCHING;
            gettingCheese = false;
            targetCheeseLocation = null;
            campingPosition = null;
            cheeseCampLocation = null;
            isReturningToCamp = false;
            isScoutingNearby = false;
            scoutingTurns = 0;
            return;
        }

        rc.setIndicatorDot(rc.getLocation(), 0, 255, 0);
        BugNavigator.moveTo(kingRatLocation);
    }

    private static void Camping() throws GameActionException {
        // rc.setIndicatorString("GettingCheese state: " + gettingCheese);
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
                    if (rc.canTurn())
                        rc.turn(rc.getLocation().directionTo(cheeseCampLocation));
                    ratStatus = RatState.SEARCHING;
                } else {
                    // rotate left
                    if (rc.canTurn())
                        rc.turn(rc.getDirection().rotateLeft().rotateLeft());
                }
                return;
            }
        }

        if (gettingCheese == false) {

            // If we are not already at the cheese camp location, move there
            if (rc.getLocation().distanceSquaredTo(cheeseCampLocation) > 1) {

                // Turn to the direction of the cheese camp
                Direction toCamp = rc.getLocation().directionTo(cheeseCampLocation);
                if (rc.canTurn())
                    rc.turn(toCamp);

                // Find new cheese camp location if we don't have one yet
                if (campingPosition == null
                        || (rc.canSenseLocation(campingPosition) && rc.canSenseRobotAtLocation(campingPosition))) {
                    campingPosition = findCampPosition(cheeseCampLocation);
                    if (campingPosition == null) {
                        ratStatus = RatState.SEARCHING; // If we can't find a camping position, go back to searching
                        return;
                    }
                }

                BugNavigator.moveTo(campingPosition);

                // Try to pick up any cheese on the way
                for (MapInfo tile : nearbyTiles) {
                    if (tile.getCheeseAmount() > 0) {
                        if (rc.canPickUpCheese(tile.getMapLocation())) {
                            rc.pickUpCheese(tile.getMapLocation());
                        }
                    }
                }

                return;
            } else {
                if (isReturningToCamp == true && rc.getLocation().distanceSquaredTo(campingPosition) > 0) {
                    BugNavigator.moveTo(campingPosition);
                    return;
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
                if (rc.canTurn() && rc.canMoveForward()) {
                    rc.turn(rc.getLocation().directionTo(cheeseCampLocation).rotateLeft());
                    rc.moveForward();
                }
            }
        }

        // Pick up targeted cheese
        if (gettingCheese == true && targetCheeseLocation != null) {
            if (rc.canTurn())
                rc.turn(rc.getLocation().directionTo(targetCheeseLocation));
            if (rc.canSenseLocation(targetCheeseLocation)
                    && rc.senseMapInfo(targetCheeseLocation).getCheeseAmount() == 0) {
                gettingCheese = false;
                targetCheeseLocation = null;
                return;
            }
            BugNavigator.moveTo(targetCheeseLocation);
            if (rc.canPickUpCheese(targetCheeseLocation)) {
                rc.pickUpCheese(targetCheeseLocation);
                isScoutingNearby = true;
            }
        }
    }

    private static void Attacking() throws GameActionException {
        // Update enemy king rat location
        enemyKingLocation = isEnemyKingNearby();
        if (enemyKingLocation != null) {
            rc.setIndicatorString("Enemy king rat location: " + enemyKingLocation.x + ", " + enemyKingLocation.y);
            rc.setIndicatorDot(enemyKingLocation, 0, 0, 0);
        }

        // Check if enemy king rat location is known
        if (enemyKingLocation == null || !rc.canSenseLocation(enemyKingLocation)) {
            FoundEnemyKing = false;
            comingToEnemyKing = false;
            ratStatus = RatState.SEARCHING;
            return;
        }

        // Find nearest trap position
        if (allCheeseAmount >= ratTrapThreshold && (curRound - lastRoundSinceRatTrap) >= 3) {
            int minDist = 1000000000;
            MapLocation closestTrapPosition = null;
            for (MapInfo tile : nearbyTiles) {
                MapLocation tileLocation = tile.getMapLocation();
                int tileDist = tileLocation.distanceSquaredTo(enemyKingLocation);
                if (minDist > tileDist && rc.canPlaceRatTrap(tileLocation)) {
                    minDist = tileDist;
                    closestTrapPosition = tileLocation;
                }
            }

            if (closestTrapPosition != null) {
                rc.placeRatTrap(closestTrapPosition);
                lastRoundSinceRatTrap = curRound;
            }
        }

        if (curLocation.distanceSquaredTo(enemyKingLocation) > 2) {
            // Move closer to enemy king rat
            BugNavigator.moveTo(enemyKingLocation);
        }
        if (rc.canTurn())
            rc.turn(rc.getLocation().directionTo(enemyKingLocation));

        // If can attack enemy king rat, do so
        if (rc.canAttack(enemyKingLocation)) {
            rc.attack(enemyKingLocation);
            rc.squeak(67);
        }
    }

    private static void Baiting() throws GameActionException {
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
        BugNavigator.moveTo(baitCatLocation);
    }
}