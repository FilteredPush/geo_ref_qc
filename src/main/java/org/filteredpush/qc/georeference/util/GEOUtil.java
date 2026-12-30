package org.filteredpush.qc.georeference.util;

import java.awt.geom.Path2D;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.measure.Unit;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.filteredpush.qc.georeference.SourceAuthorityException;
import org.geotools.api.data.SimpleFeatureSource;
import org.geotools.api.feature.Property;
import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.filter.Filter;
import org.geotools.api.metadata.quality.PositionalAccuracy;
import org.geotools.api.metadata.quality.QuantitativeResult;
import org.geotools.api.metadata.quality.Result;
import org.geotools.api.parameter.ParameterNotFoundException;
import org.geotools.api.geometry.MismatchedDimensionException;
import org.geotools.api.geometry.Position;
import org.geotools.geometry.Position2D;
import org.geotools.geometry.Position3D;
import org.geotools.api.referencing.FactoryException;
import org.geotools.api.referencing.NoSuchAuthorityCodeException;
import org.geotools.api.referencing.ReferenceIdentifier;
import org.geotools.api.referencing.crs.CRSAuthorityFactory;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.api.referencing.crs.GeographicCRS;
import org.geotools.api.referencing.datum.Datum;
import org.geotools.api.referencing.datum.Ellipsoid;
import org.geotools.api.referencing.operation.CoordinateOperation;
import org.geotools.api.referencing.operation.TransformException;
import org.geotools.api.referencing.operation.MathTransform;
import org.geotools.api.util.GenericName;
import org.geotools.api.util.Record;
import org.geotools.data.simple.SimpleFeatureCollection;
import org.geotools.data.simple.SimpleFeatureIterator;
import org.geotools.filter.text.cql2.CQLException;
import org.geotools.filter.text.ecql.ECQL;
import org.geotools.geometry.jts.JTS;
import org.geotools.measure.Units;
import org.geotools.referencing.CRS;
import org.geotools.referencing.GeodeticCalculator;
import org.geotools.referencing.operation.DefaultCoordinateOperationFactory;
import org.geotools.referencing.operation.transform.NADCONTransform;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.proj4j.CoordinateTransform;
import org.locationtech.proj4j.CoordinateTransformFactory;


/**
 * <p>GEOUtil class.</p>
 *
 * @author mole
 * @version $Id: $Id
 */
public class GEOUtil {
    private static final Log logger = LogFactory.getLog(GEOUtil.class);

	/**
	 * Equatorial radius of the Earth in kilometers (GRS80).
	 */
	private static double EARTH_EQUATORIAL_RADIUS_KM = 6378.138;
	
	/**
	 * Conversion factor for fathoms to meters, using fathom as 6 imperial feet, not 6 US State Plane Feet.
	 */
	public static double FATHOMS_TO_METERS = 1.8288;
	
	/**
	 * Conversion factor for feet to meters
	 */
	public static double FEET_TO_METERS = 0.3048;
	
	/** 
	 * Conversion factor for yards to meters.
	 */
	public static double YARDS_TO_METERS = 0.9144;
	
	/**
	 * Conversion factor for miles to meters.
	 */
	public static double MILES_TO_METERS = 1609.344;
	
	// GRS80 value for the equatorial radius of the Earth = 6,378,138.0 meters.
	// IERS value for the equatorial radius of the Earth =  6,378,136.3 meters.
	// Wikipedia/Australian Geodetic Datum mean equatorial radius = 6,378,160.0 meters.
	// CRC Mean radius of the Earth: 6370949.0 meters
	
	/**
	 * Mean radius of the Earth in meters (CRC).
	 */
	private static double EARTH_MEAN_RADIUS_METERS = 6370949.0d;  // Mean radius, from CRC
	
	/** 
	 * List of codes that apply to geographic coordinate reference systems
	 */
	public static Set<String> geographicCodes;
	
	/**
	 * Map of names for geographic coordinate reference systems and their EPSG codes.
	 */
	public static Map<String,String> geographicEPSGNamesCodes;
	
	public static Map<String,String> geographicDatumEPSGNamesCodes;
	
	public static Map<String,String> geographicEllipsoidEPSGNamesCodes;
	
	public static Map<String,String> geographicEPSGNamesCodesCI;
	
	public static Map<String,String> geographicDatumEPSGNamesCodesCI;
	
	public static Map<String,String> geographicEllipsoidEPSGNamesCodesCI;
	
	/**
	 * <p>getDistanceKm.</p>
	 *
	 * @param lat1 a double.
	 * @param lng1 a double.
	 * @param lat2 a double.
	 * @param lng2 a double.
	 * @return a double.
	 */
	public static double getDistanceKm(double lat1, double lng1, double lat2, double lng2)
	{
	   double radLat1 = Math.toRadians(lat1);
	   double radLat2 = Math.toRadians(lat2);
	   double a = radLat1 - radLat2;
	   double b = Math.toRadians(lng1) - Math.toRadians(lng2);

	   double s = 2d * Math.asin(Math.sqrt(Math.pow(Math.sin(a/2d),2d) + Math.cos(radLat1)*Math.cos(radLat2)*Math.pow(Math.sin(b/2d),2d)));
	   s = s * EARTH_EQUATORIAL_RADIUS_KM;
	   s = Math.round(s * 10000) / 10000;
	   return s;
	}

	/**
	 * Calculate distance in meters between two points on the Earth's surface using the Haversine formula,
	 * which maintains accuracy even when points are a short distance apart.
	 *
	 * @param lat1 latitude of the first point
	 * @param lon1 longitude of the first point
	 * @param lat2 latitude of the second point
	 * @param lon2 longitude of the second point
	 * @return great circle distance between the two points in meters.
	 */
	public static long calcDistanceHaversineMeters(double lat1, double lon1, double lat2, double lon2) {

		double lat1r = Math.toRadians(lat1);
		double lat2r = Math.toRadians(lat2);
		double long1r = Math.toRadians(lon1);
		double long2r = Math.toRadians(lon2);
	    double deltaLat = lat2r - lat1r;
	    double deltaLon = long2r - long1r;
	    double a = Math.pow((Math.sin(deltaLat/2.0d)), 2) + Math.cos(lat1r) * Math.cos(lat2r) * Math.pow((Math.sin(deltaLon/2.0d)), 2);
	    double c = 2.0d * Math.atan2(Math.sqrt(a), Math.sqrt(1.0d-a));
	    long distance = Math.round(EARTH_MEAN_RADIUS_METERS * c);

	    return distance;
	}
	
	/**
	 * <p>convertLatLongDecimal.</p>
	 *
	 * @param degrees a int.
	 * @param minutes a {@link java.lang.Integer} object.
	 * @param seconds a {@link java.lang.Integer} object.
	 * @return a {@link org.filteredpush.qc.georeference.util.DegreeWithPrecision} object.
	 */
	public static DegreeWithPrecision convertLatLongDecimal(int degrees, Integer minutes, Integer seconds) { 
		double deg = degrees;
		int precision = 0;
		if (minutes==null && seconds==null) { 
			deg = degrees;
			precision = 0;
		}
		if (minutes!=null&&seconds==null) { 
		    deg = degrees + (minutes / 60d);
		    precision = 2;
		}
		if (minutes!=null&&seconds==null) { 
		    deg = degrees + (minutes/60d) + ((seconds/60d)/60d);
		    precision = 5;
		}
		return new DegreeWithPrecision(deg,precision);
	}
	
	
	// Recognize type of string 
	/*  D = degree
	 *  M = minute
	 *  S = second
	 *  N = N/S, E/W 
	 *  - = sign = S/W
	 *  d = degree sign
	 *  
	 *  Decimal Degrees
	 *  DD.DDDDD[d]N
	 *  [-]DD.DDDDD[d]
	 *  
	 *  Decimal Minutes
	 *  DDMM.MMN
	 *  DDd MM.MM'N
	 *  [-]DDd MM.MM
	 *  
	 *  DMS
	 *  DD MM SS.SN
	 *  DDdMM'SS.S"N
	 *  [-]DD MM SS.S
     *  [-]DDdMM'SS.S"
	 *  DD MM SSN
	 *  DDdMM'SS"N
	 *  [-]DD MM SS
     *  [-]DDdMM'SS"
	 */
	
