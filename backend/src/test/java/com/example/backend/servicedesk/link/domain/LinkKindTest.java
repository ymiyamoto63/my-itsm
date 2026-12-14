package com.example.backend.servicedesk.link.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LinkKindTest {

    @Test
    @Requirement(id = "R69-0-55", value = "原因の関連付けと修正の関連付けは、1 つの依頼から 1 つだけ持てる")
    void onlyTheCauseAndTheFixAreOnePerRequest() {
        assertThat(Arrays.stream(LinkKind.values()).filter(LinkKind::isOnlyOneFromARequest))
                .containsExactly(LinkKind.CAUSED_BY, LinkKind.FIXED_BY);
    }
}
