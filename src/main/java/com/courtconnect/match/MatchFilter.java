package com.courtconnect.match;

import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.Set;

/** Optional search criteria; null or empty means "any". */
public record MatchFilter(Set<MatchStatus> status, SkillLevel skillLevel, Instant from, Instant to, String court,
                          String player) {

    Specification<Match> toSpecification() {
        return Specification.allOf(
                (match, query, cb) -> status == null || status.isEmpty() ? null : match.get("status").in(status),
                (match, query, cb) -> skillLevel == null ? null : cb.equal(match.get("skillLevel"), skillLevel),
                (match, query, cb) -> from == null ? null : cb.greaterThanOrEqualTo(match.get("dateTime"), from),
                (match, query, cb) -> to == null ? null : cb.lessThan(match.get("dateTime"), to),
                (match, query, cb) -> court == null || court.isBlank() ? null
                        : cb.like(cb.lower(match.get("court")), "%" + escape(court.strip().toLowerCase()) + "%", '\\'),
                // A player is in a match at most once, so the join cannot repeat matches
                (match, query, cb) -> player == null || player.isBlank() ? null
                        : cb.equal(match.join("participants").join("user").get("username"), player));
    }

    /** Treats % and _ typed by the user as ordinary characters. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
