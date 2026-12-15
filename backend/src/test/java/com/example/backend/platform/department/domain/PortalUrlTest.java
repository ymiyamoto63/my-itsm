package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;

class PortalUrlTest {

    @Test
    void keepsAWebAddressWithoutSurroundingSpaces() {
        assertThat(new PortalUrl("  HTTPS://portal.example.com/a?b=1  ").value())
                .isEqualTo("HTTPS://portal.example.com/a?b=1");
        assertThat(new PortalUrl("http://intra.example.com").value()).isEqualTo("http://intra.example.com");
    }

    @Test
    @Requirement(id = "R69-0-144")
    void acceptsTheLongestAllowedAddress() {
        String prefix = "https://portal.example.com/";
        String longest = prefix + "a".repeat(PortalUrl.LIMIT - prefix.length());
        assertThat(new PortalUrl(longest).value()).hasSize(PortalUrl.LIMIT);
        assertThatThrownBy(() -> new PortalUrl(longest + "a")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-144")
    void rejectsAddressesThatAreNotWebPages() {
        for (String url : new String[] {
            "javascript:alert(1)",
            "ftp://files.example.com/",
            "portal.example.com",
            "https:///no-host",
            "https://user:secret@portal.example.com/",
            "https://portal example.com/"
        }) {
            assertThatThrownBy(() -> new PortalUrl(url)).as(url).isInstanceOf(InvalidInputException.class);
        }
    }
}
