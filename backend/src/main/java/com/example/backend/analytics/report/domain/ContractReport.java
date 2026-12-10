package com.example.backend.analytics.report.domain;

import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.satisfaction.domain.Satisfaction;
import com.example.backend.servicedesk.sla.domain.SlaReadings;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record ContractReport(
        ContractId contract,
        String serviceName,
        CustomerScope party,
        String planName,
        int created,
        int resolved,
        List<ItServiceReport.SlaResult> sla,
        List<Integer> ratings,
        @Nullable Availability availability) {

    public ContractReport {
        sla = List.copyOf(sla);
        ratings = List.copyOf(ratings);
    }

    public static ContractReport of(
            Contract contract,
            List<ServiceRequest> created,
            SlaReadings readings,
            Map<RequestId, Satisfaction> satisfactions,
            @Nullable Availability availability) {
        return new ContractReport(
                contract.id(),
                contract.serviceName(),
                contract.party(),
                contract.plan().name(),
                created.size(),
                (int) created.stream()
                        .filter(request -> !request.status().category().isOpen())
                        .count(),
                ItServiceReport.slaOf(created, readings),
                ItServiceReport.ratingsOf(created, satisfactions),
                availability);
    }
}
