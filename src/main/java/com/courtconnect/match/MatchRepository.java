package com.courtconnect.match;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long>, JpaSpecificationExecutor<Match> {

    @Override
    @EntityGraph(attributePaths = "creator")
    Page<Match> findAll(Specification<Match> specification, Pageable pageable);

    /** Locks the row until the transaction ends, so changes to one match run one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.id = :id")
    Optional<Match> findByIdForUpdate(Long id);

    @Query("select count(m) > 0 from Match m join m.participants p where m.id = :matchId and p.user.username = :username")
    boolean isParticipant(Long matchId, String username);
}
