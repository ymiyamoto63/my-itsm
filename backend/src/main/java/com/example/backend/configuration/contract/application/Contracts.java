package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.configuration.contract.domain.ContractTerms;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Contracts {

    List<Contract> findByCompany(CustomerCompanyId company);

    List<Contract> findByService(ItServiceId service);

    List<Contract> findApplyingTo(UserId customer, ItServiceId service);

    List<Contract> findApplyingTo(UserId customer);

    Optional<ContractId> findGoverning(UserId customer, ItServiceId service);

    Optional<Contract> find(ContractId id);

    ContractId insert(
            ItServiceId service, CustomerScope.Kind party, UUID partyId, ContractPeriod period, ContractTerms terms);

    void changePeriod(ContractId id, ContractPeriod period);

    void changeTerms(ContractId id, ContractTerms terms);

    void delete(ContractId id);

    List<CustomerCompanyId> companiesWhoseContractsAllEndedBefore(LocalDate day);
}
