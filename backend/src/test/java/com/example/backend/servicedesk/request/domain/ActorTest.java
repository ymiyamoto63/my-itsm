package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.EmailAddress;
import org.junit.jupiter.api.Test;

class ActorTest {

    @Test
    void aMailCopyIsNeitherStaffNorAPerson() {
        Actor copy = new Actor.MailCopy(new EmailAddress("boss@example.com"));

        assertThat(copy.isStaff()).isFalse();
        assertThat(copy.person()).isEmpty();
    }
}
