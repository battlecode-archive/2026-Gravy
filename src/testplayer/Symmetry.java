package testplayer;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;

// 0 is rotational
// 1 is vertical
// 2 is horizontal

public class Symmetry extends RobotPlayer {
    // Fields (put these inside your RobotPlayer / Globals class)
    static boolean[] symmetryLocsVisited = new boolean[3];
    static boolean[] symmetryTypeBroken = new boolean[3];

    static final java.util.List<MapLocation> vertCheckedLocs = new java.util.ArrayList<>();
    static final java.util.List<MapLocation> horzCheckedLocs = new java.util.ArrayList<>();
    static final java.util.List<MapLocation> diagCheckedLocs = new java.util.ArrayList<>();

    public static int writeBrokenSymmetry() throws GameActionException {
        int brokenNotWritten = 0;
        if (symmetryLocsVisited[0] && readGlobalArray(63 + 0, 63 + 0) == 0)
            brokenNotWritten |= 1;
        if (symmetryLocsVisited[1] && readGlobalArray(63 + 1, 63 + 1) == 0)
            brokenNotWritten |= 2;
        if (symmetryLocsVisited[2] && readGlobalArray(63 + 2, 63 + 2) == 0)
            brokenNotWritten |= 4;
        rc.setIndicatorString("Broken symmetry " + brokenNotWritten);
        return brokenNotWritten;
    }

    public static boolean hasFoundSymmetryGlobally() throws GameActionException {
        int count = 0;
        for (int i = 0; i < 3; i++)
            if ((readGlobalArray(63 + i, 63 + i) == 1))
                count++;
        return count == 2;
    }

    private static boolean symmetryBroken(int symmetryType) throws GameActionException {
        return symmetryTypeBroken[symmetryType];
    }

    private static boolean breakSymmetry(int symmetryType) throws GameActionException {
        symmetryTypeBroken[symmetryType] = true;
        System.out.println("Symmetry is not " + symmetryType);
        // KingRat.writeGlobalArray(63 + symmetryType, 63 + symmetryType, 1);
        return true;
    }

    public static MapLocation getSymmetricLocation(MapLocation loc, int sym) throws GameActionException {
        if (sym == 1)
            return new MapLocation(mapWidth - loc.x - 1, loc.y);
        else if (sym == 2)
            return new MapLocation(loc.x, mapHeight - loc.y - 1);
        else
            return new MapLocation(mapWidth - loc.x - 1, mapHeight - loc.y - 1);
    }

    public static boolean fetchSymmetry() throws GameActionException {
        int unbrokenCount = 0;
        int lastUnbroken = -1;
        for (int i = 0; i < 3; i++) {
            if (!symmetryTypeBroken[i]) {
                unbrokenCount++;
                lastUnbroken = i;
                symmetryTypeBroken[i] = readGlobalArray(63 + i, 63 + i) == 1;
            }
        }
        if (unbrokenCount == 1) {
            symmetry = lastUnbroken;
            return true;
        } else {
            symmetry = -1;
            return false;
        }
    }

    private static void log(String s) {
        System.out.println(s);
    }

    // checkSimilar -> returns true if symmetry is broken by these two locations
    private static boolean checkSimilar(MapLocation loc1, MapLocation loc2, int symmetryType)
            throws GameActionException {
        // don't re-check same location
        if (loc1.equals(loc2))
            return false;

        if (!rc.canSenseLocation(loc1) || !rc.canSenseLocation(loc2)) {
            return false;
        }

        MapInfo info1 = rc.senseMapInfo(loc1);
        MapInfo info2 = rc.senseMapInfo(loc2);

        // adapt these getters if your MapInfo API has different method names
        boolean isWall1 = info1.isWall();
        boolean isWall2 = info2.isWall();
        boolean hasMine1 = info1.hasCheeseMine();
        boolean hasMine2 = info2.hasCheeseMine();

        if (hasMine1 != hasMine2 || isWall1 != isWall2) {
            symmetryLocsVisited[symmetryType] = true;
            breakSymmetry(symmetryType);
            log("Symmetry is not " + symmetryType);

            if (symmetry == -1) {
                int unbrokenCount = 0;
                int lastUnbroken = -1;
                for (int i = 0; i < 3; i++) {
                    if (!symmetryBroken(i)) {
                        unbrokenCount++;
                        lastUnbroken = i;
                    }
                }
                if (unbrokenCount == 1) {
                    symmetry = lastUnbroken;
                    log("Symmetry is " + symmetry);
                } else {
                    symmetry = -1;
                }
            }

            return true;
        }
        return false;
    }

