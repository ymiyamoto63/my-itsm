package com.example.backend.integration.automation.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.backend.Requirement;
import com.example.backend.integration.automation.domain.AssigneePresence;
import com.example.backend.integration.automation.domain.ChatService;
import com.example.backend.integration.automation.domain.Conditions;
import com.example.backend.integration.automation.domain.RuleAction;
import com.example.backend.integration.automation.domain.RuleDraft;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.platform.identity.application.StaffDirectory;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.workflow.application.Workflows;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.shared.domain.InvalidInputException;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.ApplicationEventPublisher;

class RuleAdministrationTest {

    private static final ItServiceKey KEY = new ItServiceKey("HOOK");
    private static final URI PLAIN = URI.create("http://hooks.example.com/rule");
    private static final User ADMIN =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("admin@example.com"), "管理者", Role.ADMIN);

    private final Webhooks webhooks = mock(Webhooks.class);
    private final AutomationRules rules = mock(AutomationRules.class);
    private final RuleAdministration administration = new RuleAdministration(
            mock(ItServiceAdministration.class),
            mock(Workflows.class),
            mock(StaffDirectory.class),
            mock(TeamDirectory.class),
            mock(AgentScope.class),
            rules,
            mock(ApplicationEventPublisher.class),
            mock(ItServiceStewards.class),
            webhooks);

    static List<RuleAction> sendingActions() {
        return List.of(new RuleAction.CallWebhook(PLAIN), new RuleAction.PostToChat(ChatService.SLACK, PLAIN, "届いた"));
    }

    @ParameterizedTest
    @Requirement(id = "R69-0-239")
    @MethodSource("sendingActions")
    void aRuleThatSendsToAnAddressTheWebhooksRefuseIsNotSaved(RuleAction action) {
        when(webhooks.accepts(PLAIN)).thenReturn(false);

        assertThatThrownBy(() -> administration.create(KEY, draft(action), ADMIN))
                .isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("https");
        verify(rules, never()).insert(any(), any());
    }

    private static RuleDraft draft(RuleAction action) {
        return new RuleDraft(
                "送る",
                true,
                Trigger.REQUEST_CREATED,
                null,
                new Conditions(Set.of(), Set.of(), Set.of(), Set.of(), Labels.of(Set.of()), AssigneePresence.ANY),
                List.of(action));
    }
}
