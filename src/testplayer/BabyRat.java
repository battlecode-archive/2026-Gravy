package testplayer;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class BabyRat extends RobotPlayer {

    // Thresholds:
    public static int cheeseReturnThresh = 20;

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

    // ATTACKING values

    // BAITING values
    private static MapLocation baitCatLocation = null;

    public static void run() throws GameActionException {

        rc.setIndicatorString("Current state is: " + ratStatus);

        // If the rat is searching / camping and it has reached the cheeseReturnThresh,
        // it will return to the king rat
        if (ratStatus == RatState.SEARCHING || ratStatus == RatState.CAMPING) {
            if (rawCheeseAmount >= cheeseReturnThresh) {
                ratStatus = RatState.RETURNING;
            }
        }

        if (ratStatus != RatState.ATTACKING) {
            // If a cat is nearby, switch to attacking state
            if (isCatNearby()) {
                ratStatus = RatState.BAITING;
            }
        }

        if (ratStatus == RatState.BAITING && nearbySqueaks.length > 1) {
            // If there are other rats already squeaking, switch back to searching
            ratStatus = RatState.SEARCHING;
        }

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

    private static MapLocation findCampPosition(MapLocation cheeseMineLocation) throws GameActionException {
        System.out.println("Finding camp position near cheese at: " + cheeseMineLocation.x + ", "
                + cheeseMineLocation.y);
        // Manually check 4 positions around the cheese mine
        MapLocation above = new MapLocation(cheeseMineLocation.x, cheeseMineLocation.y + 1);
        if (rc.canSenseLocation(above) && !rc.canSenseRobotAtLocation(above)) {
            return above;
        }

        MapLocation below = new MapLocation(cheeseMineLocation.x, cheeseMineLocation.y - 1);
        if (rc.canSenseLocation(below) && !rc.canSenseRobotAtLocation(below)) {
            return below;
        }

        MapLocation left = new MapLocation(cheeseMineLocation.x - 1, cheeseMineLocation.y);
        if (rc.canSenseLocation(left) && !rc.canSenseRobotAtLocation(left)) {
            return left;
        }

        MapLocation right = new MapLocation(cheeseMineLocation.x + 1, cheeseMineLocation.y);
        if (rc.canSenseLocation(right) && !rc.canSenseRobotAtLocation(right)) {
            return right;
        }

        return null;
    }

    private static MapLocation updateKingRatLocation() throws GameActionException {
        // Read king rat location from shared array
        int kingValue = readGlobalArray(0, 11);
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
                    break;
                }
            }
        }

        Movement.doRandomMove();
    }

    private static void Returning() throws GameActionException {
        kingRatLocation = updateKingRatLocation();

        if (kingRatLocation == null) {
            rc.setIndicatorString("King rat location is null");

            // Cannot find king rat location, switch back to searching
            ratStatus = RatState.SEARCHING;
            return;
        }

        rc.setIndicatorString("Returning to King Rat at location" + kingRatLocation.x + ", " + kingRatLocation.y);

        Direction toKingRat = rc.getLocation().directionTo(kingRatLocation);
        rc.turn(toKingRat);

        if (rc.canTransferCheese(kingRatLocation, rawCheeseAmount)) {
            rc.transferCheese(kingRatLocation, rawCheeseAmount);
            rawCheeseAmount = 0;
            ratStatus = RatState.SEARCHING;
            gettingCheese = false;
            targetCheeseLocation = null;
            campingPosition = null;
            cheeseCampLocation = null;
            isReturningToCamp = false;
            return;
        }

        rc.setIndicatorDot(rc.getLocation(), 0, 255, 0);
        BugNavigator.moveTo(kingRatLocation);
    }

    private static void Camping() throws GameActionException {
        // if (campingPosition != null) {
        // rc.setIndicatorString("I need to return to my camping position at: " +
        // campingPosition.x + ", "
        // + campingPosition.y);
        // }
        // rc.setIndicatorString("gettingCheese: " + gettingCheese);
        if (gettingCheese == false) {

            // If we are not already at the cheese camp location, move there
            if (rc.getLocation().distanceSquaredTo(cheeseCampLocation) > 1) {

                // Turn to the direction of the cheese camp
                Direction toCamp = rc.getLocation().directionTo(cheeseCampLocation);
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
                    // rc.setIndicatorString("Returning to camp position at: " + campingPosition.x +
                    // ", "
                    // + campingPosition.y);
                    BugNavigator.moveTo(campingPosition);
                    return;
                }
                // rc.setIndicatorString("We are at the needed position");
                // We have reached the cheese camp location
                isReturningToCamp = false;

                // Check if we are turning the wrong way
                MapLocation ratLocation = rc.getLocation();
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
        }

        // Pick up targeted cheese
        if (gettingCheese == true && targetCheeseLocation != null) {
            if (rc.canSenseLocation(targetCheeseLocation)
                    && rc.senseMapInfo(targetCheeseLocation).getCheeseAmount() == 0) {
                gettingCheese = false;
                targetCheeseLocation = null;
                return;
            }
            BugNavigator.moveTo(targetCheeseLocation);
            if (rc.canPickUpCheese(targetCheeseLocation)) {
                rc.pickUpCheese(targetCheeseLocation);
                gettingCheese = false;
                targetCheeseLocation = null;
            }
        }
    }

    private static void Attacking() throws GameActionException {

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

        // if (rc.getLocation().distanceSquaredTo(baitCatLocation) <= 2) {
        // // We have reached the baiting location, start squeaking
        // ratStatus = RatState.SEARCHING; // After baiting, switch back to searching
        // baitCatLocation = null;
        // return;
        // }
        rc.squeak(36);
        BugNavigator.moveTo(baitCatLocation);
    }
}