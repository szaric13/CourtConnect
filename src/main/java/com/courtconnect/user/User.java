package com.courtconnect.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    private Position position;
    private Integer heightCm;

    // Statistics are written only by PlayerStatsService. Hibernate must not update them,
    // or saving a profile could overwrite newer values.
    @Column(nullable = false, updatable = false)
    private Double rating = 0.0;
    @Column(nullable = false, updatable = false)
    private Integer gamesPlayed = 0;
    @Column(nullable = false, updatable = false)
    private Integer wins = 0;
    @Column(nullable = false, updatable = false)
    private Integer draws = 0;
    @Column(nullable = false, updatable = false)
    private Integer losses = 0;
    @Column(nullable = false, updatable = false)
    private Integer totalPoints = 0;

    // UserDetails metode
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}