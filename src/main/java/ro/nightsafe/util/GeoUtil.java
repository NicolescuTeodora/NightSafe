package ro.nightsafe.util;

import ro.nightsafe.dto.Coord;

import java.util.List;

/**
 * Geographic helpers, accurate enough for city-scale distances.
 */
public final class GeoUtil {

    private static final double EARTH_RADIUS_METERS = 6_371_000;
    private static final double METERS_PER_DEGREE_LAT = 110_540;
    private static final double METERS_PER_DEGREE_LNG_AT_EQUATOR = 111_320;

    private GeoUtil() {
    }

    /**
     * Great-circle distance in meters (haversine formula).
     */
    public static double distance(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_METERS * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /**
     * Total length of a polyline, in meters.
     */
    public static double length(List<Coord> path) {
        double total = 0;
        for (int i = 1; i < path.size(); i++) {
            Coord a = path.get(i - 1);
            Coord b = path.get(i);
            total += distance(a.lat(), a.lng(), b.lat(), b.lng());
        }
        return total;
    }

    /**
     * Shortest distance in meters from a point to a polyline.
     */
    public static double distanceToPath(double lat, double lng, List<Coord> path) {
        if (path.isEmpty()) {
            return Double.MAX_VALUE;
        }
        if (path.size() == 1) {
            return distance(lat, lng, path.get(0).lat(), path.get(0).lng());
        }
        double min = Double.MAX_VALUE;
        for (int i = 1; i < path.size(); i++) {
            min = Math.min(min, distanceToSegment(lat, lng, path.get(i - 1), path.get(i)));
        }
        return min;
    }

    /**
     * Distance from point P to segment AB, computed on a local flat projection centred on P.
     */
    private static double distanceToSegment(double lat, double lng, Coord a, Coord b) {
        double mLng = METERS_PER_DEGREE_LNG_AT_EQUATOR * Math.cos(Math.toRadians(lat));
        double ax = (a.lng() - lng) * mLng;
        double ay = (a.lat() - lat) * METERS_PER_DEGREE_LAT;
        double bx = (b.lng() - lng) * mLng;
        double by = (b.lat() - lat) * METERS_PER_DEGREE_LAT;
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / lengthSquared));
        double px = ax + t * dx;
        double py = ay + t * dy;
        return Math.sqrt(px * px + py * py);
    }
}
