package com.example.backend.dataexport.application;

import com.example.backend.shared.application.AdminOnly;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class TenantDataCopy {

    private final TenantData data;

    public TenantDataCopy(TenantData data) {
        this.data = data;
    }

    @Transactional(readOnly = true)
    public void copyTo(TableWriter writer) {
        data.copyTo(writer);
    }
}
