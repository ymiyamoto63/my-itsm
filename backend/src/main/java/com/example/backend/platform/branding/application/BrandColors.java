package com.example.backend.platform.branding.application;

import com.example.backend.platform.branding.domain.BrandColor;

public interface BrandColors {

    BrandColor current();

    void change(BrandColor color);
}
