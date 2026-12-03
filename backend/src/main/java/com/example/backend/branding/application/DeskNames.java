package com.example.backend.branding.application;

import com.example.backend.branding.domain.DeskName;

public interface DeskNames {

    DeskName current();

    void rename(DeskName name);
}
