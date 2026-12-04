package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetType;
import com.example.backend.configuration.asset.domain.AssetTypeChanged;
import com.example.backend.configuration.asset.domain.AssetTypeDraft;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AssetTypeAdministration {

    private final AssetTypes types;
    private final ApplicationEventPublisher events;

    public AssetTypeAdministration(AssetTypes types, ApplicationEventPublisher events) {
        this.types = types;
        this.events = events;
    }

    @Transactional
    public AssetType create(AssetTypeDraft draft, User actor) {
        AssetType created = types.insert(draft);
        events.publishEvent(new AssetTypeChanged(actor, created.name(), ChangeKind.CREATED, List.of()));
        return created;
    }

    @Transactional
    public AssetType update(AssetTypeId id, AssetTypeDraft draft, User actor) {
        AssetType before = get(id);
        types.update(id, draft);
        AssetType after = new AssetType(id, draft.name(), draft.attributes());
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("name", before.name(), after.name()),
                new SettingChange(
                        "attributes", String.join(", ", before.attributes()), String.join(", ", after.attributes())));
        if (!changes.isEmpty()) {
            events.publishEvent(new AssetTypeChanged(actor, after.name(), ChangeKind.CHANGED, changes));
        }
        return after;
    }

    @Transactional
    public void delete(AssetTypeId id, User actor) {
        AssetType type = get(id);
        types.delete(id);
        events.publishEvent(new AssetTypeChanged(actor, type.name(), ChangeKind.DELETED, List.of()));
    }

    private AssetType get(AssetTypeId id) {
        return types.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(AssetTypeId id) {
        return new NotFoundException("no asset type " + id.value());
    }
}
