package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /** email 一律以正規化（trim + lowercase）後的值查詢。 */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
