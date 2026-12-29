package com.beidoufleet.alarm;

import com.beidoufleet.identity.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alarm-settings")
public class AlarmRuleSettingsController {

    private final AlarmRuleSettingsService settings;
    private final CurrentUser currentUser;

    public AlarmRuleSettingsController(
            AlarmRuleSettingsService settings,
            CurrentUser currentUser
    ) {
        this.settings = settings;
        this.currentUser = currentUser;
    }

    @GetMapping
    public AlarmRuleSettingsView current() {
        return settings.currentView(currentUser.tenantId());
    }

    @PutMapping
    @PreAuthorize("hasRole('FLEET_ADMIN')")
    public AlarmRuleSettingsView update(@RequestBody AlarmRuleSettingsRequest request) {
        return settings.update(currentUser.tenantId(), request, currentUser.username());
    }
}
