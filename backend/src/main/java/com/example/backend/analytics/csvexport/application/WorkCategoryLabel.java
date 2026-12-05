package com.example.backend.analytics.csvexport.application;

import com.example.backend.platform.supportdesk.domain.WorkCategory;

final class WorkCategoryLabel {

    private WorkCategoryLabel() {}

    static String of(WorkCategory category) {
        return switch (category) {
            case SERVICE_REQUEST -> "サービスリクエスト";
            case INCIDENT -> "インシデント";
            case PROBLEM -> "問題";
            case CHANGE -> "変更";
        };
    }
}
