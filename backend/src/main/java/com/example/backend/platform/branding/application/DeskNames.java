package com.example.backend.platform.branding.application;

import com.example.backend.platform.branding.domain.DeskName;

public interface DeskNames {

    DeskName current();

    void rename(DeskName name);
}
