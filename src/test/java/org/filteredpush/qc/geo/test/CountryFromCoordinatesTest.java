package org.filteredpush.qc.geo.test;

import static org.junit.Assert.*;

import org.filteredpush.qc.georeference.DwCGeoRefDQ;
import org.filteredpush.qc.georeference.util.GEOUtil;
import org.filteredpush.qc.georeference.util.GeodesicDistance;
import org.junit.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Polygon;
import org.datakurator.ffdq.api.DQResponse;
import org.datakurator.ffdq.model.ResultState;
import org.datakurator.ffdq.api.result.AmendmentValue;

/**
 * Tests of the geodesic buffer and of the country found for a coordinate.
 */
public class CountryFromCoordinatesTest {

	private static final GeometryFactory FACTORY = new GeometryFactory();

	private static Polygon box(double minX, double minY, double maxX, double maxY) {
		return FACTORY.createPolygon(new Coordinate[] { new Coordinate(minX, minY), new Coordinate(maxX, minY),
				new Coordinate(maxX, maxY), new Coordinate(minX, maxY), new Coordinate(minX, minY) });
	}

	@Test
	public void testGeodesicInsideAndBoundary() {
		Geometry g = box(10, 10, 20, 20);
		assertTrue(GeodesicDistance.isWithin(g, 15, 15, 0));
		assertTrue(GeodesicDistance.isWithin(g, 10, 15, 0));
		assertFalse(GeodesicDistance.isWithin(g, 9.9, 15, 0));
		// coordinates out of range are near nothing
		assertFalse(GeodesicDistance.isWithin(g, 135.87, 15, 3000));
		assertFalse(GeodesicDistance.isWithin(g, 15, 181, 3000));
	}

	@Test
	public void testGeodesicDistanceAtEquator() {
		Geometry g = box(10, -5, 20, 5);
		// one degree of longitude at the equator is about 111.3 km
		assertTrue(GeodesicDistance.isWithin(g, 0, 21, 112000));
		assertFalse(GeodesicDistance.isWithin(g, 0, 21, 110000));
	}

	@Test
	public void testGeodesicShrinksEastWestAtHighLatitude() {
		Geometry g = box(10, 78, 20, 80);
		// At 79 N one degree of longitude is about 21 km, so 5 degrees is about 105 km, where a planar test of metres/111000 degrees would need 555 km.
		assertTrue(GeodesicDistance.isWithin(g, 79, 25, 110000));
		assertFalse(GeodesicDistance.isWithin(g, 79, 25, 100000));
	}

	@Test
	public void testGeodesicWrapsAntimeridian() {
		Geometry g = box(170, -20, 179.8, -10);
		// 0.3 degrees across the antimeridian from the edge, about 32 km at 15 S
		assertTrue(GeodesicDistance.isWithin(g, -15, -179.9, 40000));
		assertFalse(GeodesicDistance.isWithin(g, -15, -179.9, 25000));
		Geometry h = box(-179.8, -20, -170, -10);
		assertTrue(GeodesicDistance.isWithin(h, -15, 179.9, 40000));
		assertFalse(GeodesicDistance.isWithin(h, -15, 179.9, 25000));
	}

	@Test
	public void testGeodesicOverPole() {
		Geometry g = box(0, 80, 10, 85);
		// the shortest path from (85, 180) to the edge at 85 N crosses the pole, about 1111 km.
		assertTrue(GeodesicDistance.isWithin(g, 85, 180, 1200000));
		assertFalse(GeodesicDistance.isWithin(g, 85, 180, 1000000));
	}

	private String country(double lat, double lon) throws Exception {
		GEOUtil.CountryForPoint c = GEOUtil.getCountryForPoint(lat, lon);
		if (c.isHighSeas()) {
			return "XZ";
		}
		return c.getCountryCode3();
	}

	@Test
	public void testCountryForPoint() throws Exception {
		assertEquals("NOR", country(59.91, 10.75));
		assertEquals("FRA", country(47.2, -1.7775));
		assertEquals("FRA", country(48.8566, 2.3522));
		assertEquals("FRA", country(47.2, -5.2));
		assertEquals("AUS", country(-35.3, 149.13));
		assertEquals("FRA", country(-12.7856, 45.2774));
		assertEquals("ESP", country(35.888, -5.316));
		assertEquals("ESP", country(35.292, -2.938));
		assertEquals("GIB", country(36.1203, -5.3429));
		assertEquals("FLK", country(-51.3659, -59.7106));
		assertEquals("SGS", country(-54.173, -36.6013));
		assertEquals("RUS", country(43.4955, 146.1585));
		assertEquals("EGY", country(22.5991, 36.262));
		assertEquals("PSE", country(31.3997, 34.2966));
		assertEquals("ESH", country(21.1677, -17.0502));
		assertEquals("MAR", country(24.7312, -14.8885));
		assertEquals("ATA", country(-80, 0));
	}

	@Test
	public void testNoSingleCountry() throws Exception {
		assertNull(country(35.85, -5.355));
		assertNull(country(35.2844, 77.1786));
		assertNull(country(35.85, -5.2988));
		assertNull(country(-52.5, -61.5));
		assertNull(country(48.9, -2.425));
		assertNull(country(59.3125, 5.4125));
		assertNull(country(-67, 0));
		assertNull(country(-57, 0));
	}

	@Test
	public void testHighSeasOnlyFarFromLand() throws Exception {
		assertEquals("XZ", country(40.0, -60.0));
		assertEquals("XZ", country(30.0, -40.0));
		assertEquals("XZ", country(-35.0, -120.0));
		assertEquals("XZ", country(-38.280937, 72.047790));
	}

	private DQResponse<AmendmentValue> amend(String lat, String lon, String code, String authority) {
		return DwCGeoRefDQ.amendmentCountrycodeFromCoordinates(lat, lon, code, authority);
	}

	@Test
	public void testAmendmentSpecificationStates() {
		assertEquals(ResultState.FILLED_IN, amend("59.91", "10.75", "", "").getResultState());
		assertEquals("NO", amend("59.91", "10.75", "", "").getValue().getObject().get("dwc:countryCode"));
		assertEquals(ResultState.FILLED_IN, amend(" 59.91 ", " 10.75", "", "").getResultState());
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, amend("59.91", "10.75", "NO", "").getResultState());
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, amend("", "10.75", "", "").getResultState());
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, amend("59.91", "", "", "").getResultState());
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET, amend("59.91", "10.75", "", "Some other authority").getResultState());
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET, amend("59.91", "10.75", "", "GADM").getResultState());
		// the authority is checked before the coordinates
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET, amend("", "", "", "Some other authority").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("x", "10.75", "", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("0x10", "10.75", "", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("NaN", "10.75", "", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("91", "10.75", "", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("10", "181", "", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, amend("35.85", "-5.355", "", "").getResultState());
	}

	@Test
	public void testAmendmentHighSeasAndFilled() {
		assertEquals("XZ", amend("40.0", "-60.0", "", "").getValue().getObject().get("dwc:countryCode"));
		assertEquals(ResultState.NOT_AMENDED, amend("-52.5", "-61.5", "", "").getResultState());
		assertEquals("AQ", amend("-80", "0", "", "").getValue().getObject().get("dwc:countryCode"));
	}
}
