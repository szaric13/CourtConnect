package com.courtconnect.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    List<User> findAllByUsernameIgnoreCase(String username);

    @Query("""
            select u from User u where u.gamesPlayed > 0
            order by u.rating desc, u.wins desc, u.totalPoints desc, u.id""")
    Page<User> findRanking(Pageable pageable);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);
}
