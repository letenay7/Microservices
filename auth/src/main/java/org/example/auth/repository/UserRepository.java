package org.example.auth.repository;

import jakarta.persistence.LockModeType;
import org.example.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u ORDER BY u.id")
    List<User> findAllForUpdate();

    @Query("""
        SELECT u FROM User
            u WHERE u.username = :username
            OR u.email = :username
        """ )
    Optional<User> findByUsernameOrEmail(@Param("username") String username);
}