	/**
	 * Parse an input latitude or longitute string if it fits a recognized pattern
	 * and return a decimal latitude or longitude value.
	 *
	 * @param input a string containing a verbatim value for a latitude or longitude
	 * @return a decimal degrees representation of the input or null if not able to
	 * interpret.
	 */
	public static Double parseVerbatimLatLongToDecimalDegree(String input) { 
		Double retval = null;
		
		// TODO: support appropriate number of significant digits for d m s and d m.m
		
		logger.debug(input);
		
		if (!GEOUtil.isEmpty(input)) { 
			
			input = input.trim();
			
			if (input.matches("^[0-9]{1,3}([.][0-9]+){0,1}[NnEe °d]*$")) { 
				// DD.DDDDD N
				retval = Double.parseDouble(input.replaceAll("[NnEe °d]",""));
				if (retval > 360d) { 
					retval = null;
				}
				if (input.contains("N") || input.contains("n")) { 
					if (retval > 90) { 
						retval = null;
					}
				}
 			} else if (input.matches("^[-]{0,1}[0-9]{1,3}([.][0-9]+){0,1}[SsWw °d]*$")) { 
				// DD.DDDDD S
				retval = -Double.parseDouble(input.replaceAll("[-SsWw °d]",""));
				if (retval < -180d) {
					retval = null;
				}
				if (input.contains("S") || input.contains("s")) { 
					if (retval < -90) { 
						retval = null;
					}
				}
 			} else if (input.matches("^[0-9]{1,3}[ °d]+[0-9]{1,2}([.][0-9]+){0,1}['NnEe ]*$")) { 
 				//  DDd MM.MM'N
 				String degreeBit = input.split("[ °d]")[0];
 				String minuteBit = input.replaceFirst("^[0-9]{1,3}[ °d]+", "");
				Double degrees = Double.parseDouble(degreeBit.replaceAll("[NnEe °d']",""));
				Double minutes = Double.parseDouble(minuteBit.replaceAll("[NnEe °d']",""));
				retval = degrees + (minutes/60d);
				if (retval > 180d) {
					retval = null;
				}
				if (input.contains("N") || input.contains("n")) { 
					if (retval > 90) { 
						retval = null;
					}
				}
 			} else if (input.matches("^[-]{0,1}[0-9]{1,3}[ °d]+[0-9]{1,2}([.][0-9]+){0,1}['SsWw ]*$")) { 
 				//  DDd MM.MM'S
 				String degreeBit = input.split("[ °d]")[0];
 				String minuteBit = input.replaceFirst("^[-]{0,1}[0-9]{1,3}[ °d]+", "");
				Double degrees = Double.parseDouble(degreeBit.replaceAll("[-SsWw °d']",""));
				Double minutes = Double.parseDouble(minuteBit.replaceAll("[-SsWw °d']",""));
				retval = -(degrees + (minutes/60d));
				if (retval < -180d) {
					retval = null;
				}
				if (input.contains("N") || input.contains("n")) { 
					if (retval < -90) { 
						retval = null;
					}
				}
 			} else if (input.matches("^([0-9]{1,3})[ °d]+([0-9]{1,2})[' ]+([0-9]{1,2}([.][0-9]+){0,1})[\"+ '\"' + \"NnEe ]*$")) { 
 				//  DDdMM'SS.S"N
 				Pattern dmsPattern = Pattern.compile("^([0-9]{1,3})[ °d]+([0-9]{1,2})[' ]+([0-9]{1,2}([.][0-9]+){0,1})["+ '"' + "NnEe ]*$");
 				Matcher dmsMatcher = dmsPattern.matcher(input);
 				System.out.println(dmsMatcher.matches());
 				System.out.println(dmsMatcher.group(0));
 				String degreeBit = dmsMatcher.group(1);
 				String minuteBit = dmsMatcher.group(2);
 				String secondBit = dmsMatcher.group(3);
				Double degrees = Double.parseDouble(degreeBit);
				Double minutes = Double.parseDouble(minuteBit);
				Double seconds = Double.parseDouble(secondBit);
				retval = degrees + (minutes/60d) + ((seconds/60d)/60d); 
				if (retval > 180d) {
					retval = null;
				}
				if (input.contains("N") || input.contains("n")) { 
					if (retval > 90) { 
						retval = null;
					}
				}
 			} else if (input.matches("^[-]{0,1}([0-9]{1,3})[ °d]+([0-9]{1,2})[' ]+([0-9]{1,2}([.][0-9]+){0,1})[\"+ '\"' + \"SsWw ]*$")) { 
 				//  DDdMM'SS.S"N
 				Pattern dmsPattern = Pattern.compile("^[-]{0,1}([0-9]{1,3})[ °d]+([0-9]{1,2})[' ]+([0-9]{1,2}([.][0-9]+){0,1})["+ '"' + "SsWw ]*$");
 				Matcher dmsMatcher = dmsPattern.matcher(input);
 				logger.debug(dmsMatcher.matches());
 				String degreeBit = dmsMatcher.group(1);
 				String minuteBit = dmsMatcher.group(2);
 				String secondBit = dmsMatcher.group(3);
				Double degrees = Double.parseDouble(degreeBit);
				Double minutes = Double.parseDouble(minuteBit);
				Double seconds = Double.parseDouble(secondBit);
				retval = - (degrees + (minutes/60d) + ((seconds/60d)/60d)); 
				if (retval < -180d) {
					retval = null;
				}
				if (input.contains("S") || input.contains("s")) { 
					if (retval < -90) { 
						retval = null;
					}
				}				
 			} 
		}
		
		return retval;
	}
	 
    /**
     * Test to see if an x/y coordinate is inside any of a set of polygons.
     *
     * @param polygonSet a {@link java.util.Set} object.
     * @param Xvalue a double.
     * @param Yvalue a double.
     * @param invertSense true to invert the result, false to keep the result unchanged.
     * @return true if the x/y value is inside polygonSet and invertSense is false
     *         false if the x/y value is outside polygonSet and invertSense is false
     *         false if the x/y value is insidePolygonSet and invertSense is true
     *         true if the x/y value is outside polygonSet and invertSense is true
     */
    public static boolean isInPolygon(Set<Path2D> polygonSet, double Xvalue, double Yvalue, boolean invertSense){
        boolean foundInPolygon = GEOUtil.isInPolygon(polygonSet, Xvalue, Yvalue);
        if (invertSense) { foundInPolygon = ! foundInPolygon; } 
        return foundInPolygon;
    } 	
    
    /**
     * Test to see if a point is on land
     *
     * @param Xvalue a decimal longitude expressed as a double
     * @param Yvalue a decimal latitude expressed as a double
     * @param invertSense true to invert the result, false to keep the result unchanged.
     *    that is, if invertSense is true, make this a test of is marine.
     * @return true if the x/y value is inside land and invertSense is false
     *         false if the x/y value is outside land and invertSense is false
     *         false if the x/y value is inside land and invertSense is true
     *         true if the x/y value is outside land and invertSense is true
     */
    public static boolean isOnLand(double Xvalue, double Yvalue, boolean invertSense) { 
    	boolean result = false;
    	
    	GISDataLoader loader = new GISDataLoader();
    	
    	result = loader.pointIsWithinLand(Xvalue, Yvalue, invertSense);
    	
    	return result;
    }
    
    /**
     * Test to see if a point is on land, with a spatial buffer
     *
     * @param Xvalue a decimal longitude expressed as a double
     * @param Yvalue a decimal latitude expressed as a double
     * @param invertSense true to invert the result, false to keep the result unchanged.
     *    that is, if invertSense is true, make this a test of is marine.
     * @return true if the x/y value is inside land and invertSense is false
     *         false if the x/y value is outside land and invertSense is false
     *         false if the x/y value is inside land and invertSense is true
     *         true if the x/y value is outside land and invertSense is true
     * @param bufferInMeters a double.
     * @throws SourceAuthorityException 
     */
    public static boolean isOnOrNearLand(double Xvalue, double Yvalue, boolean invertSense, double bufferInMeters) throws SourceAuthorityException { 
    	boolean result = false;
    	
    	double bufferKm = bufferInMeters/1000;
    	
    	GISDataLoader loader = new GISDataLoader();
    	
    	result = loader.pointIsWithinOrNearLand(Xvalue, Yvalue, invertSense,bufferKm);
    	
    	return result;
    }
 
    /**
     * Test to see if an x/y coordinate is inside any of a set of polygons.
     *
     * @param polygonSet a {@link java.util.Set} object.
     * @param Xvalue a double.
     * @param Yvalue a double.
     * @return true if the x/y value is inside polygonSet
     *         false if the x/y value is outside or on a boundary of polygonSet
     */
    public static boolean isInPolygon(Set<Path2D> polygonSet, double Xvalue, double Yvalue){
        Boolean foundInPolygon = false;
        Iterator it = polygonSet.iterator();
        while(it.hasNext()){
            Path2D poly=(Path2D)it.next();
            if (poly.contains(Xvalue, Yvalue)) {
                //System.out.println("Found in polygon");
                foundInPolygon = true;
            }
        }
        return foundInPolygon;
    }    
	
