package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.application.AssetRelationBook;
import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRef;
import com.example.backend.configuration.asset.domain.AssetRelation;
import com.example.backend.configuration.asset.domain.AssetRelationId;
import com.example.backend.configuration.asset.domain.AssetRelationKind;
import com.example.backend.platform.identity.application.SignedInUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assets/{id}/relations")
class AssetRelationController {

    record RelationBody(@NotNull UUID targetId, @NotNull AssetRelationKind kind) {}

    record Target(UUID id, String name, String typeName) {

        static Target of(AssetRef asset) {
            return new Target(asset.id().value(), asset.name(), asset.typeName());
        }
    }

    record RelationResponse(UUID id, AssetRelationKind kind, Target from, Target to) {

        static RelationResponse of(AssetRelation relation) {
            return new RelationResponse(
                    relation.id().value(), relation.kind(), Target.of(relation.from()), Target.of(relation.to()));
        }
    }

    private final AssetRelationBook book;

    AssetRelationController(AssetRelationBook book) {
        this.book = book;
    }

    @GetMapping
    List<RelationResponse> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return book.around(signedIn.user(), new AssetId(id)).stream()
                .map(RelationResponse::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    RelationResponse relate(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody RelationBody body) {
        return RelationResponse.of(
                book.relate(signedIn.user(), new AssetId(id), new AssetId(body.targetId()), body.kind()));
    }

    @DeleteMapping("/{relationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unrelate(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @PathVariable UUID relationId) {
        book.unrelate(signedIn.user(), new AssetId(id), new AssetRelationId(relationId));
    }
}
