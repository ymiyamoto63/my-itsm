package com.example.backend.analytics.monthlyreport.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import java.time.YearMonth;

public record SendDay(int value) {

    public static final int LAST = 28;

    public SendDay {
        if (value < 1 || value > LAST) {
            throw new InvalidInputException("a monthly report is sent on a day from 1 to " + LAST);
        }
    }

    public LocalDate in(YearMonth month) {
        return month.atDay(value);
    }

    public YearMonth lastMonthDueOn(LocalDate today) {
        YearMonth current = YearMonth.from(today);
        return today.isBefore(in(current)) ? current.minusMonths(2) : current.minusMonths(1);
    }
}
