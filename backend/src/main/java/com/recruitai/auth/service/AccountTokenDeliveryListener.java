package com.recruitai.auth.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;
import org.slf4j.*;

@Component
class AccountTokenDeliveryListener {
    private static final Logger LOG=LoggerFactory.getLogger(AccountTokenDeliveryListener.class);
    private final AccountTokenDelivery delivery;
    AccountTokenDeliveryListener(AccountTokenDelivery delivery){this.delivery=delivery;}
    @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
    void deliver(AccountTokenIssued event){
        try{delivery.deliver(event.userId(),event.email(),event.purpose(),event.token());}
        catch(RuntimeException failure){LOG.error("Account-token delivery failed: {}",failure.getClass().getSimpleName());}
    }
}
