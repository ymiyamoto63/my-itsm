package com.example.backend.platform.workflow.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkflowTest {

    private final WorkflowStatus resolved = status("解決", StatusCategory.RESOLVED);
    private final WorkflowStatus waiting = status("受付", StatusCategory.WAITING_FOR_SUPPORT);
    private final WorkflowStatus alsoResolved = status("却下", StatusCategory.RESOLVED);
    private final Workflow workflow =
            new Workflow(List.of(resolved, waiting, alsoResolved), waiting.id(), Set.of(), Map.of());

    @Test
    @Requirement(id = "R69-0-217", value = "依頼はワークフローの最初のステータスから始まり、解決すると解決済みの分類の最初のステータスに移る")
    void requestsStartInTheInitialStatusWhereverItIsListed() {
        assertThat(workflow.initialStatus()).isEqualTo(waiting);
    }

    @Test
    @Requirement(id = "R69-0-217")
    void resolvingMovesToTheFirstResolvedStatus() {
        assertThat(workflow.resolution()).isEqualTo(resolved);
    }

    private static WorkflowStatus status(String name, StatusCategory category) {
        return new WorkflowStatus(new StatusId(UUID.randomUUID()), name, category);
    }
}
