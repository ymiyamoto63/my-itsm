package com.example.backend.servicedesk.link.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LinkKindTest {

    @Test
    void onlyTheCauseAndTheFixAreOnePerRequest() {
        assertThat(Arrays.stream(LinkKind.values()).filter(LinkKind::isOnlyOneFromARequest))
                .containsExactly(LinkKind.CAUSED_BY, LinkKind.FIXED_BY);
    }
}
