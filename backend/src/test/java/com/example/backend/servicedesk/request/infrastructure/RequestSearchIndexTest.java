package com.example.backend.servicedesk.request.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.Requirement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class RequestSearchIndexTest extends ApiTest {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @Requirement(id = "R68-3-1", value = "依頼の一覧の言葉の検索は、依頼とコメントをすべて読まず、言葉の索引で探す")
    void searchingTheQueueForAWordReadsTheIndexesOfRequestsAndComments() {
        List<String> plan = new ArrayList<>();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            jdbc.sql("SET LOCAL enable_seqscan = off").update();
            jdbc.sql("SET LOCAL enable_indexscan = off").update();
            plan.addAll(jdbc.sql("EXPLAIN SELECT r.id FROM service_requests r JOIN services p ON p.id = r.service_id"
                            + " WHERE true" + JdbcServiceRequests.matchesTerm(0))
                    .param("term0", "%プリンター%")
                    .query(String.class)
                    .list());
        });

        assertThat(String.join("\n", plan))
                .contains("service_requests_search_idx")
                .contains("request_comments_search_idx");
    }
}
