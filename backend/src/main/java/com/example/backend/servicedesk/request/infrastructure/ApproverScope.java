package com.example.backend.servicedesk.request.infrastructure;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ApproverScope {

    private static final Pattern MAY_DECIDE = Pattern.compile("MAY_DECIDE\\((\\w+)\\)");

    private ApproverScope() {}

    static String within(String sql) {
        return MAY_DECIDE.matcher(sql).replaceAll(found -> Matcher.quoteReplacement(mayDecide(found.group(1))));
    }

    private static String mayDecide(String approver) {
        return """
                (NOT EXISTS (SELECT 1 FROM users au WHERE au.id = %1$s.user_id AND au.role = 'CUSTOMER')
                 OR NOT EXISTS (SELECT 1 FROM users ru WHERE ru.id = r.reporter_id AND ru.role = 'CUSTOMER')
                 OR EXISTS (
                     SELECT 1 FROM organization_members am
                     JOIN organizations ao ON ao.id = am.organization_id
                     JOIN organizations ro ON ro.company_id = ao.company_id
                     JOIN organization_members rm ON rm.organization_id = ro.id
                     WHERE am.user_id = %1$s.user_id AND rm.user_id = r.reporter_id))\
                """.formatted(approver);
    }
}