	/**
	 * Test to see if a point is within a country, using the Natural Earth admin 0 countries 
	 * shapefile (land boundaries only, not including exclusive economic zones).
	 *
	 * @param country the name of the country, matched case insensitively against NAME in the shapefile.
	 * @param latitude of the point to check, in decimal degrees.
	 * @param longitude of the point to check, in decimal degrees.
	 * @return true if the point is within the named country, false if not, or if the country 
	 *   is not found, or on an error reading the shapefile.
	 */
	public static boolean isPointInCountry(String country, double latitude, double longitude) { 
		boolean result = false;
        URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_0_countries.shp");
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(countryShapeFile);
		    Filter filter = ECQL.toFilter("NAME ILIKE '"+ escapeForILike(country) +"' AND CONTAINS(the_geom, POINT(" + Double.toString(longitude) + " " + Double.toString(latitude) + "))");
		    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
		    result = !collection.isEmpty();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (CQLException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return result;
	}
	
	/** The distance from land (200 nautical miles) at and beyond which a point that is in no boundary is in the high seas. */
	public static final double HIGH_SEAS_DISTANCE_METERS = 370400d;

	/**
	 * The country that a point is attributed to by {@link GEOUtil#getCountryForPoint(double, double)}.
	 */
	public static final class CountryForPoint {
		private final String countryCode3;
		private final boolean highSeas;
		private final String comment;

		CountryForPoint(String countryCode3, boolean highSeas, String comment) {
			this.countryCode3 = countryCode3;
			this.highSeas = highSeas;
			this.comment = comment;
		}

		/** @return the ISO three letter code of the single country the point is attributed to, null if none. */
		public String getCountryCode3() { return countryCode3; }

		/** @return true if the point is in no boundary and 200 nautical miles or more from land. */
		public boolean isHighSeas() { return highSeas; }

		/** @return why the point is attributed to no country, or null. */
		public String getComment() { return comment; }
	}

	/**
	 * Given a decimal latitude and decimal longitude, find the single country (alpha-3 code) that the point
	 * is attributable to in the merged countries and exclusive economic zones dataset.
	 * <ol>
	 * <li>The code of each polygon containing the point is normalized: where the dataset has no code
	 *  (ISO_SOV1 is -99) it is looked up from SOVEREIGNT, and if that fails (Kashmir, Somaliland) the polygon is unresolved.</li>
	 * <li>Land wins: if any containing polygon is land (SOVEREIGNT is not empty) only the land polygons count
	 *  and the sea polygons, shared or not, are ignored.  The code is that of the land polygons if they all agree and resolve.</li>
	 * <li>Otherwise, with only sea polygons, a polygon with a second sovereign (ISO_SOV2) makes the point
	 *  attributable to no single country, else the code is that of the polygons if they agree and resolve.</li>
	 * <li>With no containing polygon the point is in the high seas (code XZ is up to the caller) only if it is 
	 *  {@link #HIGH_SEAS_DISTANCE_METERS} (200 nautical miles) or more, geodesically, from land in 
	 *  ne_10m_land and ne_10m_minor_islands.</li>
	 * </ol>
	 *
	 * @param latitude to check, in decimal degrees
	 * @param longitude to check, in decimal degrees
	 * @return the result, whose country code is null and whose comment says why if no single country applies.
	 * @throws IOException if a shapefile can not be read.
	 */
	public static CountryForPoint getCountryForPoint(double latitude, double longitude) throws IOException { 
		URL combinedShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/merged_countries_and_eez.shp");
		SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(combinedShapeFile);
		List<SimpleFeature> land = new ArrayList<SimpleFeature>();
		List<SimpleFeature> sea = new ArrayList<SimpleFeature>();
		try { 
			Filter filter = ECQL.toFilter("CONTAINS(the_geom, POINT(" + Double.toString(longitude) + " " + Double.toString(latitude) + "))");
			SimpleFeatureCollection collection = featureSource.getFeatures(filter);
			// close the iterator, an unclosed iterator leaves a shapefile reader open, holding locks on the .shp and .dbf 
			try (SimpleFeatureIterator i = collection.features()) { 
				while (i.hasNext()) { 
					SimpleFeature feature = i.next();
					if (GEOUtil.isEmpty(attributeText(feature, "SOVEREIGNT"))) { 
						sea.add(feature);
					} else { 
						land.add(feature);
					}
				}
			}
		} catch (CQLException e) {
			throw new IOException(e.getMessage(), e);
		}
		if (land.isEmpty() && sea.isEmpty()) { 
			if (isFartherFromLand(latitude, longitude, HIGH_SEAS_DISTANCE_METERS)) { 
				return new CountryForPoint(null, true, null);
			}
			return new CountryForPoint(null, false, "The coordinate lies in no boundary, but within 200 nautical miles of land.");
		}
		boolean isLand = !land.isEmpty();
		List<SimpleFeature> features = isLand ? land : sea;
		String code = null;
		for (SimpleFeature feature : features) { 
			if (!isLand && !GEOUtil.isEmpty(attributeText(feature, "ISO_SOV2"))) { 
				return new CountryForPoint(null, false, "The coordinate lies in a boundary shared by more than one country.");
			}
			String featureCode = attributeText(feature, "ISO_SOV1");
			if (featureCode.equals("-99")) { 
				// the dataset has no code for France, Norway and others: use the sovereign
				featureCode = CountryLookup.lookupCode3FromCodeName(attributeText(feature, "SOVEREIGNT"));
			}
			if (featureCode == null) { 
				return new CountryForPoint(null, false, "No country code could be found for the sovereign ["+ attributeText(feature, "SOVEREIGNT") +"] of the boundary containing the coordinate.");
			}
			if (code == null) { 
				code = featureCode;
			} else if (!code.equals(featureCode)) { 
				return new CountryForPoint(null, false, "The coordinate lies in the boundaries of more than one country.");
			}
		}
		return new CountryForPoint(code, false, null);
	}

	private static String attributeText(SimpleFeature feature, String name) { 
		Object value = feature.getAttribute(name);
		return value==null ? "" : value.toString();
	}

	/** Holds the geometries of the land datasets, read on first use. */
	private static final class LandGeometries { 
		static final List<org.locationtech.jts.geom.Geometry> GEOMETRIES = new ArrayList<org.locationtech.jts.geom.Geometry>();
		static boolean loaded = false;

		static synchronized List<org.locationtech.jts.geom.Geometry> get() throws IOException { 
			if (!loaded) { 
				List<org.locationtech.jts.geom.Geometry> read = new ArrayList<org.locationtech.jts.geom.Geometry>();
				for (String name : new String[] { "ne_10m_land", "ne_10m_minor_islands" }) { 
					URL shapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/" + name + ".shp");
					SimpleFeatureSource source = SharedShapefiles.getFeatureSource(shapeFile);
					try (SimpleFeatureIterator i = source.getFeatures().features()) { 
						while (i.hasNext()) { 
							Object geometry = i.next().getDefaultGeometry();
							if (geometry instanceof org.locationtech.jts.geom.Geometry) { 
								read.add((org.locationtech.jts.geom.Geometry) geometry);
							}
						}
					}
				}
				GEOMETRIES.addAll(read);
				loaded = true;
			}
			return GEOMETRIES;
		}
	}

	/**
	 * Is a point at least a geodesic distance (WGS84) from all land in the Natural Earth ne_10m_land and
	 * ne_10m_minor_islands (land includes Antarctica)?
	 *
	 * @param latitude of the point
	 * @param longitude of the point
	 * @param distanceMeters the distance in meters.
	 * @return true if the point is not on land and no land lies closer than distanceMeters to it.
	 * @throws IOException if a shapefile can not be read.
	 */
	public static boolean isFartherFromLand(double latitude, double longitude, double distanceMeters) throws IOException { 
		return !GeodesicDistance.isWithin(LandGeometries.get(), latitude, longitude, Math.nextDown(distanceMeters));
	}

	/**
	 * Is a point on or within a geodesic distance of land (the Natural Earth ne_10m_land and ne_10m_minor_islands)?
	 *
	 * @param latitude of the point
	 * @param longitude of the point
	 * @param distanceKm the buffer in km
	 * @return true if the point is on land or within distanceKm of land
	 * @throws IOException if a shapefile can not be read.
	 */
	public static boolean isNearLand(double latitude, double longitude, double distanceKm) throws IOException { 
		return GeodesicDistance.isWithin(LandGeometries.get(), latitude, longitude, distanceKm * 1000d);
	}

	/**
	 * Test to see if a point is near (to a specified distance in km) or within a country.
	 *
	 * @param country a {@link java.lang.String} object.
	 * @param latitude a double.
	 * @param longitude a double.
	 * @param distanceKm a double.
	 * @return true if latitude/longitude is inside or within distanceKm of any part of country.
	 */
	public static boolean isPointNearCountry(String country, double latitude, double longitude, double distanceKm) { 
		URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_0_countries.shp");
		try {
			return isNearFeatures(countryShapeFile, "NAME ILIKE '"+ escapeForILike(country) +"'", latitude, longitude, distanceKm);
		} catch (IOException e) {
			logger.debug(e.getMessage());
		}
		return false;
	}	
	
	/**
	 * Test to see if a point is near (to a specified distance in km) or within a country including
	 * Marine Exclusive Economic Zones.
	 *
	 * @param countryCode three letter country code
	 * @param latitude of point to check
	 * @param longitude of point to check
	 * @param distanceKm buffer distance in km.
	 * @return true if latitude/longitude is inside or within a geodesic distance of distanceKm of any part of country or EEZ.
	 */
	public static boolean isPointNearCountryPlusEEZ(String countryCode, double latitude, double longitude, double distanceKm) { 
		try {
			return isPointNearCountryPlusEEZOrThrow(countryCode, latitude, longitude, distanceKm);
		} catch (IOException e) {
			logger.debug(e.getMessage());
		}
		return false;
	}

	/**
	 * As {@link #isPointNearCountryPlusEEZ(String, double, double, double)}, but a failure to read the
	 * data set is thrown instead of being reported as no match.
	 *
	 * @param countryCode three letter country code
	 * @param latitude of point to check
	 * @param longitude of point to check
	 * @param distanceKm buffer distance in km.
	 * @return true if the point is inside or within a geodesic distance of distanceKm of any part of country or EEZ.
	 * @throws IOException if the data set can not be read.
	 */
	public static boolean isPointNearCountryPlusEEZOrThrow(String countryCode, double latitude, double longitude, double distanceKm) throws IOException { 
		URL combinedShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/merged_countries_and_eez.shp");
		return isNearFeatures(combinedShapeFile, "ISO_SOV1 ILIKE '"+ escapeForILike(countryCode) +"'", latitude, longitude, distanceKm);
	}

	/**
	 * Is a point on, within or within a geodesic distance of the geometry of any feature of a shapefile
	 * that satisfies a condition?  The distance is the same in every direction and wraps at the antimeridian.
	 *
	 * @param shapeFile the shapefile to read
	 * @param condition an ECQL condition selecting the features (without any distance condition)
	 * @param latitude of the point
	 * @param longitude of the point
	 * @param distanceKm the buffer in km
	 * @return true if the point is on, within or within distanceKm of a selected geometry
	 * @throws IOException if the shapefile can not be read or the condition is invalid
	 */
	static boolean isNearFeatures(URL shapeFile, String condition, double latitude, double longitude, double distanceKm) throws IOException { 
		for (org.locationtech.jts.geom.Geometry geometry : selectedGeometries(shapeFile, condition)) { 
			if (GeodesicDistance.isWithin(geometry, latitude, longitude, distanceKm * 1000d)) { 
				return true;
			}
		}
		return false;
	}

	/** Geometries selected by a condition, kept for the next call: reading a country's EEZ is slower than testing a point against it. */
	private static final int SELECTED_GEOMETRIES_CACHED = 16;
	private static final Map<String, List<org.locationtech.jts.geom.Geometry>> SELECTED_GEOMETRIES =
			new java.util.LinkedHashMap<String, List<org.locationtech.jts.geom.Geometry>>(32, 0.75f, true) {
				private static final long serialVersionUID = 1L;
				@Override
				protected boolean removeEldestEntry(Map.Entry<String, List<org.locationtech.jts.geom.Geometry>> eldest) {
					return size() > SELECTED_GEOMETRIES_CACHED;
				}
			};

	private static List<org.locationtech.jts.geom.Geometry> selectedGeometries(URL shapeFile, String condition) throws IOException { 
		String key = shapeFile.toString() + "|" + condition;
		synchronized (SELECTED_GEOMETRIES) { 
			List<org.locationtech.jts.geom.Geometry> cached = SELECTED_GEOMETRIES.get(key);
			if (cached != null) { 
				return cached;
			}
		}
		List<org.locationtech.jts.geom.Geometry> geometries = new ArrayList<org.locationtech.jts.geom.Geometry>();
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(shapeFile);
			SimpleFeatureCollection collection = featureSource.getFeatures(ECQL.toFilter(condition));
			try (SimpleFeatureIterator i = collection.features()) { 
				while (i.hasNext()) { 
					Object geometry = i.next().getDefaultGeometry();
					if (geometry instanceof org.locationtech.jts.geom.Geometry) { 
						geometries.add((org.locationtech.jts.geom.Geometry) geometry);
					}
				}
			}
		} catch (CQLException e) {
			throw new IOException("Invalid filter: " + e.getMessage(), e);
		}
		synchronized (SELECTED_GEOMETRIES) { 
			SELECTED_GEOMETRIES.put(key, geometries);
		}
		return geometries;
	}

	/**
	 * Is a given point inside a primary division (state/province) of a given country.
	 *
	 * @param country a {@link java.lang.String} object.
	 * @param primaryDivision a {@link java.lang.String} object.
	 * @param latitude a double.
	 * @param longitude a double.
	 * @return a boolean.
	 */
	public static boolean isPointInPrimary(String country, String primaryDivision, double latitude, double longitude) { 
		boolean result = false;
        URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_1_states_provinces.shp");
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(countryShapeFile);
            if (country.toLowerCase().equals("united states")) { country = "United States of America"; } 
		    Filter filter = ECQL.toFilter("name ILIKE '"+ escapeForILike(primaryDivision) +"' AND admin ILIKE '"+ escapeForILike(country) +"' AND CONTAINS(the_geom, POINT(" + Double.toString(longitude) + " " + Double.toString(latitude) + "))");
		    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
		    result = !collection.isEmpty();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (CQLException e) {
			System.out.println("GEOUtil.isPointInPrimary error: " + e.getMessage());
		}
		return result;
	}

