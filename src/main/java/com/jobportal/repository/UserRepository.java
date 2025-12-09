package com.jobportal.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.jobportal.model.User;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByUsername(String username);
    User findByEmail(String email);
    
    /**
     * Atomically increment failed login attempts for a user
     * @param email user email
     * @return number of rows updated (should be 1 if user exists)
     */
    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.failedLoginAttempts = COALESCE(u.failedLoginAttempts, 0) + 1 WHERE u.email = :email")
    int incrementFailedLoginAttempts(@Param("email") String email);
    
    /**
     * Atomically reset lockout fields (failed attempts and lockout time)
     * @param email user email
     * @return number of rows updated (should be 1 if user exists)
     */
    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.failedLoginAttempts = 0, u.accountLockedUntil = NULL WHERE u.email = :email")
    int resetLockoutFields(@Param("email") String email);
    
    /**
     * Atomically set account lockout with lockout time
     * @param email user email
     * @param lockoutUntil lockout expiration time
     * @return number of rows updated (should be 1 if user exists)
     */
    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.accountLockedUntil = :lockoutUntil WHERE u.email = :email")
    int setAccountLockout(@Param("email") String email, @Param("lockoutUntil") LocalDateTime lockoutUntil);
}
