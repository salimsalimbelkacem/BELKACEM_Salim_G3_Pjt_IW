package com.revisia.auth.repository;

import com.revisia.auth.entity.UserAccount;
import com.revisia.auth.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<UserAccount> findByRoleOrderByLastNameAscFirstNameAsc(UserRole role);

    List<UserAccount> findAllByOrderByRoleAscLastNameAscFirstNameAsc();
}
