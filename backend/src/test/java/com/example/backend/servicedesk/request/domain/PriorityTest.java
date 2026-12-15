package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriorityTest {

    @Test
    @Requirement(id = "R69-0-15")
    void everyPriorityHasItsOwnLabel() {
        List<String> labels =
                Arrays.stream(Priority.values()).map(Priority::label).toList();

        assertThat(labels).containsExactly("最高", "高", "中", "低", "最低");
    }
}
