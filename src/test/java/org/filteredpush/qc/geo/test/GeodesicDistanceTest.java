package org.filteredpush.qc.geo.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.filteredpush.qc.georeference.util.GeodesicDistance;
import org.junit.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Coordinate;

/** Geodesic buffers of points and areas, without any shapefile. */
public class GeodesicDistanceTest {

	private static final GeometryFactory FACTORY = new GeometryFactory();

	private static Geometry point(double lon, double lat) {
		return FACTORY.createPoint(new Coordinate(lon, lat));
	}

	@Test
	public void zeroBufferMatchesOnlyAPointAtTheSamePlace() {
		Geometry centroid = point(10d, 45d);
		assertTrue(GeodesicDistance.isWithin(centroid, 45d, 10d, 0d));
		assertFalse(GeodesicDistance.isWithin(centroid, 45.001d, 10d, 0d));
		assertFalse(GeodesicDistance.isWithin(centroid, 45d, 10d, -1d));
	}

	@Test
	public void pointDistanceIsGeodesicAndWrapsAtTheAntimeridian() {
		Geometry centroid = point(-179.9d, 15d);
		// 0.2 degrees of longitude at 15 N is about 21.5 km
		assertTrue(GeodesicDistance.isWithin(centroid, 15d, 179.9d, 22000d));
		assertFalse(GeodesicDistance.isWithin(centroid, 15d, 179.9d, 21000d));
	}

	@Test
	public void bufferAroundAnAreaIsTheSameInEveryDirection() {
		Geometry square = FACTORY.createPolygon(new Coordinate[] {
				new Coordinate(0d, 0d), new Coordinate(1d, 0d), new Coordinate(1d, 1d),
				new Coordinate(0d, 1d), new Coordinate(0d, 0d) });
		assertTrue(GeodesicDistance.isWithin(square, 0.5d, 0.5d, 0d));
		// 0.05 degrees east of the square on the equator is about 5.5 km
		assertTrue(GeodesicDistance.isWithin(square, 0.5d, 1.05d, 6000d));
		assertFalse(GeodesicDistance.isWithin(square, 0.5d, 1.05d, 5000d));
	}
}
