package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.model.Fees;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates the Rs 1,00,000 starter wallet the first time a user touches trading. */
@Service
public class AccountBootstrap {

    private final AccountRepository accounts;
    private final TransactionTemplate tx;

    public AccountBootstrap(AccountRepository accounts, PlatformTransactionManager txManager) {
        this.accounts = accounts;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void ensure(Long userId) {
        if (accounts.existsById(userId)) {
            return;
        }
        try {
            tx.executeWithoutResult(s -> accounts.saveAndFlush(new Account(userId, Fees.STARTING_CASH)));
        } catch (DataIntegrityViolationException e) {
            // created concurrently by another request: fine
        }
    }
}
