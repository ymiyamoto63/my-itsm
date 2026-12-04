package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriorityTest {

    @Test
    void everyPriorityHasItsOwnLabel() {
        List<String> labels =
                Arrays.stream(Priority.values()).map(Priority::label).toList();

        assertThat(labels).containsExactly("最高", "高", "中", "低", "最低");
    }
}
