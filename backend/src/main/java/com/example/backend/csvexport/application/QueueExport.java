package com.example.backend.csvexport.application;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.application.RequestDesk;
import com.example.backend.request.domain.Label;
import com.example.backend.request.domain.QueueFilter;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.CsvTable;
import com.example.backend.team.domain.TeamRef;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class QueueExport {

    static final List<String> HEADER =
            List.of("キー", "要約", "リクエストタイプ", "作業の種類", "ステータス", "優先度", "報告者", "担当者", "チーム", "ラベル", "作成日時", "更新日時");

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RequestDesk desk;

    public QueueExport(RequestDesk desk) {
        this.desk = desk;
    }

    @Transactional(readOnly = true)
    public CsvTable queue(User viewer, QueueFilter filter, ZoneId zone) {
        return new CsvTable(
                HEADER,
                desk.queue(viewer, filter).stream()
                        .map(request -> row(request, zone))
                        .toList());
    }

    private static List<String> row(ServiceRequest request, ZoneId zone) {
        TeamRef team = request.team();
        return List.of(
                request.key().value(),
                request.content().summary(),
                request.requestTypeName(),
                category(request.workCategory()),
                request.status().name(),
                request.priority().label(),
                request.reporter().displayName(),
                name(request.assignee()),
                team == null ? "" : team.name(),
                request.labels().values().stream().map(Label::value).collect(Collectors.joining(" ")),
                time(request.createdAt(), zone),
                time(request.updatedAt(), zone));
    }

    private static String category(WorkCategory category) {
        return switch (category) {
            case SERVICE_REQUEST -> "サービスリクエスト";
            case INCIDENT -> "インシデント";
            case PROBLEM -> "問題";
            case CHANGE -> "変更";
        };
    }

    private static String name(@Nullable Participant participant) {
        return participant == null ? "" : participant.displayName();
    }

    private static String time(Instant at, ZoneId zone) {
        return TIME.format(at.atZone(zone));
    }
}
