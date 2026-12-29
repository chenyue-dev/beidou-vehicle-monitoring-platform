package com.beidoufleet.alarm;

import com.beidoufleet.identity.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogRepository auditLogs;
    private final CurrentUser currentUser;

    public AuditLogController(AuditLogRepository auditLogs, CurrentUser currentUser) {
        this.auditLogs = auditLogs;
        this.currentUser = currentUser;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('FLEET_ADMIN','DISPATCHER','SAFETY_OFFICER')")
    public List<AuditLogView> latest() {
        return auditLogs.findTop100ByTenantIdOrderByCreatedAtDesc(currentUser.tenantId())
                .stream()
                .map(AuditLogView::from)
                .toList();
    }
}
