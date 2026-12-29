/**
 * DwCGeoRefDQDefinitionsTest.java
 */
package org.filteredpush.qc.georeference;

import static org.junit.Assert.*;

import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.datakurator.ffdq.annotations.ActedUpon;
import org.datakurator.ffdq.annotations.Consulted;
import org.datakurator.ffdq.api.DQResponse;
import org.datakurator.ffdq.api.result.AmendmentValue;
import org.datakurator.ffdq.api.result.ComplianceValue;
import org.datakurator.ffdq.api.result.IssueValue;
import org.datakurator.ffdq.model.ResultState;
import org.filteredpush.qc.georeference.util.CountryLookup;
import org.filteredpush.qc.georeference.util.GEOUtil;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.api.referencing.crs.ProjectedCRS;
import org.geotools.referencing.CRS;
import org.geotools.referencing.ReferencingFactoryFinder;
import org.junit.Test;

/**
 * @author mole
 *
 */
public class DwCGeoRefDQDefinitionsTest {

	private static final Log logger = LogFactory.getLog(DwCGeoRefDQDefinitionsTest.class);
	
	/**
	 * Only a two letter country code is valid, an uninterpretable buffer falls back to the default, 
	 * and coordinates out of range are invalid.
	 */
	@Test
	public void testCoordinatesCountrycodeConsistentInvalidInputsAndBuffer() {
		for (String code : new String[] {"USA", "us", "United States", "U", " US"}) { 
			DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent("40", "-100", code, null, null);
			assertEquals("[" + code + "]", ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
			assertFalse(GEOUtil.isEmpty(result.getComment()));
		}
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent("91", "-100", "US", null, null);
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent("40", "-100", "US", "not a number", null);
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent("40", "-100", "US", "-5", null);
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent("40", "-100", "US", null, "not a source authority");
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Information elements that the published standard lists as Consulted must not be annotated as ActedUpon.
	 */
	@Test
	public void testInformationElementsMatchTheStandard() throws Exception {
		assertElements("amendmentMindepthMaxdepthFromVerbatim", "dwc:maximumDepthInMeters,dwc:minimumDepthInMeters", "dwc:verbatimDepth");
		assertElements("amendmentMinelevationMaxelevationFromVerbatim", "dwc:maximumElevationInMeters,dwc:minimumElevationInMeters", "dwc:verbatimElevation");
		assertElements("amendmentGeodeticdatumAssumeddefault", "dwc:coordinateUncertaintyInMeters,dwc:geodeticDatum", "dwc:decimalLatitude,dwc:decimalLongitude");
		assertElements("issueCoordinatesCenterofcountry", "dwc:countryCode,dwc:decimalLatitude,dwc:decimalLongitude", "dwc:coordinateUncertaintyInMeters");
	}

	private static void assertElements(String methodName, String acted, String consulted) {
		for (java.lang.reflect.Method method : DwCGeoRefDQ.class.getMethods()) {
			if (!method.getName().equals(methodName) || method.getAnnotation(org.datakurator.ffdq.annotations.Provides.class) == null) {
				continue;
			}
			java.util.TreeSet<String> actedUpon = new java.util.TreeSet<String>();
			java.util.TreeSet<String> consultedTerms = new java.util.TreeSet<String>();
			for (java.lang.annotation.Annotation[] annotations : method.getParameterAnnotations()) {
				for (java.lang.annotation.Annotation annotation : annotations) {
					if (annotation instanceof ActedUpon) {
						actedUpon.add(((ActedUpon) annotation).value());
					} else if (annotation instanceof Consulted) {
						consultedTerms.add(((Consulted) annotation).value());
					}
				}
			}
			assertEquals(methodName, acted, String.join(",", actedUpon));
			assertEquals(methodName, consulted, String.join(",", consultedTerms));
			return;
		}
		fail("No annotated method " + methodName);
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCoordinatesCountrycodeConsistent(java.lang.String, java.lang.String, java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testValidationCoordinatesCountrycodeConsistent() {
		
		String countryCode = "";
		String decimalLatitude = "";
		String decimalLongitude = "";
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		
		countryCode = "US";
		decimalLatitude = "1";
		decimalLongitude = "1";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		countryCode = "US";
		decimalLatitude = "30";
		decimalLongitude = "-90";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		countryCode = "UG";
		decimalLatitude = "30";
		decimalLongitude = "-90";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		countryCode = "UG";
		decimalLatitude = "0.30";
		decimalLongitude = "32.7";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		countryCode = "CL";
		decimalLatitude = "-24.40";
		decimalLongitude = "-72.71";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		countryCode = "CL";
		decimalLatitude = "-28.50";
		decimalLongitude = "-79.53";
		result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());	
		
		List<String> codes = CountryLookup.getCountryCodes2();
		Iterator<String> i = codes.iterator();
		while (i.hasNext()) { 
			countryCode = i.next();
			String country3 = CountryLookup.lookupCode3FromCodeName(countryCode);
			logger.debug(country3);
			if (country3!=null && CountryLookup.countryExistsHasCode(CountryLookup.lookupCountryFromCode(country3))) { 
				decimalLatitude = "64.896";
				decimalLongitude = "-0.555";
				result = DwCGeoRefDQ.validationCoordinatesCountrycodeConsistent(decimalLatitude, decimalLongitude, countryCode, null, null);
				logger.debug(result.getComment());
				assertFalse(GEOUtil.isEmpty(result.getComment()));
				assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
				assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
			}
		}

		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCountryCountrycodeConsistent(java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testValidationCountryCountrycodeConsistent() {
		
		String country="";
		String countryCode = "";
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountryCountrycodeConsistent(country, countryCode);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		
		country=null;
		countryCode = "ZZ";
		result = DwCGeoRefDQ.validationCountryCountrycodeConsistent(country, countryCode);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		
		country=null;
		countryCode = "UG";
		result = DwCGeoRefDQ.validationCountryCountrycodeConsistent(country, countryCode);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		
		country="Uganda";
		countryCode = "UG";
		result = DwCGeoRefDQ.validationCountryCountrycodeConsistent(country, countryCode);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		// Other cases where lookup on service is used in integration test.
		
	}

	@Test
	public void testValidationCoordinatesNotzero() { 
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:decimalLatitude is 
        // EMPTY or is not interpretable as a number, or dwc:decimalLongitude 
        // is EMPTY or is not interpretable as a number; COMPLIANT 
        // if either the value of dwc:decimalLatitude is not = 0 or 
        // the value of dwc:decimalLongitude is not = 0; otherwise 
        // NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesNotzero(null,null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("A","B");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("1.4","3.6");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("0","0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("0","3.6");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("1.4","0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("1.4","B");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("A","-26.42552");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	
		result = DwCGeoRefDQ.validationCoordinatesNotzero("A","B");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	
		result = DwCGeoRefDQ.validationCoordinatesNotzero("1.4","0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("0","-26.42552");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
	
		// test does not evaluate sanity of numbers
		result = DwCGeoRefDQ.validationCoordinatesNotzero("1000.00002","-5000.00133");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero(Integer.toString(Integer.MAX_VALUE), Integer.toString(Integer.MAX_VALUE));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		// given note: "A record with 0.0 is interpreted as the string "0""
		
		// treat -0 as the same as 0
		result = DwCGeoRefDQ.validationCoordinatesNotzero("-0","-0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCoordinatesNotzero("0.0","0.0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCountrycodeStandard(java.lang.String)}.
	 */
	@Test
	public void testValidationCountrycodeStandard() {  
		
        // Specification
        // EXTERNAL_PREREQUISITES_NOT_MET if the bdq:SourceAuthority 
        // is not available; INTERNAL_PREREQUISITES_NOT_MET if the 
        // dwc:countryCode was EMPTY; COMPLIANT if the value of dwc:countryCode 
        // is found in bdq:sourceAuthority; otherwise NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountrycodeStandard(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationCountrycodeStandard("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountrycodeStandard("UG");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountrycodeStandard("FR");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());		
		
        // From notes: "This test will fail if there is leading or trailing whitespace or there are leading or trailing non-printing characters."
		result = DwCGeoRefDQ.validationCountrycodeStandard(" UG ");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountrycodeStandard("ug");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}	

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMaxdepthInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationMaxdepthOutofrange() {
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQDefaults.validationMaxdepthInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		// negative depth values not allowed
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("-1");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("11001");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		// Testing parameters 
		
		result = DwCGeoRefDQ.validationMaxdepthInrange("11001", 0d, 12000d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMaxdepthInrange("10", 100d, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		// specifying a negative minimum will still result in internal prerequisites not met`
		result = DwCGeoRefDQ.validationMaxdepthInrange("-10", -100d, 200d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxdepthInrange("11001");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		if (Integer.MAX_VALUE>11000) {
			result = DwCGeoRefDQDefaults.validationMaxdepthInrange(Integer.toString(Integer.MAX_VALUE));
			logger.debug(result.getComment());
			assertFalse(GEOUtil.isEmpty(result.getComment()));
			assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
			assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		}
		if (Integer.MIN_VALUE<0) {
			result = DwCGeoRefDQDefaults.validationMaxdepthInrange(Integer.toString(Integer.MIN_VALUE));
			logger.debug(result.getComment());
			assertFalse(GEOUtil.isEmpty(result.getComment()));
			assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
			assertNull(result.getValue());
		}
		
		for (int i=0; i<11001; i++) { 
			result = DwCGeoRefDQDefaults.validationMaxdepthInrange(Integer.toString(i));
			assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
			assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		}
		
		// Testing parameters 
		
		result = DwCGeoRefDQ.validationMaxdepthInrange("11001", 0d, 12000d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMaxdepthInrange("10", 100d, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		// specifying a negative minimum will still result in internal prerequisites not met`
		result = DwCGeoRefDQ.validationMaxdepthInrange("-10", -100d, 200d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#amendmentGeodeticdatumAssumeddefault(java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testAmendmentGeodeticdatumAssumeddefault() {
		
        // Specification
        // FILLED_IN the value of dwc:geodeticDatum to the value of 
        // bdq:defaultGeodeticDatum if dwc:geodeticDatum is EMPTY; 
        // otherwise NOT_AMENDED Source Authority is "epsg" [https://epsg.io] 
        // 
		
	    String coordinateUncertantyInMeters = "";
		String geodeticDatum = "foo";
	    DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentGeodeticdatumAssumeddefault(coordinateUncertantyInMeters, geodeticDatum, "30", "50", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	    
	    coordinateUncertantyInMeters = "";
		geodeticDatum = "";
	    result = DwCGeoRefDQ.amendmentGeodeticdatumAssumeddefault(coordinateUncertantyInMeters, geodeticDatum, "", "", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals(1, result.getValue().getObject().size());
		assertEquals("EPSG:4326", result.getValue().getObject().get("dwc:geodeticDatum"));
		
	    coordinateUncertantyInMeters = "1000";
		geodeticDatum = "";
	    result = DwCGeoRefDQ.amendmentGeodeticdatumAssumeddefault(coordinateUncertantyInMeters, geodeticDatum, "-88", "-178", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.AMENDED.getLabel(), result.getResultState().getLabel());
		assertEquals(2, result.getValue().getObject().size());
		assertEquals("EPSG:4326", result.getValue().getObject().get("dwc:geodeticDatum"));
		assertEquals("4289", result.getValue().getObject().get("dwc:coordinateUncertaintyInMeters"));
	    
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMindepthInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationMindepthInrange() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:minimumDepthInMeters 
        // is EMPTY, or the value is not zero or a positive number; 
        // COMPLIANT if the value of dwc:minimumDepthInMeters is within 
        //the Parameter range; otherwise NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQDefaults.validationMindepthInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("10.5");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		// negative depth values not allowed
		result = DwCGeoRefDQDefaults.validationMindepthInrange("-1");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		// test -0d
		result = DwCGeoRefDQDefaults.validationMindepthInrange("-0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		// negative depth values not allowed, min integer is negative.
		result = DwCGeoRefDQDefaults.validationMindepthInrange(Integer.toString(Integer.MIN_VALUE));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		// similarly negative infinity
		result = DwCGeoRefDQDefaults.validationMindepthInrange(Double.toString(Double.NEGATIVE_INFINITY));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("11001");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("10",1d,100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		// negative depth values not allowed, even if specified range goes into negative
		result = DwCGeoRefDQDefaults.validationMindepthInrange("-1",-10d,100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMindepthInrange("1",2d,100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMindepthInrange("110",10d,100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}

	/**
	 * The maximum value is filtered for non-numeric input in the same way as the minimum.
	 */
	@Test
	public void testMinLessThanMaxNonNumericMaximum() {
		for (String max : new String[] { "1e2", "+5", "NaN", "Infinity" }) {
			DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("1", max);
			assertEquals(max, ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
			assertNull(result.getValue());
			result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("1", max);
			assertEquals(max, ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
			assertNull(result.getValue());
		}
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("", "5");
		assertTrue(result.getComment().contains("dwc:minimumDepthInMeters is empty"));
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("", "5");
		assertTrue(result.getComment().contains("dwc:minimumElevationInMeters is empty"));
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMinelevationLessthanMaxelevation(java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testValidationMinelevationGreaterthanMaxelevation() {
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(null,null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("a","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("-1","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("10","100");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("100","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("a","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("10","XX");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(null,null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("-1","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("10","100");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation("100","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		String minElevation = Integer.toString(Integer.MIN_VALUE);
		String maxElevation = Integer.toString(Integer.MAX_VALUE);
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(minElevation,maxElevation);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		minElevation = Integer.toString(Integer.MAX_VALUE);
		maxElevation = Integer.toString(Integer.MIN_VALUE);
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(minElevation,maxElevation);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		minElevation = "10m";
		maxElevation = "15m";
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(minElevation,maxElevation);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
	
		minElevation = " 10 ";
		maxElevation = " 15 ";
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(minElevation,maxElevation);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		minElevation = " 15 ";
		maxElevation = " 10 ";
		result = DwCGeoRefDQ.validationMinelevationLessthanMaxelevation(minElevation,maxElevation);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCoordinateuncertaintyInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationConcertaintyInrange() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:coordinateUncertaintyInMeters 
        // is EMPTY; COMPLIANT if the value of dwc:coordinateUncertaintyInMeters 
        // can be interpreted as a number between 1 and 20037509 inclusive; 
        // otherwise NOT_COMPLIANT 
        //
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("100");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("1");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("20037509");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("20037510");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange("-1");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCoordinateuncertaintyInrange(Integer.toString(Integer.MIN_VALUE));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationDecimallongitudeNotempty(java.lang.String)}.
	 */
	@Test
	public void testValidationDecimallongitudeEmpty() {
		
        // Specification
        // COMPLIANT if dwc:decimalLongitude is not EMPTY; otherwise 
        // NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationDecimallongitudeNotempty(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallongitudeNotempty("foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
	}
	

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationDecimallatitudeNotempty(java.lang.String)}.
	 */
	@Test
	public void testValidationDecimallatitudeEmpty() {
		
        // Specification
        // COMPLIANT if dwc:decimalLatitude is not EMPTY; otherwise 
        // NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationDecimallatitudeNotempty(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallatitudeNotempty("foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMaxelevationInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationMaxelevationOutofrange() {
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:maximumElevationInMeters 
        // is EMPTY or the value cannot be interpreted as a number; 
        // COMPLIANT if the value of dwc:maximumElevationInMeters is 
        // within the range of bdq:minimumValidElevationInMeters to 
        // bdq:maximumValidElevationInMeters inclusive; otherwise NOT_COMPLIANT 

        // Parameters. This test is defined as parameterized.
        // Default values: bdq:minimumValidElevationInMeters="-430"; bdq:maximumValidElevationInMeters="8850"
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQDefaults.validationMaxelevationInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("10m");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("8000");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("0");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("-400");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("8850");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("23.456");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());		
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("-430");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("9000");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("8851");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("-431");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange("-500");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMaxelevationInrange("-600",-1000d,100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationMaxelevationInrange("100",10d,110d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationMaxelevationInrange("100",10d,20d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange(Integer.toString(Integer.MAX_VALUE));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMaxelevationInrange(Integer.toString(Integer.MIN_VALUE));
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationDecimallongitudeInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationDecimallongitudeOutofrange() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:decimalLongitude is 
        // EMPTY or the value is not a number; COMPLIANT if the value 
        // of dwc:decimalLongitude is between -180 and 180 degrees, 
        // inclusive; otherwise NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationDecimallongitudeInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallongitudeInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallongitudeInrange("10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallongitudeInrange("190");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationGeodeticdatumNotempty(java.lang.String)}.
	 */
	@Test
	public void testValidationGeodeticdatumEmpty() {
		
        // Specification
        // COMPLIANT if dwc:geodeticDatum is not EMPTY; otherwise NOT_COMPLIANT 
        //
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationGeodeticdatumNotempty(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationGeodeticdatumNotempty(" ");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationGeodeticdatumNotempty("foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationGeodeticdatumNotempty("EPSG:4326");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMinelevationInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationMinelevationInrange() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:minimumElevationInMeters 
        // is EMPTY or the value is not a number; COMPLIANT if the 
        // value of dwc:minimumElevationInMeters is within the Parameter 
        //range; otherwise NOT_COMPLIANT 

        // Parameters. This test is defined as parameterized.
        // Default values: bdq:minimumValidElevationInMeters="-430"; bdq:maximumValidElevationInMeters="8850"
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQDefaults.validationMinelevationInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("10m");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("8000");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("-400");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("9000");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("-500");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationInrange("100",10d,50d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationInrange("-500",-600d, 100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMinelevationInrange("500",-600d, 100d);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
        // Default values: bdq:minimumValidElevationInMeters="-430"; bdq:maximumValidElevationInMeters="8850"
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("8850");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("-430");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("8851");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQDefaults.validationMinelevationInrange("-431");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		System.out.println(result.getComment());
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationGeodeticdatumStandard(java.lang.String)}.
	 */
	@Test
	public void testValidationGeodeticdatumStandard() {
		
		// NOT Tested, implementation uses library not lookup.
        // EXTERNAL_PREREQUISITES_NOT_MET if the bdq:sourceAuthority 
        // is not available, 
		
		// INTERNAL_PREREQUISITES_NOT_MET if dwc:geodeticDatum 
        // is EMPTY; 
		// COMPLIANT if the value of dwc:geodeticDatum is 
        // a valid EPSG CRS Code (with or without the "epsg" namespace 
        // prepended), or an unambiguous alphanumeric CRS or datum 
        // code; otherwise NOT_COMPLIANT 
		
		String geodeticDatum = null;
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		
		geodeticDatum = "WGS84";
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "WGS 84";
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "WGS 1984";
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "EPSG:4326";
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		geodeticDatum = "4326";  // missing authority
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "epsg:4326";
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());		
		
		geodeticDatum = "EPSG:32618";   // UTM zone 18, projected CRS.
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "EPSG:6938";   // GDA94 projected meters
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		geodeticDatum = "EPSG:4283";   // geographic CRS with GDA94 datum.
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		geodeticDatum = "EPSG:6283";   // GDA94 datum.
		result = DwCGeoRefDQ.validationGeodeticdatumStandard(geodeticDatum);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		try { 
			Set<String> codes = ReferencingFactoryFinder.getCRSAuthorityFactory("EPSG", null).getAuthorityCodes(ProjectedCRS.class);
			logger.debug(codes.size());
			Iterator<String> i = codes.iterator();
			while (i.hasNext()) { 
				String code = i.next();
				logger.debug(code);
				boolean exists = false;
				try { 
					// some codes fail to lookup with exception
					exists = GEOUtil.isCoordinateSystemCodeKnown("EPSG:" + code);
				} catch (Exception ex) { 
					exists = false;
				}
				if (!code.equals("5820")) {
					if (exists && GEOUtil.isValidEPSGCodeForDwCgeodeticDatum("EPSG:"+code)) { 
						result = DwCGeoRefDQ.validationGeodeticdatumStandard("EPSG:"+code);
						logger.debug(result.getComment());
						assertFalse(GEOUtil.isEmpty(result.getComment()));
						assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
						assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
					} else { 
						result = DwCGeoRefDQ.validationGeodeticdatumStandard(code);
						logger.debug(result.getComment());
						assertFalse(GEOUtil.isEmpty(result.getComment()));
						assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
						assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
					}
				} 
			}
		} catch (Exception e) { 
			fail(e.getMessage());
		}
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationDecimallatitudeInrange(java.lang.String)}.
	 */
	@Test
	public void testValidationDecimallatitudeOutofrange() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:decimalLatitude is 
        // EMPTY or the value is not a number; COMPLIANT if the value 
        // of dwc:decimalLatitude is between -90 and 90 degrees, inclusive; 
        // otherwise NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationDecimallatitudeInrange(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallatitudeInrange("a");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallatitudeInrange("10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationDecimallatitudeInrange("90.01");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
	}
	

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCountrycodeNotempty(java.lang.String)}.
	 */
	@Test
	public void testValidationCountrycodeEmpty() {
		
        // Specification
        // COMPLIANT if dwc:countryCode is not EMPTY; otherwise NOT_COMPLIANT 
        //
	
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountrycodeNotempty(null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountrycodeNotempty("foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationMindepthLessthanMaxdepth(java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testValidationMindepthGreaterthanMaxdepth() {
		
        // Specification
        // INTERNAL_PREREQUISITES_NOT_MET if dwc:minimumDepthInMeters 
        // or dwc:maximumDepthInMeters is EMPTY, or the values are 
        // not zero or a positive number; COMPLIANT if the value of 
        // dwc:minimumDepthInMeters is less than or equal to the value 
        // of dwc:maximumDepthInMeters; otherwise NOT_COMPLIANT 
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth(null,null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("a","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("-1","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET, result.getResultState());
		assertNull(result.getValue());		
		
		result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("10","100");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationMindepthLessthanMaxdepth("100","10");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationLocationNotempty(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testValidationLocationNotempty() {
		
        // Specification
        // COMPLIANT if at least one term needed to determine the location 
        // of the entity exists and is not EMPTY; otherwise NOT_COMPLIANT 
        //
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty("foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo", null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationLocationNotempty("A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "A", "foo");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCountryNotempty(java.lang.String)}.
	 */
	@Test
	public void testValidationCountryEmpty() {
		
        // Specification
        // COMPLIANT if dwc:country is bdq:NotEmpty or dwc:countryCode 
        // has a value of "XZ" and either dwc:country is bdq:Empty 
        // or has a value of "High seas"; otherwise NOT_COMPLIANT 
        //
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountryNotempty(null, null);
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountryNotempty("foo", "");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountryNotempty("", "XZ");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.COMPLIANT, result.getValue());
		
		result = DwCGeoRefDQ.validationCountryNotempty("", "AU");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT, result.getResultState());
		assertEquals(ComplianceValue.NOT_COMPLIANT, result.getValue());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCountryNotstandard(java.lang.String)}.
	 */
	@Test
	public void testValidationCountryFound() {
		
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountryFound(null,"datahub.io");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		
		result = DwCGeoRefDQ.validationCountryFound("Uganda","datahub.io");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCountryFound("dwc:country","datahub.io");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCountryFound("Uganda","ne_10m_admin_0_countries");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		
		result = DwCGeoRefDQ.validationCountryFound("dwc:country","ne_10m_admin_0_countries");
		logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#amendmentCountrycodeFromCoordinates(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testAmendmentCountrycodeFromCoordinates() {
		
		String latitude = "71.295556";
		String longitude = "-156.766389";
		String geodeticDatum = "EPSG:4326";
	    DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentCountrycodeFromCoordinates(latitude, longitude, "US", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    
	    result = DwCGeoRefDQ.amendmentCountrycodeFromCoordinates(latitude, longitude, "", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals(1, result.getValue().getObject().size());
		assertEquals("US", result.getValue().getObject().get("dwc:countryCode"));
		
		longitude = "-95.689444";
		latitude = "39.055833";
	    result = DwCGeoRefDQ.amendmentCountrycodeFromCoordinates(latitude, longitude, "", null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals(1, result.getValue().getObject().size());
		assertEquals("US", result.getValue().getObject().get("dwc:countryCode"));
		
	}
	
	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#amendmentMindepthMaxdepthFromVerbatim(java.lang.String, java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testAmendmentMindepthMaxdepthFromVerbatim() {
		String verbatimDepth = "";
		String maximumDepthInMeters = "";
		String minimumDepthInMeters = "";
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	
	    verbatimDepth = "";
		maximumDepthInMeters = "1";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	
	    verbatimDepth = "1-10m";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"10");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "1-10.5m.";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"10.5");
	    assertEquals(result.getValue().getObject().size(),2);
	
	    verbatimDepth = "Mindepth 10m, maxdepth=100m";
	    maximumDepthInMeters = "";
	    minimumDepthInMeters = "";
	    result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
	    assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"10");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"100");
	    assertEquals(result.getValue().getObject().size(),2);		

	    verbatimDepth = "1500 to 1800 ft";
	    maximumDepthInMeters = "";
	    minimumDepthInMeters = "";
	    result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
	    assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"457.2");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"548.64");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10 meters";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"10");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"10");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "1 meter";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "1m";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"1");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10 fathoms";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10 fms";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10 to 15 fms";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"27.432");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10-15 ftm";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"27.432");
	    assertEquals(result.getValue().getObject().size(),2);	    
	    
	    verbatimDepth = "10 fms.";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10-15 fathoms";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"18.288");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"27.432");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "15 ft.";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"4.572");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"4.572");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "to 3 m";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"0");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"3");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "15 cm";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumDepthInMeters"),"0.15");
	    assertEquals(result.getValue().getObject().get("dwc:maximumDepthInMeters"),"0.15");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimDepth = "10 shmoos";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	    
	    verbatimDepth = "1.2 M";
		maximumDepthInMeters = "";
		minimumDepthInMeters = "";
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(verbatimDepth, maximumDepthInMeters, minimumDepthInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	    
	}
	
	/**
	 * Abbreviated yard and mile units are interpreted (stray } in the patterns).
	 */
	@Test
	public void testAmendmentMinelevationMaxelevationFromVerbatimYardsMiles() {
		String[][] cases = {
			{ "15 yd", Double.toString(15 * GEOUtil.YARDS_TO_METERS), Double.toString(15 * GEOUtil.YARDS_TO_METERS) },
			{ "15 yd.", Double.toString(15 * GEOUtil.YARDS_TO_METERS), Double.toString(15 * GEOUtil.YARDS_TO_METERS) },
			{ "15 yds", Double.toString(15 * GEOUtil.YARDS_TO_METERS), Double.toString(15 * GEOUtil.YARDS_TO_METERS) },
			{ "15 yards", Double.toString(15 * GEOUtil.YARDS_TO_METERS), Double.toString(15 * GEOUtil.YARDS_TO_METERS) },
			{ "100-200 yd", "91.44", "182.88" },
			{ "15 mi", Double.toString(15 * GEOUtil.MILES_TO_METERS), Double.toString(15 * GEOUtil.MILES_TO_METERS) },
			{ "15 mi.", Double.toString(15 * GEOUtil.MILES_TO_METERS), Double.toString(15 * GEOUtil.MILES_TO_METERS) },
			{ "15 miles", Double.toString(15 * GEOUtil.MILES_TO_METERS), Double.toString(15 * GEOUtil.MILES_TO_METERS) },
		};
		for (String[] c : cases) {
			DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(c[0], "", "");
			assertEquals(c[0], ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
			assertEquals(c[0], c[1], result.getValue().getObject().get("dwc:minimumElevationInMeters"));
			assertEquals(c[0], c[2], result.getValue().getObject().get("dwc:maximumElevationInMeters"));
		}
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim("15 yd}yds", "", "");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#amendmentMinelevationMaxelevationFromVerbatim(java.lang.String, java.lang.String, java.lang.String)}.
	 */
	@Test
	public void testAmendmentMinelevationMaxelevationFromVerbatim() {
		String verbatimElevation = "";
		String maximumElevationInMeters = "";
		String minimumElevationInMeters = "";
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	
	    verbatimElevation = "";
		maximumElevationInMeters = "1";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	
	    verbatimElevation = "1-10m";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"10");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "Minimum Elevation 100m";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"100");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"100");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "12.5-18.5m";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"12.5");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"18.5");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "10 meters";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"10");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"10");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "1 meter";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"1");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"1");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "10 yards";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"9.144");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"9.144");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "1 mile";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"1609.344");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"1609.344");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "1-1.4 mi.";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"1609.344");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"2253.0816");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "15 ft.";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
	    assertEquals(result.getValue().getObject().get("dwc:minimumElevationInMeters"),"4.572");
	    assertEquals(result.getValue().getObject().get("dwc:maximumElevationInMeters"),"4.572");
	    assertEquals(result.getValue().getObject().size(),2);
	    
	    verbatimElevation = "10 shmoos";
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	    
	    verbatimElevation = "10 M";   // Ambiguous miles or meters.
		maximumElevationInMeters = "";
		minimumElevationInMeters = "";
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(verbatimElevation, maximumElevationInMeters, minimumElevationInMeters);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	    assertNull(result.getValue());
	    
	}
	
	/**
	 * Test method for amendmentCoordinatesFromVerbatim()
	 */
	@Test
	public void testamendmentCoordinatesFromVerbatim() {
		
		String decimalLatitude = "foo";
		String decimalLongitude = "";
		String geodeticDatum  = "";
		String verbatimCoordinates = "";
		String verbatimLatitude = "";
		String verbatimLongitude = "";
		String verbatimSRS = "";
		String verbatimCoordinateSystem = "";
	    DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentCoordinatesFromVerbatim(decimalLatitude,decimalLongitude,geodeticDatum, verbatimCoordinates, verbatimLatitude, verbatimLongitude, verbatimSRS, verbatimCoordinateSystem);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	    
	    
		decimalLatitude = "";
		decimalLongitude = "";
		geodeticDatum  = "";
		verbatimCoordinates = "23 degrees 42.72 minutes south, 140 degrees 30 minutes east";
		verbatimLatitude = "";
		verbatimLongitude = "";
		verbatimSRS = "";
		verbatimCoordinateSystem = "";
	    result = DwCGeoRefDQ.amendmentCoordinatesFromVerbatim(decimalLatitude,decimalLongitude,geodeticDatum, verbatimCoordinates, verbatimLatitude, verbatimLongitude, verbatimSRS, verbatimCoordinateSystem);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals(2,result.getValue().getObject().size());
		assertEquals("-23.712",result.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("140.5",result.getValue().getObject().get("dwc:decimalLongitude"));
	    
		decimalLatitude = "";
		decimalLongitude = "";
		geodeticDatum  = "";
		verbatimCoordinates = "23 degrees 42.72 minutes south 140 degrees 30 minutes east";
		verbatimLatitude = "";
		verbatimLongitude = "";
		verbatimSRS = "";
		verbatimCoordinateSystem = "";
	    result = DwCGeoRefDQ.amendmentCoordinatesFromVerbatim(decimalLatitude,decimalLongitude,geodeticDatum, verbatimCoordinates, verbatimLatitude, verbatimLongitude, verbatimSRS, verbatimCoordinateSystem);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals(2,result.getValue().getObject().size());
		assertEquals("-23.712",result.getValue().getObject().get("dwc:decimalLatitude"));
		assertEquals("140.5",result.getValue().getObject().get("dwc:decimalLongitude"));
	
	}
	
	/**
	 * Verbatim depth and elevation: centimetres are not rounded through a float, ranges
	 * converted from feet are not grouped by locale, and long digit strings do not backtrack.
	 */
	@Test(timeout=20000)
	public void testVerbatimDepthElevationNumbers() {
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim("1.1 cm", "", "");
		assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
		assertEquals("0.011", result.getValue().getObject().get("dwc:minimumDepthInMeters"));
		assertEquals("0.011", result.getValue().getObject().get("dwc:maximumDepthInMeters"));

		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim("5000-6000 ft", "", "");
		assertEquals("1524", result.getValue().getObject().get("dwc:minimumDepthInMeters"));
		assertEquals("1828.8", result.getValue().getObject().get("dwc:maximumDepthInMeters"));
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim("5000-6000 ft", "", "");
		assertEquals("1524", result.getValue().getObject().get("dwc:minimumElevationInMeters"));
		assertEquals("1828.8", result.getValue().getObject().get("dwc:maximumElevationInMeters"));

		StringBuilder digits = new StringBuilder();
		for (int i = 0; i < 500; i++) { digits.append(i % 10); }
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim(digits + " xyz", "", "");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim(digits + " xyz", "", "");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim("1-" + digits + " xyz", "", "");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Verbatim text that the patterns accept but cannot be read as numbers is NOT_AMENDED, not an exception.
	 */
	@Test
	public void testVerbatimAmendmentsUnreadableTextIsNotAmended() {
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentCoordinatesFromVerbatim(null, null, null, "999N, 20", null, null, null, null);
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		result = DwCGeoRefDQ.amendmentCoordinatesFromVerbatim(null, null, null, "23° 42' 43.2'' S, 139° 55' 12'' E", null, null, null, null);
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		result = DwCGeoRefDQ.amendmentMindepthMaxdepthFromVerbatim("1-2fmsx", null, null);
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
		result = DwCGeoRefDQ.amendmentMinelevationMaxelevationFromVerbatim("1--2m", null, null);
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	}

	/**
	 * Unreadable uncertainty or coordinates leave the datum filled in without amending the uncertainty.
	 */
	@Test
	public void testAmendmentGeodeticdatumAssumeddefaultUnreadableNumbers() {
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentGeodeticdatumAssumeddefault("100", "", "10", "10", null);
		assertEquals(ResultState.AMENDED.getLabel(), result.getResultState().getLabel());
		String[][] unusable = { {"abc", "10", "10"}, {"NaN", "10", "10"}, {"100", "NaN", "10"}, {"100", "Infinity", "10"}, {"5d", "10", "10"}, {"100", "10", "0x10"}, {"100", "100", "10"}, {"100", "10", "190"} };
		for (String[] row : unusable) { 
			result = DwCGeoRefDQ.amendmentGeodeticdatumAssumeddefault(row[0], "", row[1], row[2], null);
			assertEquals(ResultState.FILLED_IN.getLabel(), result.getResultState().getLabel());
			assertEquals("EPSG:4326", result.getValue().getObject().get("dwc:geodeticDatum"));
			assertFalse(result.getValue().getObject().containsKey("dwc:coordinateUncertaintyInMeters"));
			assertFalse(GEOUtil.isEmpty(result.getComment()));
		}
	}

	/**
	 * A bare 4326 is amended to EPSG:4326.
	 */
	@Test
	public void testAmendmentGeodeticdatumStandardizedBare4326() {
		for (String datum : new String[] {"4326", " 4326 "}) { 
			DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentGeodeticdatumStandardized(datum);
			assertEquals(ResultState.AMENDED.getLabel(), result.getResultState().getLabel());
			assertEquals("EPSG:4326", result.getValue().getObject().get("dwc:geodeticDatum"));
		}
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentGeodeticdatumStandardized("^4326$");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Leading or trailing whitespace or non-printing characters give NOT_COMPLIANT.
	 */
	@Test
	public void testCountryCountrycodeConsistentWhitespace() {
		String[][] cases = { {"Australia ", "AU"}, {" Australia", "AU"}, {"Australia\u00a0", "AU"}, 
				{"Australia", "AU "}, {"Australia", "\u00a0AU"}, {"\u200bAustralia", "AU"} };
		for (String[] c : cases) { 
			DQResponse<ComplianceValue> r = DwCGeoRefDQ.validationCountryCountrycodeConsistent(c[0], c[1]);
			assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), r.getResultState().getLabel());
			assertEquals(ComplianceValue.NOT_COMPLIANT, r.getValue());
		}
		assertEquals(ComplianceValue.COMPLIANT, DwCGeoRefDQ.validationCountryCountrycodeConsistent("Australia", "AU").getValue());
	}

	/**
	 * The specified bdqval:sourceAuthority literal and its alias "Getty TGN" are both the Getty TGN, 
	 * the alias must not be reported as an unsupported authority.
	 */
	@Test
	public void testStateprovinceFoundGettyAliasIsSupported() {
		for (String authority : new String[] { "The Getty Thesaurus of Geographic Names (TGN)", "Getty TGN", "GETTY TGN" }) { 
			DQResponse<ComplianceValue> r = DwCGeoRefDQ.validationStateprovinceFound("Queensland", authority);
			for (String comment : r.getComment().split("\n")) { 
				assertFalse(authority + ": " + comment, comment.contains("Unsupported"));
			}
		}
		assertTrue(DwCGeoRefDQ.validationStateprovinceFound("Queensland", "Not an authority").getComment().length() > 0);
	}

	/**
	 * Alpha-3 and numeric codes are amended to the alpha-2 code, not accepted as is.
	 */
	@Test
	public void testAmendmentCountrycodeStandardizedAlpha2Only() {
		String[][] cases = { {"USA", "US"}, {"aus", "AU"}, {"036", "AU"}, {"au", "AU"}, {"Australia", "AU"} };
		for (String[] c : cases) { 
			DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentCountrycodeStandardized(c[0]);
			assertEquals(c[0], ResultState.AMENDED.getLabel(), result.getResultState().getLabel());
			assertEquals(c[0], c[1], result.getValue().getObject().get("dwc:countryCode"));
		}
		DQResponse<AmendmentValue> result = DwCGeoRefDQ.amendmentCountrycodeStandardized("US");
		assertEquals(ResultState.NOT_AMENDED.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Timor-Leste, TL, is a country code.
	 */
	@Test
	public void testValidationCountrycodeStandardTimorLeste() {
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCountrycodeStandard("TL");
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(ComplianceValue.COMPLIANT.getLabel(), result.getValue().getLabel());
		result = DwCGeoRefDQ.validationCountrycodeStandard("TLa");
		assertEquals(ComplianceValue.NOT_COMPLIANT.getLabel(), result.getValue().getLabel());
	}

	/**
	 * The default bdqval:spatialBufferInMeters of the centre of country Test is 5000, not 3000.
	 */
	@Test
	public void testissueCoordinatesCenterofcountryDefaultBuffer() {
		// about 4 km north of the point that is a centroid of Australia
		DQResponse<IssueValue> result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("-24.937", "136.188", "AU", "", null, null);
		assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
		assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
		// with an explicit 3000 m buffer the same point is outside
		result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("-24.937", "136.188", "AU", "", "3000", null);
		assertEquals(IssueValue.NOT_ISSUE.getLabel(), result.getValue().getLabel());
	}

	/**
	 * Unsupported authorities are detected first, unusable buffers fall back to the default and
	 * a country code other than two capital letters is invalid.
	 */
	@Test
	public void testissueCoordinatesCenterofcountryEdgeCases() {
		DQResponse<IssueValue> result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("-24.937", "136.188", "AU", "", null, "Natural Earth");
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertNull(result.getValue());
		assertFalse(result.getComment().trim().isEmpty());
		// the buffer falls back to 5000 m when it can't be used
		for (String buffer : new String[] { "NaN", "Infinity", "-5", "abc" }) { 
			result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("-24.937", "136.188", "AU", "", buffer, null);
			assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
			assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
		}
		for (String code : new String[] { "au", "AUS", "A'", " AU", "%%" }) { 
			result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("-24.937", "136.188", code, "", null, null);
			assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
			assertNull(result.getValue());
			assertFalse(result.getComment().trim().isEmpty());
		}
		result = DwCGeoRefDQ.issueCoordinatesCenterofcountry("NaN", "136.188", "AU", "", null, null);
		assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	}

	/**
	 * Authorities other than WoRMS for bdqval:taxonIsMarine and the union of land and minor islands 
	 * for bdqval:geospatialLand are not supported, which is detected before any service is called.
	 */
	@Test
	public void testvalidationCoordinatesTerrestrialmarineUnsupportedAuthorities() {
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesTerrestrialmarine("-24.9", "136.2", "Puma concolor", "WoRMS", "Natural Earth", "noassumption", "3000");
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertFalse(result.getComment().trim().isEmpty());
		result = DwCGeoRefDQ.validationCoordinatesTerrestrialmarine("-24.9", "136.2", "Puma concolor", "Catalogue of Life", "NE_LAND_UNION_ISLANDS", "noassumption", "3000");
		assertEquals(ResultState.EXTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
		assertFalse(result.getComment().trim().isEmpty());
	}

	/**
	 * Test method for issueCoordinatesCenterofcountry()
	 */
	@Test
	public void testissueCoordinatesCenterofcountry() {
		
		String decimalLatitude = "foo";
		String decimalLongitude = "";
		String countryCode = "AU";
		String coordinateUncertaintyInMeters = "";
	    DQResponse<IssueValue> result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
	
	    decimalLatitude = "10.45";
		decimalLongitude = "-4.5";
		countryCode = "AU";
		coordinateUncertaintyInMeters = "";
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.NOT_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    decimalLatitude = "-24.973";
		decimalLongitude = "136.188";
		countryCode = "AU";
		coordinateUncertaintyInMeters = "";
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    decimalLatitude = "41.90";
		decimalLongitude = "12.452";
		countryCode = "IT";  // Holy See
		coordinateUncertaintyInMeters = "";
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    decimalLatitude = "42.833";
		decimalLongitude = "12.833";
		countryCode = "IT";  // Geolocate
		coordinateUncertaintyInMeters = "";
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    decimalLatitude = "42.833";
		decimalLongitude = "12.833";
		countryCode = "IT";  // Geolocate
		coordinateUncertaintyInMeters = "1500";
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.POTENTIAL_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    decimalLatitude = "42.833";
		decimalLongitude = "12.833";
		countryCode = "IT";  // Geolocate
		coordinateUncertaintyInMeters = "284000";  // approximates size of country
	    result = DwCGeoRefDQ.issueCoordinatesCenterofcountry(decimalLatitude,decimalLongitude,countryCode, coordinateUncertaintyInMeters, null, null);
	    logger.debug(result.getComment());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	    assertEquals(ResultState.RUN_HAS_RESULT.getLabel(), result.getResultState().getLabel());
	    assertEquals(IssueValue.NOT_ISSUE.getLabel(), result.getValue().getLabel());
	    
	    
	}

	/**
	 * Test method for {@link org.filteredpush.qc.georeference.DwCGeoRefDQ#validationCoordinatesTerrestrialmarine(java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String, java.lang.String)}
	 * with empty or uninterpretable coordinates, which must be INTERNAL_PREREQUISITES_NOT_MET 
	 * rather than throwing a NumberFormatException.  These cases are decided before the 
	 * taxonIsMarine service is consulted, so they need no network access.
	 */
	@Test
	public void testValidationCoordinatesTerrestrialmarineEmptyCoordinates() {
		String scientificName = "Orcinus orca";
		String[][] coordinates = { 
				{ "", "-28.85" }, 
				{ "-15.23", "" }, 
				{ "", "" }, 
				{ null, null }, 
				{ " ", "-28.85" }, 
				{ "foo", "-28.85" }, 
				{ "-15.23", "200" } 
		};
		for (String[] coordinate : coordinates) { 
			DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesTerrestrialmarine(coordinate[0], coordinate[1], scientificName, null, null, null, null);
			logger.debug(result.getComment());
			assertEquals(ResultState.INTERNAL_PREREQUISITES_NOT_MET.getLabel(), result.getResultState().getLabel());
			assertNull(result.getValue());
			assertFalse(GEOUtil.isEmpty(result.getComment()));
		}
	}

	private static void assertStateProvince(ResultState state, ComplianceValue value, String lat, String lng, String stateProvince, String authority, String buffer) { 
		DQResponse<ComplianceValue> result = DwCGeoRefDQ.validationCoordinatesStateprovinceConsistent(lat, lng, stateProvince, authority, buffer);
		assertEquals(stateProvince, state, result.getResultState());
		assertEquals(stateProvince, value, result.getValue());
		assertFalse(GEOUtil.isEmpty(result.getComment()));
	}

	@Test
	public void testStateprovinceConsistentNameAlt() { 
		ResultState has = ResultState.RUN_HAS_RESULT;
		ResultState internal = ResultState.INTERNAL_PREREQUISITES_NOT_MET;
		String[] istanbul = {"41.01", "28.97"};
		for (String name : new String[] {"Istanbul", "İstanbul", "İSTANBUL", "Constantinople", "Stamboul", " Istanbul "}) { 
			assertStateProvince(has, ComplianceValue.COMPLIANT, istanbul[0], istanbul[1], name, null, null);
		}
		assertStateProvince(has, ComplianceValue.COMPLIANT, "38.42", "27.14", "İzmir", null, null);
		assertStateProvince(has, ComplianceValue.NOT_COMPLIANT, "38.42", "27.14", "İstanbul", null, null);
		assertStateProvince(has, ComplianceValue.COMPLIANT, "40.41", "49.87", "Baku city", null, null);
		// parts of an entry, values with the list separator, wildcards and the escape character are not matches
		for (String name : new String[] {"stanbul", "Constantinop", "İstanbul|Constantinople", "İstanbul|", "|Constantinople", "Ist%", "İstanb_l", "Constantinople\\", "Calif", "Istanbul,"}) { 
			assertStateProvince(internal, null, istanbul[0], istanbul[1], name, null, null);
		}
	}

	@Test
	public void testStateprovinceConsistentPrerequisites() { 
		ResultState external = ResultState.EXTERNAL_PREREQUISITES_NOT_MET;
		ResultState internal = ResultState.INTERNAL_PREREQUISITES_NOT_MET;
		ResultState has = ResultState.RUN_HAS_RESULT;
		// only the specified source authority is supported
		for (String authority : new String[] {"Getty TGN", "datahub", "NE_10m_admin_0_countries", "ADM1 boundaries union EEZ", "not an authority"}) { 
			assertStateProvince(external, null, "41.01", "28.97", "Istanbul", authority, null);
		}
		assertStateProvince(has, ComplianceValue.COMPLIANT, "41.01", "28.97", "Istanbul", "10m-admin-1 boundaries", null);
		// invalid coordinates
		for (String[] point : new String[][] {{"95", "28.97"}, {"41.01", "200"}, {"NaN", "28.97"}, {"41.01", "Infinity"}, {"abc", "28.97"}, {"", "28.97"}, {"41.01", ""}}) { 
			assertStateProvince(internal, null, point[0], point[1], "Istanbul", null, null);
		}
		assertStateProvince(internal, null, "41.01", "28.97", "", null, null);
		// an unusable buffer is the default of 3000 m
		for (String buffer : new String[] {"-5", "NaN", "Infinity", "3 km", "", null}) { 
			assertStateProvince(has, ComplianceValue.COMPLIANT, "41.01", "28.97", "Istanbul", null, buffer);
		}
		assertStateProvince(has, ComplianceValue.NOT_COMPLIANT, "38.42", "27.14", "Istanbul", null, "0");
	}
}