	/**
	 * Test to see if a point is near (to a specified distance in km) or within a primary division (state/province) of a given country.
	 *
	 * @param country a {@link java.lang.String} object.
	 * @param latitude a double.
	 * @param longitude a double.
	 * @param distanceKm a double.
	 * @return true if latitude/longitude is inside or within distanceKm of a primary division (state/province) of a given country.
	 * @param primaryDivision a {@link java.lang.String} object.
	 */
	public static boolean isPointNearPrimary(String country, String primaryDivision, double latitude, double longitude, double distanceKm) {
		URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_1_states_provinces.shp");
		if (country.toLowerCase().equals("united states")) { country = "United States of America"; }
		try {
			return isNearFeatures(countryShapeFile, "name ILIKE '"+ escapeForILike(primaryDivision) +"' AND admin ILIKE '"+ escapeForILike(country) +"'", latitude, longitude, distanceKm);
		} catch (IOException e) {
			logger.debug(e.getMessage());
		}
		return false;
	}
	
	/**
	 * Test to see if a point is near (to a specified distance in km) or within a
	 * primary division (state/province) without specifying the country.
	 *
	 * @param primaryDivision the primary division to look up.
	 * @param latitude a double.
	 * @param longitude a double.
	 * @param distanceKm a double.
	 * @return true if latitude/longitude is inside or within distanceKm of a primary division (state/province) of a given country.
	 */
	public static boolean isPointNearPrimaryAllowDuplicates(String primaryDivision, double latitude, double longitude, double distanceKm) {
		try {
			return isPointNearPrimaryAllowDuplicatesOrThrow(primaryDivision, latitude, longitude, distanceKm);
		} catch (IOException e) {
			logger.debug(e.getMessage());
		}
		return false;
	}

	/**
	 * As {@link #isPointNearPrimaryAllowDuplicates(String, double, double, double)}, but a failure to read the
	 * primary division data set is thrown instead of being reported as no match.
	 *
	 * @param primaryDivision the state/province to look up, matched as by {@link #primaryDivisionNameFilter(String)}
	 * @param latitude of the point
	 * @param longitude of the point
	 * @param distanceKm buffer around the geometry of the primary division, in km
	 * @return true if the point is within the buffer of a geometry of a matching primary division
	 * @throws IOException if the primary division data set cannot be read
	 */
	public static boolean isPointNearPrimaryAllowDuplicatesOrThrow(String primaryDivision, double latitude, double longitude, double distanceKm) throws IOException {
		URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_1_states_provinces.shp");
		return isNearFeatures(countryShapeFile, primaryDivisionNameFilter(primaryDivision), latitude, longitude, distanceKm);
	}

	/**
	 * ECQL condition that selects the primary division (admin-1) records that a state/province value names.
	 * The value is trimmed and matched case-insensitively against the whole of name, name_local, gn_name 
	 * and gns_name, against the whole of name_alt or against any one entry of name_alt (a list separated 
	 * by |, only when the value itself contains no |), and against the whole or the leading name of
	 * woe_label and woe_name (labels are in the form "Name, CC, Country"), so that a part of a name does
	 * not match.
	 *
	 * @param primaryDivision the value to match, null is treated as empty
	 * @return the condition, to be embedded in a filter
	 */
	public static String primaryDivisionNameFilter(String primaryDivision) { 
		String value = primaryDivision==null ? "" : primaryDivision.strip();
		String sanitized = escapeForILike(value);
		StringBuffer filterString = new StringBuffer();
		filterString.append("name ILIKE '"+ sanitized +"' ");
		filterString.append("OR name_alt ILIKE '"+ sanitized +"' ");
		if (value.indexOf('|') < 0) { 
			filterString.append("OR name_alt ILIKE '"+ sanitized +"|%' ");
			filterString.append("OR name_alt ILIKE '%|"+ sanitized +"' ");
			filterString.append("OR name_alt ILIKE '%|"+ sanitized +"|%' ");
		}
		filterString.append("OR name_local ILIKE '"+ sanitized +"' ");
		filterString.append("OR gn_name ILIKE '"+ sanitized +"' ");
		filterString.append("OR gns_name ILIKE '"+ sanitized +"' ");
		filterString.append("OR woe_label ILIKE '"+ sanitized +"' ");
		filterString.append("OR woe_label ILIKE '"+ sanitized +",%' ");
		filterString.append("OR woe_name ILIKE '"+ sanitized +"' ");
		filterString.append("OR woe_name ILIKE '"+ sanitized +",%'");
		return filterString.toString();
	}

	/**
	 * Escape a value for use as a literal inside a quoted ILIKE pattern of an ECQL filter: the escape
	 * character and the wildcards % and _ are prefixed with the escape character, and an apostrophe,
	 * which would end the quoted literal, is doubled.
	 *
	 * @param value to escape, null is treated as an empty string
	 * @return the escaped value
	 */
	public static String escapeForILike(String value) { 
		if (value==null) { 
			return "";
		}
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_").replace("'", "''");
	}

	/**
	 * <p>isCountryKnown.</p>
	 *
	 * @param country a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	public static boolean isCountryKnown(String country) { 
		boolean result = false;
        URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_0_countries.shp");
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(countryShapeFile);
		    Filter filter = ECQL.toFilter("NAME ILIKE '"+ escapeForILike(country) +"'");
		    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
		    result = !collection.isEmpty();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (CQLException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		return result;
	}	
	
	/**
	 * Is a combination of country name and primary division (state/province) name known the primary division data set.
	 *
	 * @param country a {@link java.lang.String} object.
	 * @param primaryDivision a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	public static boolean isPrimaryKnown(String country, String primaryDivision) { 
		boolean result = false;
        URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_1_states_provinces.shp");
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(countryShapeFile);
            if (country.toLowerCase().equals("united states")) { country = "United States of America"; } 
            
            String sanitizedPrimary =  escapeForILike(primaryDivision);
            StringBuffer filterString = new StringBuffer();
            filterString.append("( ");
		    filterString.append("name ILIKE '"+ sanitizedPrimary +"' "); 
            filterString.append("OR name_alt ILIKE '"+ sanitizedPrimary +"' ");
            filterString.append("OR name_local ILIKE '"+ sanitizedPrimary +"' ");
            filterString.append("OR woe_label ILIKE '"+ sanitizedPrimary +"%' ");
            filterString.append("OR woe_name ILIKE '"+ sanitizedPrimary +"'");
            filterString.append(") AND (");
		    filterString.append("admin ILIKE '"+ escapeForILike(country) +"'");
            filterString.append("OR woe_label ILIKE '%"+ escapeForILike(country) +"' ");
            filterString.append(") ");
            
		    Filter filter = ECQL.toFilter(filterString.toString());
		    // Filter filter = ECQL.toFilter("name ILIKE '"+ primaryDivision +"'");
		    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
		    if (collection!=null && collection.size()>0) { 
		        result = !collection.isEmpty();
		    }
		} catch (IOException e) {
			logger.debug(e.getMessage(),e);
		} catch (CQLException e) {
			System.out.println("GEOUtil.isPrimaryKnown error: " + e.getMessage());
		}
		return result;
	}
	
	/**
	 * Is a primary division (state/province) name known the primary division data set
	 * within any country.
	 *
	 * @param primaryDivision the state/province to look up.
	 * @return a boolean true if found, otherwise false.
	 */
	public static boolean isPrimaryAloneKnown(String primaryDivision) { 
		try {
			return isPrimaryAloneKnownOrThrow(primaryDivision);
		} catch (IOException e) {
			logger.debug(e.getMessage(),e);
		}
		return false;
	}

	/**
	 * As {@link #isPrimaryAloneKnown(String)}, but a failure to read the primary division data set
	 * is thrown instead of being reported as not found.
	 *
	 * @param primaryDivision the state/province to look up, matched as by {@link #primaryDivisionNameFilter(String)}
	 * @return true if found, otherwise false.
	 * @throws IOException if the primary division data set cannot be read
	 */
	public static boolean isPrimaryAloneKnownOrThrow(String primaryDivision) throws IOException { 
		boolean result = false;
        URL countryShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/ne_10m_admin_1_states_provinces.shp");
		try {
			SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(countryShapeFile);
            Filter filter = ECQL.toFilter(primaryDivisionNameFilter(primaryDivision));
		    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
		    result = collection!=null && !collection.isEmpty();
		} catch (CQLException e) {
			logger.debug("GEOUtil.isPrimaryAloneKnown error: " + e.getMessage());
		}
		return result;
	}

	/**
	 * Parse latitude from string and check that value is in range (-90 to 90 inclusive).
	 *
	 * @param latitude a {@link java.lang.String} object.
	 * @return parsed latitude or null if not valid
	 */
	public static Double parseLatitude(String latitude) {
		Double lat = null;

		if (latitude != null && !latitude.isEmpty()) {
			try {
				lat = Double.parseDouble(latitude);
			} catch (NumberFormatException e) { /* ignore exception and just return null lat */ }
		}

		if (lat == null || Math.abs(lat) > 90) {
			return null;
		} else {
			return lat;
		}
	}

	/**
	 * Parse longitude from string and check that value is in range (-90 to 90 inclusive).
	 *
	 * @param longitude a {@link java.lang.String} object.
	 * @return parsed longitude or null if not valid
	 */
	public static Double parseLongitude(String longitude) {
		Double lon = null;

		if (longitude != null && !longitude.isEmpty()) {
			try {
				lon = Double.parseDouble(longitude);
			} catch (NumberFormatException e) { /* ignore exception and just return null lon */ }
		}

		if (lon == null || Math.abs(lon) > 180) {
			return null;
		} else {
			return lon;
		}
	}


    /**
     * Checks coordinate consistency with country/stateProvince or checks that coordinates are not on land if flagged
     * as a marine locality
     *
     * @param country a {@link java.lang.String} object.
     * @param stateProvince a {@link java.lang.String} object.
     * @param originalLat a double.
     * @param originalLong a double.
     * @param isMarine a boolean.
     * @return true if consistent, false otherwise
     */
    public static boolean validateCoordinates(String country, String stateProvince, double originalLat, double originalLong, boolean isMarine) {
        if (!isMarine) {
            // standardize country names
			country = standardizeCountryName(country);

            // Locality not inside country or not inside primary division?
            return GEOUtil.isCountryKnown(country) && GEOUtil.isPointInCountry(country, originalLat, originalLong) &&
                    GEOUtil.isPrimaryKnown(country, stateProvince) &&
                    GEOUtil.isPointInPrimary(country, stateProvince, originalLat, originalLong);
        } else {
            try {
                // Marine locality on land?
            	GISDataLoader loader = new GISDataLoader();
                return !loader.pointIsWithinLand(originalLat, originalLong);
            } catch (Exception e) {
                logger.error(e.getMessage());
            }
        }

        return false;
    }

