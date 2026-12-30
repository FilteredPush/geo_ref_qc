package org.filteredpush.qc.georeference.util;

import org.geotools.referencing.GeodeticCalculator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Location;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.algorithm.locate.SimplePointInAreaLocator;

/**
 * Is a point within a geodesic distance (on the WGS84 ellipsoid, in meters) of a polygon geometry
 * in decimal degrees?  Unlike a planar DWITHIN in degrees, the distance is the same in every
 * direction and at every latitude, and a polygon across the antimeridian or near a pole is
 * measured correctly.
 *
 * <p>A point on or within the polygon is at distance zero.  Otherwise the boundary segments near
 * the point (found with a conservative window of latitude and longitude that wraps at the
 * antimeridian) are cut into pieces of at most {@link #STEP_DEGREES}, each piece is projected
 * to a plane in azimuthal equidistant form around the point (the distance and azimuth of
 * each end from the point are geodesic) and the planar distance from the point to each piece is
 * compared with the distance.  The same algorithm is used by the py_bdq_qc port.</p>
 */
public final class GeodesicDistance {

	/** Coordinates closer than this (about 0.1 mm) are the same place; shapefiles hold floating point noise. */
	private static final double SAME_PLACE_DEGREES = 1e-9d;

	/** Longest piece (in degrees of latitude or longitude) of a boundary segment that is measured. */
	public static final double STEP_DEGREES = 0.1d;

	/** A degree of latitude is never shorter than this many meters. */
	private static final double MIN_METERS_PER_DEGREE_LATITUDE = 110500d;

	/** The polar radius of the WGS84 ellipsoid in meters, the shortest a degree of longitude can be scaled by. */
	private static final double POLAR_RADIUS_METERS = 6356752d;

	private GeodesicDistance() { }

