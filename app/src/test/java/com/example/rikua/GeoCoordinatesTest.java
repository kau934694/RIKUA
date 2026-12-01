package com.example.rikua;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GeoCoordinatesTest {

    @Test
    public void acceptsCoordinateBoundaries() {
        assertTrue(GeoCoordinates.isValid(-90, -180));
        assertTrue(GeoCoordinates.isValid(90, 180));
        assertTrue(GeoCoordinates.isValid(0, 0));
    }

    @Test
    public void rejectsOutOfRangeAndNonFiniteCoordinates() {
        assertFalse(GeoCoordinates.isValid(-90.0001, 0));
        assertFalse(GeoCoordinates.isValid(0, 180.0001));
        assertFalse(GeoCoordinates.isValid(Double.NaN, 0));
        assertFalse(GeoCoordinates.isValid(0, Double.POSITIVE_INFINITY));
    }
}
