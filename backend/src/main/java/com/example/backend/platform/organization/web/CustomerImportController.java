package com.example.backend.platform.organization.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.application.CustomerImport;
import com.example.backend.platform.organization.domain.CustomerImportProblem;
import com.example.backend.platform.organization.domain.CustomerImportResult;
import com.example.backend.platform.organization.domain.CustomerImportRow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customer-companies/import")
class CustomerImportController {

    record ImportBody(
            @NotNull @Size(max = CustomerImport.MAX_ROWS) List<@NotNull @Valid Row> rows) {

        List<CustomerImportRow> toRows() {
            return rows.stream().map(Row::toRow).toList();
        }
    }

    record Row(
            @NotNull String company,
            @NotNull String organization,
            @NotNull String email,
            @NotNull String name) {

        CustomerImportRow toRow() {
            return new CustomerImportRow(company, organization, email, name);
        }
    }

    record ProblemResponse(int row, CustomerImportProblem problem) {}

    record ImportResponse(
            int rows,
            int companies,
            int organizations,
            int invitations,
            int memberships,
            boolean imported,
            List<ProblemResponse> problems) {

        static ImportResponse of(CustomerImportResult result) {
            return new ImportResponse(
                    result.rows(),
                    result.companies(),
                    result.organizations(),
                    result.invitations(),
                    result.memberships(),
                    result.imported(),
                    result.problems().stream()
                            .map(problem -> new ProblemResponse(problem.row(), problem.problem()))
                            .toList());
        }
    }

    private final CustomerImport customerImport;

    CustomerImportController(CustomerImport customerImport) {
        this.customerImport = customerImport;
    }

    @PostMapping("/check")
    ImportResponse check(@Valid @RequestBody ImportBody body) {
        return ImportResponse.of(customerImport.check(body.toRows()));
    }

    @PostMapping
    ImportResponse apply(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ImportBody body) {
        return ImportResponse.of(customerImport.apply(body.toRows(), signedIn.user()));
    }
}
