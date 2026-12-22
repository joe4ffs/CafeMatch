package com.cafematch.places;

public class PlaceNotFoundException extends RuntimeException {

    public PlaceNotFoundException(String placeId) {
        super("Place not found: " + placeId);
    }
}
