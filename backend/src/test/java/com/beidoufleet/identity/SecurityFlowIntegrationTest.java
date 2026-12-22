package com.beidoufleet.identity;

import com.beidoufleet.alarm.AlarmEvent;
import com.beidoufleet.alarm.AlarmEventRepository;
import com.beidoufleet.alarm.AlarmLevel;
import com.beidoufleet.alarm.AlarmService;
import com.beidoufleet.alarm.AlarmStatus;
import com.beidoufleet.alarm.AlarmType;
import com.beidoufleet.alarm.AuditLog;
import com.beidoufleet.alarm.AuditLogRepository;
import com.beidoufleet.fleet.RiskLevel;
import com.beidoufleet.fleet.ServiceEdition;
import com.beidoufleet.fleet.Vehicle;
import com.beidoufleet.fleet.VehicleController;
import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.fleet.VehicleView;
import com.beidoufleet.fleet.VehicleStatus;
import com.beidoufleet.fleet.VehicleType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:security-flow-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Transactional
class SecurityFlowIntegrationTest {

    @Autowired
    private AuthController authController;

    @Autowired
    private AlarmService alarmService;

    @Autowired
    private AlarmEventRepository alarms;

    @Autowired
    private AuditLogRepository auditLogs;

    @Autowired
    private VehicleRepository vehicles;

    @Autowired
    private VehicleController vehicleController;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void demoAdminCanLoginAndReceivesExpectedRoles() {
        AuthController.LoginResponse response = authController.login(
                new AuthController.LoginRequest("demo-park", "admin", "demo123")
        );

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.tenantId()).isEqualTo("demo-park");
        assertThat(response.roles()).containsExactly("FLEET_ADMIN", "DISPATCHER");
    }

    @Test
    void loginWithWrongPasswordReturnsUnauthorized() {
        assertThatThrownBy(() -> authController.login(
                new AuthController.LoginRequest("demo-park", "admin", "wrong-password")
        ))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void resolvingAnAlarmWritesAnAuditRecord() {
        authenticate("demo-park", "admin", "FLEET_ADMIN", "DISPATCHER");
        long auditCountBefore = auditLogs.count();

        alarmService.resolve("alm-001");

        AlarmEvent resolved = alarms.findByIdAndTenantId("alm-001", "demo-park").orElseThrow();
        assertThat(resolved.getStatus()).isEqualTo(AlarmStatus.RESOLVED);
        assertThat(resolved.getAssignee()).isEqualTo("admin");
        assertThat(auditLogs.count()).isEqualTo(auditCountBefore + 1);
        List<AuditLog> entries = auditLogs.findAll().stream()
                .filter(entry -> "alm-001".equals(entry.getTargetId()))
                .toList();
        assertThat(entries).hasSize(1);
        assertThat(entries.getFirst().getTenantId()).isEqualTo("demo-park");
        assertThat(entries.getFirst().getAction()).isEqualTo("ALARM_RESOLVE");
        assertThat(entries.getFirst().getActor()).isEqualTo("admin");
    }

    @Test
    void tenantCannotReadOrResolveAnotherTenantsAlarm() {
        Instant now = Instant.now();
        vehicles.save(new Vehicle(
                "veh-tenant-b",
                "tenant-b",
                "TENANT-B-001",
                "Other tenant vehicle",
                VehicleType.PATROL,
                ServiceEdition.PARK,
                VehicleStatus.ONLINE,
                "Other driver",
                BigDecimal.valueOf(30.91),
                BigDecimal.valueOf(121.88),
                BigDecimal.valueOf(20),
                now,
                RiskLevel.NORMAL,
                "terminal-tenant-b",
                now
        ));
        alarms.save(new AlarmEvent(
                "alm-tenant-b",
                "tenant-b",
                "veh-tenant-b",
                AlarmType.SPEEDING,
                AlarmLevel.HIGH,
                AlarmStatus.OPEN,
                "Other tenant alarm",
                now,
                null,
                null,
                now
        ));
        authenticate("demo-park", "admin", "FLEET_ADMIN", "DISPATCHER");

        assertThat(alarmService.latest())
                .allMatch(view -> !"alm-tenant-b".equals(view.id()));
        assertThatThrownBy(() -> alarmService.resolve("alm-tenant-b"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThat(alarms.findByIdAndTenantId("alm-tenant-b", "tenant-b").orElseThrow().getStatus())
                .isEqualTo(AlarmStatus.OPEN);
    }

    @Test
    void fleetAdminCanBindReplaceAndUnbindTerminalWithinTenant() {
        authenticate("demo-park", "admin", "FLEET_ADMIN", "DISPATCHER");

        VehicleView bound = vehicleController.bindTerminal(
                "veh-001",
                new VehicleController.TerminalBindingRequest("013800000099")
        );
        assertThat(bound.terminalId()).isEqualTo("013800000099");
        assertThat(auditLogs.findAll())
                .filteredOn(entry -> "veh-001".equals(entry.getTargetId()))
                .extracting(AuditLog::getAction)
                .containsExactlyInAnyOrder("TERMINAL_BIND");

        assertThatThrownBy(() -> vehicleController.bindTerminal(
                "veh-002",
                new VehicleController.TerminalBindingRequest("013800000099")
        ))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        assertThatThrownBy(() -> vehicleController.bindTerminal(
                "veh-001",
                new VehicleController.TerminalBindingRequest("not-a-terminal")
        ))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        VehicleView unbound = vehicleController.bindTerminal(
                "veh-001",
                new VehicleController.TerminalBindingRequest("  ")
        );
        assertThat(unbound.terminalId()).isNull();
        assertThat(auditLogs.findAll())
                .filteredOn(entry -> "veh-001".equals(entry.getTargetId()))
                .extracting(AuditLog::getAction)
                .containsExactlyInAnyOrder("TERMINAL_BIND", "TERMINAL_UNBIND");
    }

    private void authenticate(String tenantId, String username, String... roles) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(username)
                .claim("tenant_id", tenantId)
                .claim("display_name", username)
                .claim("roles", List.of(roles))
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(
                jwt,
                List.of(new SimpleGrantedAuthority("ROLE_FLEET_ADMIN"))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
