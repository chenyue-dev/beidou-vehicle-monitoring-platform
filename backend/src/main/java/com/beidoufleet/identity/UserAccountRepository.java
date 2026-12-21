package com.beidoufleet.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {

    Optional<UserAccount> findByTenantIdAndUsername(String tenantId, String username);
}
