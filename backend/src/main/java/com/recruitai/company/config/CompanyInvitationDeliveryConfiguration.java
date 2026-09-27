package com.recruitai.company.config;

import com.recruitai.company.service.CompanyInvitationDelivery;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class CompanyInvitationDeliveryConfiguration {
    @Bean
    @ConditionalOnMissingBean(CompanyInvitationDelivery.class)
    CompanyInvitationDelivery developmentInvitationSink() {
        return (invitationId, email, rawToken, expiresAt) -> {
            // Development placeholder: deliberately does not log or expose the token.
        };
    }
}
