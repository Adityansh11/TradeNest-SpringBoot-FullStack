package com.adityansh.tradenest.trading;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Cash wallet keyed by the auth-service user id. Created lazily on first use. */
@Entity
@Table(name = "accounts")
@Getter
@Setter
public class Account {

    @Id
    private Long userId;

    private double cash;

    public Account() {
    }

    public Account(Long userId, double cash) {
        this.userId = userId;
        this.cash = cash;
    }
}
