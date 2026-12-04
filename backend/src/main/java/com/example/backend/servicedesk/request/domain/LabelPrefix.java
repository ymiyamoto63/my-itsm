package com.example.backend.servicedesk.request.domain;

import java.text.Normalizer;
import java.util.Locale;

public record LabelPrefix(String value) {

    public LabelPrefix {
        value = Normalizer.normalize(value, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
    }
}