	/**
	 * Is the point on or within the geometry, or within a distance of it?
	 *
	 * @param geometry a polygon, multipolygon or point in decimal degrees (longitude x, latitude y).
	 * @param latitude of the point, in degrees.
	 * @param longitude of the point, in degrees.
	 * @param distanceMeters the (geodesic) buffer in meters, zero or more.
	 * @return true if the point intersects the geometry or is within distanceMeters of it.
	 */
	public static boolean isWithin(Geometry geometry, double latitude, double longitude, double distanceMeters) {
		if (geometry == null || geometry.isEmpty()) {
			return false;
		}
		if (covers(geometry, new Coordinate(longitude, latitude))) {
			return true;
		}
		if (!(distanceMeters >= 0d) || !(Math.abs(latitude) <= 90d && Math.abs(longitude) <= 180d)) {
			return false;
		}
		if (distanceMeters == 0d) {
			// only a point feature at the very same place is on the point; areas were covered above
			for (int g = 0; g < geometry.getNumGeometries(); g++) {
				Geometry part = geometry.getGeometryN(g);
				if (part instanceof Point && !part.isEmpty()
						&& Math.abs(((Point) part).getX() - longitude) < SAME_PLACE_DEGREES
						&& Math.abs(((Point) part).getY() - latitude) < SAME_PLACE_DEGREES) {
					return true;
				}
			}
			return false;
		}
		Window window = new Window(latitude, longitude, distanceMeters);
		GeodeticCalculator calculator = new GeodeticCalculator();
		for (int g = 0; g < geometry.getNumGeometries(); g++) {
			Geometry part = geometry.getGeometryN(g);
			if (part instanceof Point && !part.isEmpty()) {
				Point other = (Point) part;
				calculator.setStartingGeographicPoint(longitude, latitude);
				calculator.setDestinationGeographicPoint(other.getX(), other.getY());
				if (calculator.getOrthodromicDistance() <= distanceMeters) {
					return true;
				}
			} else if (part instanceof Polygon && windowAllowsEnvelope(window, (Polygon) part)) {
				Polygon polygon = (Polygon) part;
				if (ringWithin(polygon.getExteriorRing(), window, calculator, distanceMeters)) {
					return true;
				}
				for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
					if (ringWithin(polygon.getInteriorRingN(i), window, calculator, distanceMeters)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Point on or inside the areas of the geometry; envelope-screened, as a full relate on large polygons is slow. */
	private static boolean covers(Geometry geometry, Coordinate point) {
		for (int g = 0; g < geometry.getNumGeometries(); g++) {
			Geometry part = geometry.getGeometryN(g);
			if (part.getEnvelopeInternal().covers(point)
					&& SimplePointInAreaLocator.locate(point, part) != Location.EXTERIOR) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Is the point on or within any of the geometries, or within a distance of one?
	 *
	 * @param geometries polygons in decimal degrees.
	 * @param latitude of the point.
	 * @param longitude of the point.
	 * @param distanceMeters the geodesic buffer in meters.
	 * @return true if the point is on, within or within distanceMeters of any one.
	 */
	public static boolean isWithin(Iterable<? extends Geometry> geometries, double latitude, double longitude, double distanceMeters) {
		for (Geometry geometry : geometries) {
			if (isWithin(geometry, latitude, longitude, distanceMeters)) {
				return true;
			}
		}
		return false;
	}

	/** The part of the earth in which a boundary can be within the distance of the point. */
	private static final class Window {
		final double minLat;
		final double maxLat;
		final double minLon;
		final double maxLon;
		final double latitude;
		final double longitude;

		Window(double latitude, double longitude, double distanceMeters) {
			this.latitude = latitude;
			this.longitude = longitude;
			double lat = distanceMeters / MIN_METERS_PER_DEGREE_LATITUDE + STEP_DEGREES;
			minLat = latitude - lat;
			maxLat = latitude + lat;
			double extreme = Math.max(Math.abs(minLat), Math.abs(maxLat));
			double lon;
			if (extreme >= 89d) {
				lon = 180d;
			} else {
				lon = Math.min(180d, Math.toDegrees(distanceMeters / (POLAR_RADIUS_METERS * Math.cos(Math.toRadians(extreme)))) * 1.05d + STEP_DEGREES);
			}
			minLon = longitude - lon;
			maxLon = longitude + lon;
		}

		/** Could anything in this box of longitude and latitude be in the window, taking the antimeridian into account? */
		boolean overlaps(double loX, double hiX, double loY, double hiY) {
			if (hiY < minLat || loY > maxLat) {
				return false;
			}
			for (int shift = -360; shift <= 360; shift += 360) {
				if (hiX + shift >= minLon && loX + shift <= maxLon) {
					return true;
				}
			}
			return false;
		}
	}

	private static boolean windowAllowsEnvelope(Window window, Polygon polygon) {
		Envelope e = polygon.getEnvelopeInternal();
		return window.overlaps(e.getMinX(), e.getMaxX(), e.getMinY(), e.getMaxY());
	}

	private static boolean ringWithin(LineString ring, Window window, GeodeticCalculator calculator, double distanceMeters) {
		int n = ring.getNumPoints();
		for (int i = 0; i + 1 < n; i++) {
			Coordinate a = ring.getCoordinateN(i);
			Coordinate b = ring.getCoordinateN(i + 1);
			if (!window.overlaps(Math.min(a.x, b.x), Math.max(a.x, b.x), Math.min(a.y, b.y), Math.max(a.y, b.y))) {
				continue;
			}
			int pieces = (int) Math.max(1, Math.ceil(Math.max(Math.abs(b.x - a.x), Math.abs(b.y - a.y)) / STEP_DEGREES));
			double[] start = null;
			for (int k = 0; k < pieces; k++) {
				double x0 = a.x + (b.x - a.x) * k / pieces;
				double y0 = a.y + (b.y - a.y) * k / pieces;
				double x1 = a.x + (b.x - a.x) * (k + 1) / pieces;
				double y1 = a.y + (b.y - a.y) * (k + 1) / pieces;
				if (!window.overlaps(Math.min(x0, x1), Math.max(x0, x1), Math.min(y0, y1), Math.max(y0, y1))) {
					start = null;
					continue;
				}
				if (start == null) {
					start = project(calculator, window.latitude, window.longitude, y0, x0);
				}
				double[] end = project(calculator, window.latitude, window.longitude, y1, x1);
				if (distanceToSegment(start, end) <= distanceMeters) {
					return true;
				}
				start = end;
			}
		}
		return false;
	}

	/**
	 * The position of a point in meters (east, north) in the azimuthal equidistant plane
	 * around the origin, from the geodesic inverse; (0, 0) for the origin.
	 */
	private static double[] project(GeodeticCalculator calculator, double originLat, double originLon, double lat, double lon) {
		calculator.setStartingGeographicPoint(originLon, originLat);
		calculator.setDestinationGeographicPoint(normalize(lon), Math.max(-90d, Math.min(90d, lat)));
		double distance = calculator.getOrthodromicDistance();
		if (!(distance > 0d)) {
			return new double[] { 0d, 0d };
		}
		double azimuth = Math.toRadians(calculator.getAzimuth());
		return new double[] { distance * Math.sin(azimuth), distance * Math.cos(azimuth) };
	}

	private static double normalize(double longitude) {
		double lon = longitude;
		while (lon > 180d) { lon -= 360d; }
		while (lon < -180d) { lon += 360d; }
		return lon;
	}

	/** Planar distance from the origin to the segment a-b. */
	private static double distanceToSegment(double[] a, double[] b) {
		double dx = b[0] - a[0];
		double dy = b[1] - a[1];
		double length2 = dx * dx + dy * dy;
		double t = length2 == 0d ? 0d : Math.max(0d, Math.min(1d, -(a[0] * dx + a[1] * dy) / length2));
		return Math.hypot(a[0] + t * dx, a[1] + t * dy);
	}
}
