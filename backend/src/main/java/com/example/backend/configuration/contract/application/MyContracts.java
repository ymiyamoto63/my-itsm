package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class MyContracts {

    private final Contracts contracts;

    public MyContracts(Contracts contracts) {
        this.contracts = contracts;
    }

    @Transactional(readOnly = true)
    public List<Contract> of(User viewer) {
        return contracts.findApplyingTo(viewer.id());
    }
}
