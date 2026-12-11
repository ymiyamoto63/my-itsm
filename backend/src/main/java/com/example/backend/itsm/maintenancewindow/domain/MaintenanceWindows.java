package com.example.backend.itsm.maintenancewindow.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

public record MaintenanceWindows(List<MaintenanceWindow> windows) {

    public static final int MAX_WINDOWS = 14;

    public MaintenanceWindows {
        if (windows.size() > MAX_WINDOWS) {
            throw new InvalidInputException("a company has at most " + MAX_WINDOWS + " maintenance windows");
        }
        if (new HashSet<>(windows.stream()
                                .map(window -> window.day() + " " + window.start())
                                .toList())
                        .size()
                != windows.size()) {
            throw new InvalidInputException("two maintenance windows start on the same day at the same time");
        }
        windows = windows.stream()
                .sorted(Comparator.comparing(MaintenanceWindow::day).thenComparing(MaintenanceWindow::start))
                .toList();
    }

    public boolean cover(ZonedDateTime from, ZonedDateTime to) {
        return windows.stream().anyMatch(window -> window.covers(from, to));
    }

    public String text() {
        return windows.stream().map(MaintenanceWindow::text).collect(Collectors.joining("、"));
    }
}
