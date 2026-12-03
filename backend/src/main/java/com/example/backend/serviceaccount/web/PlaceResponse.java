package com.example.backend.serviceaccount.web;

import com.example.backend.serviceaccount.domain.Place;
import java.util.UUID;

record PlaceResponse(UUID id, String name) {

    static PlaceResponse of(Place place) {
        return new PlaceResponse(place.id().value(), place.name());
    }
}
