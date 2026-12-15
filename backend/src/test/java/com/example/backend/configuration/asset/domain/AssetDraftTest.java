package com.example.backend.configuration.asset.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AssetDraftTest {

    private static final AssetType LAPTOP =
            new AssetType(new AssetTypeId(UUID.randomUUID()), "ノート PC", List.of("シリアル番号", "OS", "購入日"));

    @Test
    @Requirement(id = "R69-0-302", value = "資産の種類の属性は重ならず 20 個までで、資産はその種類の属性だけを 200 文字までの値で持つ")
    void aTypeListsAtMostTwentyDistinctAttributes() {
        assertThat(new AssetTypeDraft(" PC ", List.of(" OS ", "色")))
                .isEqualTo(new AssetTypeDraft("PC", List.of("OS", "色")));
        assertThat(new AssetTypeDraft("PC", names(20)).attributes()).hasSize(20);
        assertThatThrownBy(() -> new AssetTypeDraft("PC", names(21))).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new AssetTypeDraft("PC", List.of("OS", "os")))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new AssetTypeDraft(" ", List.of())).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-302")
    void anAssetKeepsTheFilledAttributesOfItsTypeInTheTypesOrder() {
        AssetDraft draft = new AssetDraft(
                LAPTOP.id(), "PC-1", null, null, Map.of("購入日", "2030-04-01", "シリアル番号", " SN-1 ", "OS", " "));

        assertThat(draft.attributesOf(LAPTOP))
                .containsExactly(new AssetAttribute("シリアル番号", "SN-1"), new AssetAttribute("購入日", "2030-04-01"));
    }

    @Test
    @Requirement(id = "R69-0-302")
    void anAssetOnlyHasAttributesOfItsTypeWithShortValues() {
        assertThatThrownBy(() -> new AssetDraft(LAPTOP.id(), "PC-1", null, null, Map.of("色", "黒")).attributesOf(LAPTOP))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new AssetDraft(LAPTOP.id(), "PC-1", null, null, Map.of("OS", "a".repeat(200))).attributesOf(LAPTOP))
                .hasSize(1);
        assertThatThrownBy(() -> new AssetDraft(LAPTOP.id(), "PC-1", null, null, Map.of("OS", "a".repeat(201)))
                        .attributesOf(LAPTOP))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new AssetDraft(LAPTOP.id(), " ", null, null, Map.of()))
                .isInstanceOf(InvalidInputException.class);
    }

    private static List<String> names(int count) {
        return IntStream.range(0, count).mapToObj(index -> "属性" + index).toList();
    }
}
