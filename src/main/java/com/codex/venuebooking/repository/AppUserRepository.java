package com.codex.venuebooking.repository;

import com.codex.venuebooking.domain.AppUser;
import com.codex.venuebooking.domain.UserRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByEmailIgnoreCase(String email);

    List<AppUser> findByRole(UserRole role);
}
