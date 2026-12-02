package com.lifelink.repository;

import com.lifelink.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmail(String email);
    boolean existsByPhone(String phone);
    Optional<User> findByPhone(String phone);

    /** Gmail ignores dots and +tags, so compare the canonical local part (john.doe+x == johndoe). */
    @Query(value = "SELECT COUNT(*) FROM users WHERE LOWER(SUBSTRING_INDEX(email, '@', -1)) = 'gmail.com' "
            + "AND REPLACE(SUBSTRING_INDEX(SUBSTRING_INDEX(LOWER(email), '@', 1), '+', 1), '.', '') = :local",
            nativeQuery = true)
    long countCanonicalGmail(@Param("local") String local);
}