	/**
	 * <p>standardizeCountryName.</p>
	 *
	 * @param country a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public static String standardizeCountryName(String country) {
		if (country.toUpperCase().equals("USA") || country.toUpperCase().equals("U.S.A.") || country.toLowerCase().equals("united states of america")) {
			return "United States";
		} else {
			return country.toUpperCase();
		}
	}

    /**
     * Checks to see if a locality is marine. If country, stateProvince and county are not present, or if waterBody is
     * a known value, the test returns true.
     *
     * @param country a {@link java.lang.String} object.
     * @param stateProvince a {@link java.lang.String} object.
     * @param county a {@link java.lang.String} object.
     * @param waterBody a {@link java.lang.String} object.
     * @return true if marine locality, false otherwise
     */
    public static boolean isMarine(String country, String stateProvince, String county, String waterBody) {
        // if no country, stateProvince or county are provided, assume locality is marine
        if ((country == null || country.isEmpty()) && (stateProvince == null || stateProvince.isEmpty()) &&
                (county == null || county.isEmpty())) {
            return true;
        } else if (waterBody != null && waterBody.trim().length() > 0 && waterBody.matches("(Indian|Pacific|Arctic|Atlantic|Ocean|Sea|Carribean|Mediteranian)")) {
            return true;
        }

        return false;
    }
    
    /**
     * Check a presented string against the list of two letter country codes.
     *
     * @param countryCode a string to test for a case sensitive match against two letter country codes.
     * @return true if an exact match to a country code on the list, otherwise false.
     */
    public static boolean isISOTwoLetterCountryCode(String countryCode)  {

    	// TODO: Lookup and cache current list on startup.
        // Potential sources of current country codes values
        // https://restcountries.eu/#api-endpoints-list-of-codes mentioned in list, but is currently timing out.
        // https://www.iso.org/obp/ui/#search appears to be an api for one item at once.
        // wikidata is a possible source for country codes.
        // list in json is available from https://pkgstore.datahub.io/core/country-list/data_json/data/8c458f2d15d9f2119654b29ede6e45b8/data_json.json
        // see metadata at: https://datahub.io/core/country-list
    	
    	// per wikipedia, as of 2022 Feb 16
    	// List<String > isoCodesPerWikipedia = Arrays.asList(new String[]{"AD","AE","AF","AG","AI","AL","AM","AO","AQ","AR","AS","AT","AU","AW","AX","AZ","BA","BB","BD","BE","BF","BG","BH","BI","BJ","BL","BM","BN","BO","BQ","BR","BS","BT","BV","BW","BY","BZ","CA","CC","CD","CF","CG","CH","CI","CK","CL","CM","CN","CO","CR","CU","CV","CW","CX","CY","CZ","DE","DJ","DK","DM","DO","DZ","EC","EE","EG","EH","ER","ES","ET","FI","FJ","FK","FM","FO","FR","GA","GB","GD","GE","GF","GG","GH","GI","GL","GM","GN","GP","GQ","GR","GS","GT","GU","GW","GY","HK","HM","HN","HR","HT","HU","ID","IE","IL","IM","IN","IO","IQ","IR","IS","IT","JE","JM","JO","JP","KE","KG","KH","KI","KM","KN","KP","KR","KW","KY","KZ","LA","LB","LC","LI","LK","LR","LS","LT","LU","LV","LY","MA","MC","MD","ME","MF","MG","MH","MK","ML","MM","MN","MO","MP","MQ","MR","MS","MT","MU","MV","MW","MX","MY","MZ","NA","NC","NE","NF","NG","NI","NL","NO","NP","NR","NU","NZ","OM","PA","PE","PF","PG","PH","PK","PL","PM","PN","PR","PS","PT","PW","PY","QA","RE","RO","RS","RU","RW","SA","SB","SC","SD","SE","SG","SH","SI","SJ","SK","SL","SM","SN","SO","SR","SS","ST","SV","SX","SY","SZ","TC","TD","TF","TG","TH","TJ","TK","TL","TM","TN","TO","TR","TT","TV","TW","TZ","UA","UG","UM","US","UY","UZ","VA","VC","VE","VG","VI","VN","VU","WF","WS","YE","YT","ZA","ZM","ZW"});
    	// plus, per note in https://github.com/tdwg/bdq/issues/20 2024-08-10
    	// Including ZZ unkn and XZ.
    	List<String > isoCodesPerWikipedia = Arrays.asList(new String[]{"ZZ","XZ","AD","AE","AF","AG","AI","AL","AM","AO","AQ","AR","AS","AT","AU","AW","AX","AZ","BA","BB","BD","BE","BF","BG","BH","BI","BJ","BL","BM","BN","BO","BQ","BR","BS","BT","BV","BW","BY","BZ","CA","CC","CD","CF","CG","CH","CI","CK","CL","CM","CN","CO","CR","CU","CV","CW","CX","CY","CZ","DE","DJ","DK","DM","DO","DZ","EC","EE","EG","EH","ER","ES","ET","FI","FJ","FK","FM","FO","FR","GA","GB","GD","GE","GF","GG","GH","GI","GL","GM","GN","GP","GQ","GR","GS","GT","GU","GW","GY","HK","HM","HN","HR","HT","HU","ID","IE","IL","IM","IN","IO","IQ","IR","IS","IT","JE","JM","JO","JP","KE","KG","KH","KI","KM","KN","KP","KR","KW","KY","KZ","LA","LB","LC","LI","LK","LR","LS","LT","LU","LV","LY","MA","MC","MD","ME","MF","MG","MH","MK","ML","MM","MN","MO","MP","MQ","MR","MS","MT","MU","MV","MW","MX","MY","MZ","NA","NC","NE","NF","NG","NI","NL","NO","NP","NR","NU","NZ","OM","PA","PE","PF","PG","PH","PK","PL","PM","PN","PR","PS","PT","PW","PY","QA","RE","RO","RS","RU","RW","SA","SB","SC","SD","SE","SG","SH","SI","SJ","SK","SL","SM","SN","SO","SR","SS","ST","SV","SX","SY","SZ","TC","TD","TF","TG","TH","TJ","TK","TL","TM","TN","TO","TR","TT","TV","TW","TZ","UA","UG","UM","US","UY","UZ","VA","VC","VE","VG","VI","VN","VU","WF","WS","YE","YT","ZA","ZM","ZW"});
    	
    	boolean result = false;
    	
    	result = isoCodesPerWikipedia.contains(countryCode);
    	
    	return result;
    }

        /**
     * Does a Getty TGN parentage string (comma separated atoms such as "Georgia (state), United States (nation)")
     * contain a country name?  An atom matches if it starts with the whole words of the country name,
     * so that extraneous text after the name (the place type) is allowed, but a name that merely begins
     * with the same letters does not match (Niger is not found in "Nigeria (nation)").
     *
     * @param parentage the parentage to search.
     * @param country the country name to find.
     * @return true if an atom of the parentage begins with the words of the country name.
     */
    public static boolean parentageContainsCountry(String parentage, String country) { 
    	if (isEmpty(parentage) || isEmpty(country)) { 
    		return false;
    	}
    	String wanted = country.trim().toLowerCase();
    	for (String atom : parentage.split(",")) { 
    		String candidate = atom.trim().toLowerCase();
    		if (candidate.equals(wanted) 
    				|| (candidate.startsWith(wanted) && !Character.isLetterOrDigit(candidate.charAt(wanted.length())))) { 
    			return true;
    		}
    	}
    	return false;
    }

    /**
     * Does a value begin or end with a whitespace, control or other non-printing character
     * (including no-break and zero width spaces)?
     *
     * @param aString the string to check, null is false.
     * @return true if the first or last character is whitespace or non-printing.
     */
    public static boolean hasLeadingOrTrailingNonPrinting(String aString) { 
    	if (aString == null || aString.length() == 0) { 
    		return false;
    	}
    	return isWhitespaceOrNonPrinting(aString.codePointAt(0)) 
    			|| isWhitespaceOrNonPrinting(aString.codePointBefore(aString.length()));
    }

    private static boolean isWhitespaceOrNonPrinting(int codePoint) { 
    	int type = Character.getType(codePoint);
    	return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint) 
    			|| Character.isISOControl(codePoint) || type == Character.FORMAT 
    			|| type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR;
    }

