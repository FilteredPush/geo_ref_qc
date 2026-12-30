package org.filteredpush.qc.geo.test;

import static org.junit.Assert.*;

import org.datakurator.ffdq.api.DQResponse;
import org.datakurator.ffdq.api.result.AmendmentValue;
import org.datakurator.ffdq.model.ResultState;
import org.filteredpush.qc.georeference.DwCGeoRefDQ;
import org.filteredpush.qc.georeference.util.GEOUtil;
import org.filteredpush.qc.georeference.util.GeodesicDistance;
import org.junit.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;

/**
 * Tests of AMENDMENT_COORDINATES_TRANSPOSED and of the geodesic buffers it and the other
 * proximity checks use.
 */
public class CoordinatesTransposedTest {

	private static final String ADM1_EEZ = "10m-admin-1 boundaries UNION with Exclusive Economic Zones";

	private static DQResponse<AmendmentValue> run(String lat, String lng, String country, String authority) {
		return DwCGeoRefDQ.amendmentCoordinatesTransposed(lat, lng, country, authority);
	}

	@Test
	public void testSpecificationExampleLatitudeSign() {
		DQResponse<AmendmentValue> r = run("25.46", "135.87", "AU", "");
		assertEquals(ResultState.AMENDED, r.getResultState());
		assertEquals("-25.46", r.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("135.87", r.getValue().getObject().get("dwc:decimalLongitude"));
		assertTrue(r.getComment(), r.getComment().contains("dwc:decimalLatitude sign reversed to fit dwc:countryCode=AU"));
	}

	@Test
	public void testTransposedWithLatitudeOutOfRange() {
		// a latitude above 90 can only be a longitude
		DQResponse<AmendmentValue> r = run(" 135.87 ", "-25.46", "AU", ADM1_EEZ);
		assertEquals(ResultState.AMENDED, r.getResultState());
		assertEquals("-25.46", r.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("135.87", r.getValue().getObject().get("dwc:decimalLongitude"));
	}

	@Test
	public void testLongitudeAndBothSigns() {
		DQResponse<AmendmentValue> r = run("-25.46", "-135.87", "AU", "");
		assertEquals(ResultState.AMENDED, r.getResultState());
		assertEquals("-25.46", r.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("135.87", r.getValue().getObject().get("dwc:decimalLongitude"));
		assertTrue(r.getComment(), r.getComment().contains("dwc:decimalLongitude sign reversed"));
		r = run("25.46", "-135.87", "AU", "");
		assertEquals(ResultState.AMENDED, r.getResultState());
		assertEquals("-25.46", r.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("135.87", r.getValue().getObject().get("dwc:decimalLongitude"));
	}

	@Test
	public void testPlusSignIsReplaced() {
		DQResponse<AmendmentValue> r = run("+25.46", "135.87", "AU", "");
		assertEquals(ResultState.AMENDED, r.getResultState());
		assertEquals("-25.46", r.getValue().getObject().get("dwc:decimalLatitude"));
	}

	@Test
	public void testAlreadyInCountry() {
		DQResponse<AmendmentValue> r = run("-25.46", "135.87", "AU", "");
		assertEquals(ResultState.NOT_AMENDED, r.getResultState());
	}

	@Test
	public void testUninterpretableCountryCodeAndSingleLetter() {
		assertEquals(ResultState.NOT_AMENDED, run("25.46", "135.87", "XX", "").getResultState());
		DQResponse<AmendmentValue> r = run("25.46", "135.87", "A", "");
		assertEquals(ResultState.NOT_AMENDED, r.getResultState());
		assertNull(r.getValue());
	}

	@Test
	public void testUnreadableCoordinates() {
		assertEquals(ResultState.NOT_AMENDED, run("abc", "135.87", "AU", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, run("NaN", "135.87", "AU", "").getResultState());
		assertEquals(ResultState.NOT_AMENDED, run("25.46", "Infinity", "AU", "").getResultState());
	}

	@Test
	public void testPrerequisites() {
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, run("", "135.87", "AU", "").getResultState());
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, run("25.46", " ", "AU", "").getResultState());
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, run("25.46", "135.87", null, "").getResultState());
		// the authority is checked before the values
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET, run("", "", "", "GADM").getResultState());
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET, run("25.46", "135.87", "AU", "nonsense").getResultState());
	}

	@Test
	public void testGeodesicBufferForCentroidAndPrimary() throws Exception {
		// the same distance in every direction, also across the antimeridian and at high latitude.
		assertTrue(GEOUtil.isPointNearPrimaryAllowDuplicatesOrThrow("Tasmania", -42.0, 146.6, 0));
		assertFalse(GEOUtil.isPointNearPrimaryAllowDuplicatesOrThrow("Tasmania", -30.0, 146.6, 3));
		assertTrue(GEOUtil.isNearLand(-25.46, 135.87, 0));
		assertFalse(GEOUtil.isNearLand(-50.0, 100.0, 100));
		assertTrue(GEOUtil.isNearLand(-50.0, 100.0, 2500));
	}

	@Test
	public void testPointsAreMeasuredGeodesically() {
		GeometryFactory f = new GeometryFactory();
		org.locationtech.jts.geom.Point p = f.createPoint(new Coordinate(-179.9, 0));
		// 0.2 degrees of longitude across the antimeridian at the equator, about 22 km
		assertTrue(GeodesicDistance.isWithin(p, 0, 179.9, 23000));
		assertFalse(GeodesicDistance.isWithin(p, 0, 179.9, 21000));
		org.locationtech.jts.geom.Point q = f.createPoint(new Coordinate(0, 89.9));
		assertTrue(GeodesicDistance.isWithin(q, 89.9, 180, 23000));
	}
}
