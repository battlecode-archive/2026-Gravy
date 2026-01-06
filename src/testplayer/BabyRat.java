package testplayer;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class BabyRat extends RobotPlayer {
    public static void run() throws GameActionException {
        for (MapInfo tile : rc.senseNearbyMapInfos()) {
            MapLocation tileLocation = tile.getMapLocation();
            // Pick up cheese
            if (tile.getCheeseAmount() > 0 && rc.canPickUpCheese(tileLocation)) {
                rc.pickUpCheese(tileLocation);
            }
            RobotInfo tileRobot = rc.senseRobotAtLocation(tileLocation);
            if (tileRobot == null)
                continue;

            // Transfer cheese to rat king
            if (tileRobot.getTeam() == rc.getTeam() && tileRobot.getType().isRatKingType()
                    && rc.canTransferCheese(tileLocation, rc.getAllCheese())) {
                rc.transferCheese(tileLocation, rc.getAllCheese());
            }
        }
    }
}