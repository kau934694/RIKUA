package com.example.rikua;

final class GeoCoordinates {

    private GeoCoordinates() {
    }

    static boolean isValid(double latitude, double longitude) {
        return isValidLatitude(latitude) && isValidLongitude(longitude);
    }

    static boolean isValidLatitude(double latitude) {
        return Double.isFinite(latitude) && latitude >= -90 && latitude <= 90;
    }

    static boolean isValidLongitude(double longitude) {
        return Double.isFinite(longitude) && longitude >= -180 && longitude <= 180;
    }
}
