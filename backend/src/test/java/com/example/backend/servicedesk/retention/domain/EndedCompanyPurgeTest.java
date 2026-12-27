package com.example.backend.servicedesk.retention.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import org.junit.jupiter.api.Test;

class EndedCompanyPurgeTest {

    @Test
    void removesSomethingWhenAnyRequestAssetOrCustomerIsGone() {
        assertThat(new EndedCompanyPurge("会社", List.of(), 0, 0).removedAnything())
                .isFalse();
        assertThat(new EndedCompanyPurge("会社", List.of(RequestKey.parse("IT-1")), 0, 0).removedAnything())
                .isTrue();
        assertThat(new EndedCompanyPurge("会社", List.of(), 1, 0).removedAnything())
                .isTrue();
        assertThat(new EndedCompanyPurge("会社", List.of(), 0, 1).removedAnything())
                .isTrue();
    }

    @Test
    void countsWhatItRemoved() {
        EndedCompanyPurge purge = new EndedCompanyPurge("会社", List.of(), 200, 0);
        assertThat(purge.total()).isPositive();
        assertThat(purge.isLarge()).isTrue();
        assertThat(new EndedCompanyPurge("会社", List.of(), 1, 0).isLarge()).isFalse();
    }
}