/**
     * Does a string contain a non-blank value.
     *
     * @param aString to check
     * @return true if the string is null, is an empty string,
     *     or contains only whitespace.
     */
    public static boolean isEmpty(String aString)  {
    	boolean result = true;
    	if (aString != null && aString.trim().length()>0) { 
    		// TG2, do not consider string representations of NULL as null, consider as data.
    		//if (!aString.trim().toUpperCase().equals("NULL")) { 
    		   result = false;
    		//}
    	}
    	return result;
    }
    
    
    /**
     * Test to see if a string contains only numeric characters.
     *
     * @param aString to test
     * @return true if the string, ignoring leading and trailing whitespace,
     *  contains at least one digit 0-9 and no other characters except for - and .
     */
    public static boolean isNumericCharacters(String aString)  {
    	boolean result = false;
    	if (aString != null && aString.trim().matches("^[0-9.-]+$") && aString.matches(".*[0-9]+.*") ) { 
    	   result = true;
    	}
    	return result;
    }

	/**
	 * is the provided geodeticDatum on a known list of datums that this software
	 * can work with.
	 *
	 * @param geodeticDatum string containing a representation of a geodetic datum
	 *    as an EPSG code or as member of a short set of other alternatives.
	 * @return true if the geodetic datum is recognized, false otherwise
	 */
	public static boolean isDatumKnown(String geodeticDatum) {
		
		boolean retval = false;
		
		AssumeCRS lookupEPSG = new AssumeCRS();
		
		String lookup = geodeticDatum;
		if (lookupEPSG.isTransformable(geodeticDatum)) { 
			lookup = lookupEPSG.getEpsgForDatumAndGCRS(geodeticDatum);
		}
		if (lookup!=null) { 
			//CoordinateOperationFactory factory = new DefaultCoordinateOperationFactory();
			try {
				CoordinateReferenceSystem crsFrom = CRS.decode(lookup);
				logger.debug(crsFrom.getName());
				logger.debug(crsFrom.getCoordinateSystem().getName());
				logger.debug(crsFrom.getCoordinateSystem().getIdentifiers());
				retval = true;
			} catch (NoSuchAuthorityCodeException e) {
				retval = false;
				logger.debug(e.getMessage());
			} catch (FactoryException e) {
				retval = false;
				logger.debug(e.getMessage());
			}
		} 
		return retval;
	}
	
	public static boolean isValidEPSGCodeForDwCgeodeticDatum(String geodeticDatum) { 
		boolean retval = false;
		
		if (geographicCodes==null) { 
			setupGeographicEPSGCodesList();
		}
		
		logger.debug(geodeticDatum);
		
		if (geographicEPSGNamesCodes.containsValue(geodeticDatum) || 
				geographicDatumEPSGNamesCodes.containsValue(geodeticDatum) || 
				geographicEllipsoidEPSGNamesCodes.containsValue(geodeticDatum)) 
		{ 
			retval = true;
		}
		return retval;
	}
	
	public static boolean isKnownNameForDwCgeodeticDatum(String geodeticDatum) { 
		boolean retval = false;
		
		if (geographicCodes==null) { 
			setupGeographicEPSGCodesList();
		}
		
		if (!geodeticDatum.startsWith("EPSG:")) { 
			geodeticDatum = "EPSG:"+geodeticDatum;
		}
		
		if (geographicEPSGNamesCodes.containsKey(geodeticDatum) || 
				geographicDatumEPSGNamesCodes.containsKey(geodeticDatum) || 
				geographicEllipsoidEPSGNamesCodes.containsKey(geodeticDatum)) 
		{ 
			retval = true;
		}
		return retval;
	}
	
	/**
	 * Check if a text string is a case and space insensitive match for the name of an EPSG code 
	 * appropriate for dwc:geodeticDatum (Geographic CRS, or datum or ellipsoid thereof).
	 * 
	 * @param geodeticDatum to test
	 * @return true if matched to a name, ignoring case and spaces, otherwise false.
	 */
	public static boolean isKnownNameForDwCgeodeticDatumCaseInsensitive(String geodeticDatum) { 
		boolean retval = false;
		
		if (geographicCodes==null) { 
			setupGeographicEPSGCodesList();
		}
		
		if (!geodeticDatum.startsWith("EPSG:")) { 
			geodeticDatum = "EPSG:"+geodeticDatum;
		}
		
		geodeticDatum = geodeticDatum.toUpperCase().replace(" ","");
		
		if (geographicEPSGNamesCodesCI.containsKey(geodeticDatum) || 
				geographicDatumEPSGNamesCodesCI.containsKey(geodeticDatum) || 
				geographicEllipsoidEPSGNamesCodesCI.containsKey(geodeticDatum)) 
		{ 
			retval = true;
		}
		return retval;
	}
	
	/** 
	 * setup a list of known EPSG codes for geographic coordinate
     * references systems and their names, sets up the Map geographicEPSGNamesCodes,
     * which is a map of the names of the geographic CRSs to their EPSG codes.
	 * 
	 */
	public static final void setupGeographicEPSGCodesList() { 

		geographicEPSGNamesCodes = new HashMap<String,String>();
		geographicDatumEPSGNamesCodes = new HashMap<String,String>();
		geographicEllipsoidEPSGNamesCodes = new HashMap<String,String>();
		geographicEPSGNamesCodesCI = new HashMap<String,String>();
		geographicDatumEPSGNamesCodesCI = new HashMap<String,String>();
		geographicEllipsoidEPSGNamesCodesCI = new HashMap<String,String>();
		
		CRSAuthorityFactory factory = CRS.getAuthorityFactory(true);
		try {
			geographicCodes = factory.getAuthorityCodes(GeographicCRS.class);
			
			Iterator<String> itt = geographicCodes.iterator()	;
			while (itt.hasNext()) { 
				String code = itt.next();
				if (code.startsWith("EPSG:")) { 
					try { 
						GeographicCRS epsgGeoCRS = factory.createGeographicCRS(code);
						ReferenceIdentifier name = epsgGeoCRS.getName();
						if (epsgGeoCRS.getCoordinateSystem().getDimension()==2 && epsgGeoCRS.getCoordinateSystem().getAxis(0).getUnit()==Units.DEGREE_ANGLE ) { 
							if (!geographicEPSGNamesCodes.containsKey(name.toString())) { 
								geographicEPSGNamesCodes.put(name.toString(),code);
								geographicEPSGNamesCodesCI.put(name.toString().toUpperCase().replace(" ", ""),code);
								//if (name.toString().contains("84")) { 
								//    System.out.println(code + " " + name.toString().replace("EPSG:", ""));
								//}
							}
							String ellipsoid = epsgGeoCRS.getDatum().getEllipsoid().getName().toString();
						    String ellipsoidCode = epsgGeoCRS.getDatum().getEllipsoid().getIdentifiers().toArray()[0].toString();
							if (!geographicEllipsoidEPSGNamesCodes.containsKey(ellipsoid)) { 
								geographicEllipsoidEPSGNamesCodes.put(ellipsoid, ellipsoidCode);
								geographicEllipsoidEPSGNamesCodesCI.put(ellipsoid.toUpperCase().replace(" ", "") , ellipsoidCode);
								//System.out.println(ellipsoidCode + " " + ellipsoid.replace("EPSG:", ""));
							}
							String datum = epsgGeoCRS.getDatum().getName().toString();
						    String datumCode = epsgGeoCRS.getDatum().getIdentifiers().toArray()[0].toString();
							if (!geographicDatumEPSGNamesCodes.containsKey(datum)) { 
								geographicDatumEPSGNamesCodes.put(datum, datumCode);
								geographicDatumEPSGNamesCodesCI.put(datum.toUpperCase().replace(" ", "") , datumCode);
								//System.out.println(datumCode + " " + datum.replace("EPSG:", ""));
							}
						}
					} catch (FactoryException fe) { 
						// deprecated codes with units degree minute hemisphere
						// throw unsuported unit exception
					}
				}
			}
			//logger.debug(geographicDatumEPSGNamesCodes.size());
			//logger.debug(geographicEllipsoidEPSGNamesCodes.size());
		} catch (FactoryException e) {
			logger.error(e.getMessage());
		}

		
		
	}
	
	/**
	 * get the EPSG code for a geodetic datum.
	 *
	 * @param geodeticDatum string containing a representation of a 
	 *  geographic coordinate reference system (CRS) or datum
 	 *  as would be found as a value of dwc:geodeticDatum,
	 *  in the form of a text string such as 'WGS84'.
	 * @return the EPSG code for the geodetic datum if it is known, null otherwise.
	 */
	public static String getEPSGCodeForString(String geodeticDatum) { 
		String retval = null;

		CRSAuthorityFactory factory = CRS.getAuthorityFactory(true);
		if (geographicCodes==null) { 
			setupGeographicEPSGCodesList();
		}
		Iterator<String> i = geographicEPSGNamesCodes.keySet().iterator();
		while (i.hasNext()) { 
			String namest = i.next();
			String prefixed = "EPSG:" + geodeticDatum;
			if (namest.equals(prefixed) && retval == null) { 
				retval = geographicEPSGNamesCodes.get(namest);
			} 
			if (retval == null && namest.toLowerCase().replace(" ","").matches(prefixed.toLowerCase().replace(" ", ""))) { 
				retval = geographicEPSGNamesCodes.get(namest);
			}
		}

		return retval;
	}
	
    /**
	 * isGeographicCRSCode, test if a dwc:geodeticDatum value is a
	 * known geographic CRS code.
	 *
	 * @param geodeticDatum a {@link java.lang.String} object containing an EPSG code, in the
     * form authority:number, that is prefixed with "EPSG:"
	 * @return true if the geodetic datum is a known geographic CRS code, false otherwise
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 */
	public static boolean isGeographicCRSCode(String geodeticDatum) throws FactoryException {
		boolean retval = false;
		try { 
			CoordinateReferenceSystem crsFrom = CRS.decode(geodeticDatum);
		    retval = crsFrom instanceof GeographicCRS;
		    logger.debug(crsFrom.getCoordinateSystem().getAxis(0).getUnit().toString());
		} catch (NoSuchAuthorityCodeException e) { 
			logger.debug(e.getMessage());
		}
		return retval;
	}
	
    /**
	 * isGeographicCRSCodeDegrees, test if a dwc:geodeticDatum value is a
	 * known CRS code for a geographic coordinate reference system with 
     * units of degrees.
	 *
	 * @param geodeticDatum a {@link java.lang.String} object containing an EPSG code, in the
     * form authority:number, that is prefixed with "EPSG:"
	 * @return true if the geodetic datum is a known geographic CRS code who's units are degreees, false otherwise
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 */
	public static boolean isGeographicCRSCodeDegrees(String geodeticDatum) throws FactoryException {
		boolean retval = false;
		try { 
			CoordinateReferenceSystem crsFrom = CRS.decode(geodeticDatum);
		    if (crsFrom instanceof GeographicCRS && crsFrom.getCoordinateSystem().getAxis(0).getUnit()==Units.DEGREE_ANGLE ) { 
		    	retval=true;
		    }
		} catch (NoSuchAuthorityCodeException e) { 
			logger.debug(e.getMessage());
		}
		return retval;
	}
	
	/**
	 * is the provided geodeticDatum a known EPSG code.
	 *
	 * @param geodeticDatum string containing a representation of a geodetic datum
	 *    as an EPSG code
	 * @return true if the geodetic datum is recognized, false otherwise
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 */
	public static boolean isCoordinateSystemCodeKnown(String geodeticDatum) throws FactoryException {
		
		boolean retval = false;
		
		logger.debug(geodeticDatum);
		
		//CoordinateOperationFactory factory = new DefaultCoordinateOperationFactory();
		try {
			CoordinateReferenceSystem crsFrom = CRS.decode(geodeticDatum);
			retval = true;
		} catch (NoSuchAuthorityCodeException e) {
			retval = false;
			logger.debug(e.getMessage());
		} catch (FactoryException ex) { 
			if (ex.getMessage().startsWith("No transform for classification")) { 
				retval = true;
			} else if (ex.getMessage().startsWith("Can't set a value to the parameter")) { 
				retval = true;
			} else { 
				throw(ex);
			}
		}
		return retval;
	}

	/**
	 * <p>getNadconTransform.</p>
	 *
	 * @param latGridFile a {@link java.lang.String} object.
	 * @param longGridFile a {@link java.lang.String} object.
	 * @return a {@link org.geotools.referencing.operation.transform.NADCONTransform} object.
	 * @throws org.geotools.api.parameter.ParameterNotFoundException if any.
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 */
	public static NADCONTransform getNadconTransform(String latGridFile, String longGridFile) throws ParameterNotFoundException, FactoryException {
		File fLat = new File(latGridFile);
		File fLong = new File(longGridFile);

		if (!fLat.exists()) {
			throw new IllegalArgumentException(latGridFile +" does not exist");
		}
		if (!fLong.exists()) {
			throw new IllegalArgumentException(longGridFile+" does not exist");
		}

		URI uriLat = fLat.toURI();
		URI uriLong = fLong.toURI();

		NADCONTransform transform = new NADCONTransform(uriLat, uriLong);
		return transform;

	}
	
	
	/**
	 * <p>externalTransforTo4326.</p>
	 *
	 * @param sourceY a {@link java.lang.String} object.
	 * @param sourceX a {@link java.lang.String} object.
	 * @param sourceSRS a {@link java.lang.String} object.
	 * @return a {@link org.filteredpush.qc.georeference.util.TransformationStruct} object.
	 */
	public static TransformationStruct externalTransformTo4326(String sourceY, String sourceX, String sourceSRS) { 
		
		TransformationStruct retval = null;
		String targetSRS = "EPSG:4326";
		
		String sourceDatum = null;
		if (sourceSRS.equals("EPSG:4267")) { 
			sourceDatum = "NAD27";
		}
		
		CoordinateReferenceSystem crsFrom;
		try {
			crsFrom = CRS.decode(sourceSRS);
			logger.debug(crsFrom.getName());
			logger.debug(crsFrom.getName().getCode());
			sourceDatum = crsFrom.getName().getCode();
		} catch (NoSuchAuthorityCodeException e) {
			logger.debug(e.getMessage());
		} catch (FactoryException e) {
			logger.debug(e.getMessage());
		}
		
		// echo "-71.1474181 42.3836864" | cs2cs +proj=latlong +datum=NAD27 +to +proj=latlong +datum=WGS84 -f %.12f - 
		
		
		StringBuilder shellCommand = new StringBuilder();
		
		shellCommand.append("/usr/bin/echo").append(" \"").append(sourceX).append(" ").append(sourceY).append("\"");
		shellCommand.append(" | ");
		shellCommand.append("/usr/bin/cs2cs +proj=latlong +datum=").append(sourceDatum).append(" +to +proj=latlong +datum=WGS84 -f %.12f - ");
		
		// build command as string array to allow pipe of echo within shellCommand to work within shell.
		String[] cmd = { "/bin/sh", "-c", shellCommand.toString() };
		
		logger.debug(shellCommand);
		
		try {
			Process shell = Runtime.getRuntime().exec(cmd);
		    BufferedReader errorReader = new BufferedReader(new InputStreamReader(shell.getErrorStream()));
		    String line = "";
		    while ((line = errorReader.readLine()) != null) {
		    	logger.debug(line);
		    }
		    BufferedReader reader = new BufferedReader(new InputStreamReader(shell.getInputStream()));
		    line = "";
		    while ((line = reader.readLine()) != null) {
		    	logger.debug(line);
		    	String[] bits = StringUtils.split(line);
		    	if (bits.length==3) { 
		    		retval = new TransformationStruct();
		    		retval.setDecimalLatitude(Double.parseDouble(bits[1]));
		    		retval.setDecimalLongitude(Double.parseDouble(bits[0]));
		    		retval.setGeodeticDatum(targetSRS);
		    		//retval.setUncertainty();
		    		//retval.setPrecision(transformed.getPrecisionModel().getMaximumSignificantDigits());
		    		retval.setSuccess(true);
		    	}
		    }
			if (shell.exitValue()!=0) {
				logger.error("Process completed with an error.");
			}
		} catch (IOException e) {
			logger.error(e.getMessage());
		}
		
		return retval;
	}
	
	/**
	 * <p>coordinateSystemTransformTo4326.</p>
	 *
	 * @param sourceY a {@link java.lang.String} object.
	 * @param sourceX a {@link java.lang.String} object.
	 * @param sourceSRS a {@link java.lang.String} object.
	 * @return a {@link org.filteredpush.qc.georeference.util.TransformationStruct} object.
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 * @throws org.geotools.api.referencing.operation.TransformException if any.
	 */
	public static TransformationStruct coordinateSystemTransformTo4326(
			String sourceY, String sourceX,
			String sourceSRS) throws FactoryException, TransformException
	{
		
		String targetSRS = "EPSG:4326";
		
		TransformationStruct retval = null;
		
		Double lat = Double.parseDouble(sourceY);
		Double lon = Double.parseDouble(sourceX);
		
		org.locationtech.proj4j.CRSFactory crsFactory = new org.locationtech.proj4j.CRSFactory();
		org.locationtech.proj4j.CoordinateReferenceSystem fromCRS = crsFactory.createFromName(sourceSRS);
		org.locationtech.proj4j.CoordinateReferenceSystem toCRS = crsFactory.createFromName(targetSRS);
		
		String WGS84_PARAM = "+title=long/lat:WGS84 +proj=longlat +ellps=WGS84 +datum=WGS84 +units=degrees";
		org.locationtech.proj4j.CoordinateReferenceSystem WGS84 = crsFactory.createFromParameters("WGS84", WGS84_PARAM);
		toCRS = WGS84;

		org.locationtech.proj4j.CoordinateTransformFactory ctFactory = new org.locationtech.proj4j.CoordinateTransformFactory();
		org.locationtech.proj4j.CoordinateTransform transformation = ctFactory.createTransform(fromCRS, toCRS);
		if (sourceSRS.equals("4267")) { 
			// newer replacement is https://github.com/noaa-ngs/ncat-lib
			
			// for files see: https://www.ngs.noaa.gov/PC_PROD/NADCON/
			transformation = (CoordinateTransform) GEOUtil.getNadconTransform("/counus.las","/conus.los");
		}
		logger.debug(transformation.getSourceCRS());
		logger.debug(transformation.getTargetCRS());
		logger.debug(transformation.getSourceCRS().isGeographic());
		logger.debug(transformation.getTargetCRS().isGeographic());
		logger.debug(transformation.getSourceCRS().getDatum());
		logger.debug(transformation.getTargetCRS().getDatum());
		
		org.locationtech.proj4j.ProjCoordinate transformed = new org.locationtech.proj4j.ProjCoordinate();
		logger.debug(transformed);
		
		transformation.transform(new org.locationtech.proj4j.ProjCoordinate(lon, lat), transformed);
		
		logger.debug(transformed);
		logger.debug(transformed.x);
		logger.debug(transformed.y);
		
		retval = new TransformationStruct();
		retval.setDecimalLatitude(transformed.y);
		retval.setDecimalLongitude(transformed.x);
		retval.setGeodeticDatum(targetSRS);
		//retval.setUncertainty();
		//retval.setPrecision(transformed.getPrecisionModel().getMaximumSignificantDigits());
		retval.setSuccess(true);

		return retval;
	}
		
	/**
	 * <p>datumTransform.</p>
	 *
	 * @param decimalLatitude a {@link java.lang.String} object.
	 * @param decimalLongitude a {@link java.lang.String} object.
	 * @param geodeticDatum a {@link java.lang.String} object.
	 * @param targetGeodeticDatum a {@link java.lang.String} object.
	 * @return a {@link org.filteredpush.qc.georeference.util.TransformationStruct} object.
	 * @throws org.geotools.api.referencing.FactoryException if any.
	 * @throws org.geotools.api.referencing.operation.TransformException if any.
	 */
	public static TransformationStruct datumTransform(
			String decimalLatitude, String decimalLongitude,
			String geodeticDatum, String targetGeodeticDatum) throws FactoryException, TransformException
	{
		TransformationStruct retval = null;
		
		if (geodeticDatum.equals("EPSG:4267") && targetGeodeticDatum.equals("EPSG:4326")) { 
			return externalTransformTo4326(decimalLatitude, decimalLongitude, geodeticDatum);
		} else { 
		
		DefaultCoordinateOperationFactory factory = new DefaultCoordinateOperationFactory();
		
		CoordinateReferenceSystem crsFrom = CRS.decode(geodeticDatum);
		CoordinateReferenceSystem crsTarget = CRS.decode(targetGeodeticDatum);
		logger.debug("From: " + crsFrom.getName());
		logger.debug("To: " + crsTarget.getName());
		
		
		Set<CoordinateOperation> operations = CRS.getCoordinateOperationFactory(true).findOperations(crsFrom, crsTarget);
		Iterator<CoordinateOperation> itop = operations.iterator();
		while (itop.hasNext()) { 
			CoordinateOperation operation = itop.next();
			logger.debug(operation.getName());
			logger.debug(operation);
			logger.debug(operation.getCoordinateOperationAccuracy());
		}
		
		CoordinateOperation transform = factory.createOperation(crsFrom, crsTarget);
		
		logger.debug(transform.getName());
		
		Collection<PositionalAccuracy> operationAccuracy = transform.getCoordinateOperationAccuracy();
		Iterator<PositionalAccuracy> it = operationAccuracy.iterator();
		while (it.hasNext()) { 
			PositionalAccuracy pa = it.next();
			logger.debug(pa.getMeasureDescription());
            for (Result result : pa.getResults()) {
                if (result instanceof QuantitativeResult) {
                    for (Record record : ((QuantitativeResult) result).getValues()) {
                    	logger.debug(record);
                    }
                } else {
                	logger.debug(result);
                }
            }
		}

		Position fromPosition = new Position2D(Double.parseDouble(decimalLongitude), Double.parseDouble(decimalLatitude));
		// DirectPosition toPosition = new DirectPosition2D(Double.parseDouble(decimalLongitude), Double.parseDouble(decimalLatitude));
		Position toPosition = new Position2D();
		MathTransform mathTransform = transform.getMathTransform();
		
// 		  MathTransform mtransform = CRS.findMathTransform(crsFrom, crsTarget, true);
//        double[] srcProjec = {Double.parseDouble(decimalLongitude),Double.parseDouble(decimalLatitude)};// x, y, 
//        double[] dstProjec = {0, 0};
//        mtransform.transform(srcProjec, 0, dstProjec, 0, 1);
//        logger.debug("longitude: " + dstProjec[0] + ", latitude: " + dstProjec[1]);
		
		
		logger.debug(fromPosition.toString());
		logger.debug(toPosition.toString());
		Position transformedPosition = null;
		try {
			transformedPosition = mathTransform.transform(fromPosition, toPosition);
		} catch (MismatchedDimensionException ex) { 
			fromPosition = new Position3D(Double.parseDouble(decimalLongitude), Double.parseDouble(decimalLatitude),0d);
			logger.debug(fromPosition.toString());
			transformedPosition = mathTransform.transform(fromPosition, toPosition);
		}
		logger.debug(transformedPosition.toString());
		
		GeometryFactory gf = new GeometryFactory();
		Point point = gf.createPoint(new Coordinate(Double.parseDouble(decimalLongitude), Double.parseDouble(decimalLatitude)));
		Point transformed = (Point) JTS.transform(point, transform.getMathTransform());
		logger.debug(transformed.getPrecisionModel().getMaximumSignificantDigits());
		logger.debug(transformed);
		
		final int dimensions = transformedPosition.getDimension();
		for (int i=0; i<dimensions; i++) {
			logger.debug(transformedPosition.getOrdinate(i));
		}
		if (dimensions==2) {
			double lon = transformedPosition.getOrdinate(0);
			double lat = transformedPosition.getOrdinate(1);
			logger.debug(lon);
			logger.debug(lat);
			lon = transformed.getX();
			lat = transformed.getY();
			logger.debug(lon);
			logger.debug(lat);
			retval = new TransformationStruct();
			retval.setDecimalLatitude(lat);
			retval.setDecimalLongitude(lon);
			retval.setGeodeticDatum(targetGeodeticDatum);
			//retval.setUncertainty();
			retval.setPrecision(transformed.getPrecisionModel().getMaximumSignificantDigits());
			retval.setSuccess(true);
		}
		
		}
		
		return retval;
	}
	
	/**
	 * shorten the strings degrees, minutes, seconds, north, south,
	 * east, west in a verbatim geographic coordinate string to one
	 * character each
	 *
	 * @param coordinate to simplify
	 * @return input coordinate with selected words replaced by single characters.
	 */
	public static String simplifyVerbatimCoordinate(String coordinate) {
		String retval = coordinate;
		if (retval!=null) { 
			if (retval.contains("degrees")) {
				retval = retval.replace("degrees", "°");
			}
			if (retval.contains("minutes")) {
				retval = retval.replace("minutes", "'");
			}
			if (retval.contains("seconds")) {
				retval = retval.replace("seconds", "\"");
			}
			if (retval.toUpperCase().contains("NORTH")) { 
				retval = retval.replaceAll("(?i)north", "N");
			}
			if (retval.toUpperCase().contains("SOUTH")) { 
				retval = retval.replaceAll("(?i)south", "S");
			}
			if (retval.toUpperCase().contains("EAST")) { 
				retval = retval.replaceAll("(?i)east", "E");
			}
			if (retval.toUpperCase().contains("WEST")) { 
				retval = retval.replaceAll("(?i)west", "W");
			}
			logger.debug(retval);
			if (!retval.contains(",")) {
				logger.debug(retval);
				// add separator if verbatim coordinates does not contain one
				if (retval.matches(".+N [0-9].*")) { 
					retval = retval.replace("N ", "N, ");
				}
				if (retval.matches(".+S [0-9].*")) { 
					retval = retval.replace("S ", "S, ");
				}
				if (retval.matches(".+E [0-9].*")) { 
					retval = retval.replace("E ", "E, ");
				}
				if (retval.matches(".+W [0-9].*")) { 
					retval = retval.replace("W ", "W, ");
				}
			} 
		}
		return retval;
	}
    
	/**
	 * Convert a UTM coordinate, assuming a WGS84 datum, to a latitude
	 * and longitude, EPSG:4256
	 *
	 * TODO: Add UPS support
	 *
	 * @param utmCoordinate to convert
	 * @param useFormalNS if true, accept only N and S as hemisphere letters,
	 * not latitude band letters C-X, if false, treat N and S as band letters.
	 * @return a GeolocaitonResult object containing latitude, longitude
	 * or null if unable to convert.
	 */
	public static GeolocationResult convertUTMToLatLong(String utmCoordinate, boolean useFormalNS) {
		GeolocationResult retval = null;

		if (!GEOUtil.isEmpty(utmCoordinate)) { 
			if (utmCoordinate.matches("^[0-9]{1,2}[ABYZ][0-9 ]+$")) {
				// UPS coordinate
				// TODO: Support conversion
			} else { 
				String regex = "([0-9]{1,2})([C–HJ-NP-X]) *([0-9]{7}) *([0-9){7})";
				if (utmCoordinate.matches(regex)) { 
					// Fits pattern of a UTM coordinate, split into components
					Pattern utmPattern = Pattern.compile(regex);
					Matcher utmMatcher = utmPattern.matcher(utmCoordinate);
					try { 
						Integer zone = Integer.parseInt(utmMatcher.group(1));
						String letter = utmMatcher.group(2);
						Double easting = Double.parseDouble(utmMatcher.group(3));
						Double northing = Double.parseDouble(utmMatcher.group(4));
						if (useFormalNS) { 
							// letter must be N or S for hemisphere
							if (letter.equals("N")) { 
								// northing is in northern hemisphere, don't change.
							} else if (letter.equals("S")) { 
								// northing is in southern hemisphere, subtract 10000000 meters 
								northing = northing-10000000;
							} else { 
								throw new Exception("Letter not N or S for hemisphere");
							}
						} else { 
							// assume letters are latitude band letters
							if (letter.matches("[MNP-X]")) { 
								// northing is in northern hemisphere, don't change.
							} else if (letter.matches("[C–HJ-L]")) { 
								// northing is in southern hemisphere, subtract 10000000 meters 
								northing = northing-10000000;
							} 
						}
						// see https://en.wikipedia.org/wiki/World_Geodetic_System for simple conversion
						Double latitude = (northing/6366197.724/0.9996+(1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)-0.006739496742*Math.sin(northing/6366197.724/0.9996)*Math.cos(northing/6366197.724/0.9996)*(Math.atan(Math.cos(Math.atan(( Math.exp((easting - 500000) / (0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting - 500000) / (0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3))-Math.exp(-(easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*( 1 -  0.006739496742*Math.pow((easting - 500000) / (0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3)))/2/Math.cos((northing-0.9996*6399593.625*(northing/6366197.724/0.9996-0.006739496742*3/4*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.pow(0.006739496742*3/4,2)*5/3*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996 )/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4-Math.pow(0.006739496742*3/4,3)*35/27*(5*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/3))/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2))+northing/6366197.724/0.9996)))*Math.tan((northing-0.9996*6399593.625*(northing/6366197.724/0.9996 - 0.006739496742*3/4*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.pow(0.006739496742*3/4,2)*5/3*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996 )*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4-Math.pow(0.006739496742*3/4,3)*35/27*(5*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/3))/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2))+northing/6366197.724/0.9996))-northing/6366197.724/0.9996)*3/2)*(Math.atan(Math.cos(Math.atan((Math.exp((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3))-Math.exp(-(easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3)))/2/Math.cos((northing-0.9996*6399593.625*(northing/6366197.724/0.9996-0.006739496742*3/4*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.pow(0.006739496742*3/4,2)*5/3*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4-Math.pow(0.006739496742*3/4,3)*35/27*(5*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/3))/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2))+northing/6366197.724/0.9996)))*Math.tan((northing-0.9996*6399593.625*(northing/6366197.724/0.9996-0.006739496742*3/4*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.pow(0.006739496742*3/4,2)*5/3*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4-Math.pow(0.006739496742*3/4,3)*35/27*(5*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/3))/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2))+northing/6366197.724/0.9996))-northing/6366197.724/0.9996))*180/Math.PI;
						// truncate to a reasonable number of significant digits
						latitude=(double) Math.round(latitude*10000000d);
						latitude=latitude/10000000;
						Double longitude =Math.atan((Math.exp((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3))-Math.exp(-(easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2)/3)))/2/Math.cos((northing-0.9996*6399593.625*( northing/6366197.724/0.9996-0.006739496742*3/4*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.pow(0.006739496742*3/4,2)*5/3*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2* northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4-Math.pow(0.006739496742*3/4,3)*35/27*(5*(3*(northing/6366197.724/0.9996+Math.sin(2*northing/6366197.724/0.9996)/2)+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/4+Math.sin(2*northing/6366197.724/0.9996)*Math.pow(Math.cos(northing/6366197.724/0.9996),2)*Math.pow(Math.cos(northing/6366197.724/0.9996),2))/3)) / (0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2))))*(1-0.006739496742*Math.pow((easting-500000)/(0.9996*6399593.625/Math.sqrt((1+0.006739496742*Math.pow(Math.cos(northing/6366197.724/0.9996),2)))),2)/2*Math.pow(Math.cos(northing/6366197.724/0.9996),2))+northing/6366197.724/0.9996))*180/Math.PI+zone*6-183;
						// truncate to a reasonable number of significant digits
						longitude=(double) Math.round(longitude*10000000d);
						longitude=longitude/10000000;  

						retval = new GeolocationResult(latitude, longitude);
					} catch (NumberFormatException e) { 
						logger.debug(e.getMessage());
						logger.debug("Failed to parse a component.");
					} catch (Exception e) { 
						logger.debug(e.getMessage());
					}
				}
			}
		}

		return retval;
	}

	/**
	 * Determine if a coordinate is in the high seas, i.e. not within any
	 * country or exclusive economic zone.
	 *
	 * @param decimalLatitude latitude of the coordinate to check
	 * @param decimalLongitude longitude of the coordinate to check
	 * @return true if the coordinate is in the high seas, false otherwise including if empty or invalid coordinates were supplied
	 * @throws SourceAuthorityException if there is a problem accessing the shape file
	 */
	public static boolean isHighSeas(String decimalLatitude, String decimalLongitude) throws SourceAuthorityException {
		boolean retval = false;
		if (!GEOUtil.isEmpty(decimalLatitude) && !GEOUtil.isEmpty(decimalLongitude)) { 
			// check if decimalLatitude and decimalLongitude are numeric coordinates
			try {
				Double.parseDouble(decimalLatitude);
				Double.parseDouble(decimalLongitude);
			} catch (NumberFormatException e) {
				logger.debug("Invalid coordinate format: " + decimalLatitude + ", " + decimalLongitude);
				// if either coordinate is not a valid number, return false
				return false;
			}
			// check if decimalLatitude and decimalLongitude are in valid range
			double lat = Double.parseDouble(decimalLatitude);
			double lon = Double.parseDouble(decimalLongitude);
			if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
				// if either coordinate is not in valid range, return false
				logger.debug("Invalid coordinates out of range: " + decimalLatitude + ", " + decimalLongitude);
				return false;
			}
			// check if coordinate is in high seas, i.e. not within any country or exclusive economic zone
			URL combinedShapeFile = GEOUtil.class.getResource("/org.filteredpush.kuration.services/merged_countries_and_eez.shp");
			try {
				SimpleFeatureSource featureSource = SharedShapefiles.getFeatureSource(combinedShapeFile);
			    Filter filter = ECQL.toFilter("CONTAINS(the_geom, POINT(" + decimalLongitude + " " + decimalLatitude + "))");
			    logger.debug(filter.toString());
			    SimpleFeatureCollection collection=featureSource.getFeatures(filter);
			    logger.debug(collection.size());
			    // if the collection is empty, the coordinate is not within any country or exclusive economic zone
			    // and thus in the high seas.
			    if (collection.isEmpty()) {
			    	// high seas are outside any features in combined shape file, so high seas.
			    	retval=true;
			    }
			} catch (CQLException ex) {
				logger.info(ex.getMessage());
				// CQLException is thrown if the filter is not valid, e.g. if the decimalLatitude or decimalLongitude are not numbers.
				retval = false;
			} catch (IOException e) {
				logger.error(e.getMessage());
				throw new SourceAuthorityException("Failed to determine if coordinate is in high seas: " + e.getMessage());
			}
		}
		return retval;
	} 
	
}

