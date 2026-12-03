package com.example.backend.report.application;

import com.example.backend.request.application.ServiceRequests;
import com.example.backend.shared.application.OperatorOnly;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@OperatorOnly
public class RequestVolume {

    public static final Duration RECENT = Duration.ofDays(30);

    private final ServiceRequests requests;

    public RequestVolume(ServiceRequests requests) {
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public ServiceRequests.Counts count() {
        return requests.count(RECENT);
    }
}
