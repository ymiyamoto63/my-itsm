package com.example.backend.csvexport.application;

import com.example.backend.project.domain.WorkCategory;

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
