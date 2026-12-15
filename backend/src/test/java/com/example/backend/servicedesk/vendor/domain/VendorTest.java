package com.example.backend.servicedesk.vendor.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VendorTest {

    private static final VendorId ID = new VendorId(UUID.randomUUID());

    @Test
    @Requirement(id = "R69-0-131", value = "委託先の名前は 1〜100 文字、連絡先は 500 文字、先方の問い合わせ番号は 100 文字まで")
    void aNameAndAContactFitUpToTheirLimits() {
        assertThat(new Vendor(ID, "x".repeat(100), "y".repeat(500)).name()).hasSize(100);
        assertThatThrownBy(() -> new Vendor(ID, "x".repeat(101), "")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new Vendor(ID, "x", "y".repeat(501))).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new Vendor(ID, "  ", "")).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void aVendorIsDescribedByItsNameAndItsContactWhenThereIsOne() {
        assertThat(new Vendor(ID, "回線事業者", "").describe()).isEqualTo("回線事業者");
        assertThat(new Vendor(ID, "回線事業者", "03-0000-0000").describe()).isEqualTo("回線事業者 (03-0000-0000)");
    }

    @Test
    @Requirement(id = "R69-0-131")
    void aTicketNumberFitsInOneHundredCharacters() {
        Vendor vendor = new Vendor(ID, "回線事業者", "");
        assertThat(new VendorTicket(vendor, " " + "1".repeat(100) + " ").reference())
                .hasSize(100);
        assertThatThrownBy(() -> new VendorTicket(vendor, "1".repeat(101))).isInstanceOf(InvalidInputException.class);
    }
}
