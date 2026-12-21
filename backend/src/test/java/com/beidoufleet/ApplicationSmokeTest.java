package com.beidoufleet;

import com.beidoufleet.fleet.VehicleRepository;
import com.beidoufleet.identity.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.jt808.gateway-enabled=false",
        "app.demo.simulation-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:beidou-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "spring.jpa.hibernate.ddl-auto=validate"
})
class ApplicationSmokeTest {

    @Autowired
    VehicleRepository vehicles;

    @Autowired
    UserAccountRepository users;

    @Test
    void migrationsAndDemoDataLoad() {
        assertThat(vehicles.countByTenantId("demo-park")).isEqualTo(12);
        assertThat(users.findByTenantIdAndUsername("demo-park", "admin")).isPresent();
    }
}
