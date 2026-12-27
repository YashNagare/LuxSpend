package com.luxspend.backend.user;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select appUser from AppUser appUser where appUser.id = :userId")
    Optional<AppUser> findByIdForUpdate(@Param("userId") UUID userId);

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);
}
