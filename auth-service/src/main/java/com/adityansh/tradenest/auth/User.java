package com.adityansh.tradenest.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(length = 80)
    private String name;

    @Column(name = "user_role", nullable = false, length = 20)
    private String role = "USER";

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}
