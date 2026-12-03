package com.example.backend.serviceaccount.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.serviceaccount.domain.Place;
import com.example.backend.serviceaccount.domain.PlaceId;
import com.example.backend.serviceaccount.domain.PlaceKind;
import com.example.backend.serviceaccount.domain.ServiceAccount;
import com.example.backend.serviceaccount.domain.UnitName;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Optional;

public interface ServiceAccounts {

    List<ServiceAccount> findAll();

    Optional<ServiceAccount> findById(ServiceAccountId id);

    List<ServiceAccount> findByMember(UserId member);

    ServiceAccount defaultAccount();

    ServiceAccount insert(UnitName name, Optional<PlaceId> site, Optional<PlaceId> department);

    void update(ServiceAccountId id, UnitName name, Optional<PlaceId> site, Optional<PlaceId> department);

    void delete(ServiceAccountId id);

    List<User> findMembers(ServiceAccountId id);

    void addMember(ServiceAccountId id, UserId member);

    void removeMember(ServiceAccountId id, UserId member);

    List<Place> places(PlaceKind kind);

    Place insertPlace(PlaceKind kind, UnitName name);

    void renamePlace(PlaceKind kind, PlaceId id, UnitName name);

    void deletePlace(PlaceKind kind, PlaceId id);
}