    // The main checkSymmetry method
    public static void checkSymmetry() throws GameActionException {
        // Note: ensure midX1...midY2 and mapWidth/mapHeight are initialized before
        // calling.
        int x = rc.getLocation().x;
        int y = rc.getLocation().y;

        if (!symmetryBroken(1)) {
            // Vertical symmetry check (index 1)
            if (!symmetryLocsVisited[1]) {
                boolean vert = true;
                if (x <= midX1) {
                    outer: for (int i = 4; i >= 0; i--) {
                        if (x + i >= midX2) {
                            for (int j = 0; j < 5; j++) {
                                MapLocation loc1, loc2;
                                if (j == 0) {
                                    loc1 = new MapLocation(x + i, y);
                                    loc2 = new MapLocation(mapWidth - x - i - 1, y);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer;
                                    if (vertCheckedLocs.contains(loc1))
                                        continue;
                                    vertCheckedLocs.add(loc1);
                                    if (checkSimilar(loc1, loc2, 1)) {
                                        vert = false;
                                        break outer;
                                    }
                                } else {
                                    loc1 = new MapLocation(x + i, y + j);
                                    loc2 = new MapLocation(mapWidth - x - i - 1, y + j);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer;
                                    if (!vertCheckedLocs.contains(loc1)) {
                                        vertCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 1)) {
                                            vert = false;
                                            break outer;
                                        }
                                        loc1 = new MapLocation(x + i, y - j);
                                        loc2 = new MapLocation(mapWidth - x - i - 1, y - j);
                                        if (vertCheckedLocs.contains(loc1))
                                            continue;
                                        vertCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 1)) {
                                            vert = false;
                                            break outer;
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    outer2: for (int i = 4; i >= 0; i--) {
                        if (x - i >= midX1) {
                            for (int j = 0; j < 5; j++) {
                                MapLocation loc1, loc2;
                                if (j == 0) {
                                    loc1 = new MapLocation(x - i, y);
                                    loc2 = new MapLocation(mapWidth - x + i - 1, y);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer2;
                                    if (vertCheckedLocs.contains(loc1))
                                        continue;
                                    vertCheckedLocs.add(loc1);
                                    if (checkSimilar(loc1, loc2, 1)) {
                                        vert = false;
                                        break outer2;
                                    }
                                } else {
                                    loc1 = new MapLocation(x - i, y + j);
                                    loc2 = new MapLocation(mapWidth - x + i - 1, y + j);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer2;
                                    if (!vertCheckedLocs.contains(loc1)) {
                                        vertCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 1)) {
                                            vert = false;
                                            break outer2;
                                        }
                                        loc1 = new MapLocation(x - i, y - j);
                                        loc2 = new MapLocation(mapWidth - x + i - 1, y - j);
                                        if (vertCheckedLocs.contains(loc1))
                                            continue;
                                        vertCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 1)) {
                                            vert = false;
                                            break outer2;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!symmetryBroken(2)) {
            // Horizontal symmetry check (index 2)
            if (!symmetryLocsVisited[2]) {
                boolean horz = true;
                if (y <= midY1) {
                    outer: for (int i = 4; i >= 0; i--) {
                        if (y + i >= midY2) {
                            for (int j = 0; j < 5; j++) {
                                MapLocation loc1, loc2;
                                if (j == 0) {
                                    loc1 = new MapLocation(x, y + i);
                                    loc2 = new MapLocation(x, mapHeight - y - i - 1);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer;
                                    if (horzCheckedLocs.contains(loc1))
                                        continue;
                                    horzCheckedLocs.add(loc1);
                                    if (checkSimilar(loc1, loc2, 2)) {
                                        horz = false;
                                        break outer;
                                    }
                                } else {
                                    loc1 = new MapLocation(x + j, y + i);
                                    loc2 = new MapLocation(x + j, mapHeight - y - i - 1);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer;
                                    if (!horzCheckedLocs.contains(loc1)) {
                                        horzCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 2)) {
                                            horz = false;
                                            break outer;
                                        }
                                        loc1 = new MapLocation(x - j, y + i);
                                        loc2 = new MapLocation(x - j, mapHeight - y - i - 1);
                                        if (horzCheckedLocs.contains(loc1))
                                            continue;
                                        horzCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 2)) {
                                            horz = false;
                                            break outer;
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    outer2: for (int i = 4; i >= 0; i--) {
                        if (y - i <= midY1) {
                            for (int j = 0; j < 5; j++) {
                                MapLocation loc1, loc2;
                                if (j == 0) {
                                    loc1 = new MapLocation(x, y - i);
                                    loc2 = new MapLocation(x, mapHeight - y + i - 1);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer2;
                                    if (horzCheckedLocs.contains(loc1))
                                        continue;
                                    horzCheckedLocs.add(loc1);
                                    if (checkSimilar(loc1, loc2, 2)) {
                                        horz = false;
                                        break outer2;
                                    }
                                } else {
                                    loc1 = new MapLocation(x + j, y - i);
                                    loc2 = new MapLocation(x + j, mapHeight - y + i - 1);
                                    if (!rc.canSenseLocation(loc1))
                                        break outer2;
                                    if (!horzCheckedLocs.contains(loc1)) {
                                        horzCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 2)) {
                                            horz = false;
                                            break outer2;
                                        }
                                        loc1 = new MapLocation(x - j, y - i);
                                        loc2 = new MapLocation(x - j, mapHeight - y + i - 1);
                                        if (horzCheckedLocs.contains(loc1))
                                            continue;
                                        horzCheckedLocs.add(loc1);
                                        if (checkSimilar(loc1, loc2, 2)) {
                                            horz = false;
                                            break outer2;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!symmetryBroken(0)) {
            // Diagonal symmetry check (index 0)
            if (!symmetryLocsVisited[0]) {
                boolean diag = true;
                if (x <= midX1 && y <= midY1) {
                    outer: for (int i = 4; i >= 0; i--) {
                        for (int j = 0; j < 5; j++) {
                            MapLocation loc1 = new MapLocation(x + i, y + j);
                            MapLocation loc2 = new MapLocation(mapWidth - x - i - 1, mapHeight - y - j - 1);
                            if (!rc.canSenseLocation(loc1))
                                break outer;
                            if (diagCheckedLocs.contains(loc1))
                                continue;
                            diagCheckedLocs.add(loc1);
                            if (checkSimilar(loc1, loc2, 0)) {
                                diag = false;
                                break outer;
                            }
                        }
                    }
                } else if (x <= midX1 && y >= midY2) {
                    outer: for (int i = 4; i >= 0; i--) {
                        for (int j = 0; j < 5; j++) {
                            MapLocation loc1 = new MapLocation(x + i, y - j);
                            MapLocation loc2 = new MapLocation(mapWidth - x - i - 1, mapHeight - y + j - 1);
                            if (!rc.canSenseLocation(loc1))
                                break outer;
                            if (diagCheckedLocs.contains(loc1))
                                continue;
                            diagCheckedLocs.add(loc1);
                            if (checkSimilar(loc1, loc2, 0)) {
                                diag = false;
                                break outer;
                            }
                        }
                    }
                } else if (x >= midX2 && y <= midY1) {
                    outer: for (int i = 4; i >= 0; i--) {
                        for (int j = 0; j < 5; j++) {
                            MapLocation loc1 = new MapLocation(x - i, y + j);
                            MapLocation loc2 = new MapLocation(mapWidth - x + i - 1, mapHeight - y - j - 1);
                            if (!rc.canSenseLocation(loc1))
                                break outer;
                            if (diagCheckedLocs.contains(loc1))
                                continue;
                            diagCheckedLocs.add(loc1);
                            if (checkSimilar(loc1, loc2, 0)) {
                                diag = false;
                                break outer;
                            }
                        }
                    }
                } else {
                    outer: for (int i = 4; i >= 0; i--) {
                        for (int j = 0; j < 5; j++) {
                            MapLocation loc1 = new MapLocation(x - i, y - j);
                            MapLocation loc2 = new MapLocation(mapWidth - x + i - 1, mapHeight - y + j - 1);
                            if (!rc.canSenseLocation(loc1))
                                break outer;
                            if (diagCheckedLocs.contains(loc1))
                                continue;
                            diagCheckedLocs.add(loc1);
                            if (checkSimilar(loc1, loc2, 0)) {
                                diag = false;
                                break outer;
                            }
                        }
                    }
                }
            }
        }
    }

}
