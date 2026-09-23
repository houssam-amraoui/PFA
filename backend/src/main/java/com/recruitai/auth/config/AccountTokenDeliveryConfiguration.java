package com.recruitai.auth.config;

import com.recruitai.auth.service.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods=false)
public class AccountTokenDeliveryConfiguration {
    @Bean @ConditionalOnMissingBean(AccountTokenDelivery.class)
    AccountTokenDelivery developmentAccountTokenSink(){return new DevelopmentAccountTokenSink();}
}
