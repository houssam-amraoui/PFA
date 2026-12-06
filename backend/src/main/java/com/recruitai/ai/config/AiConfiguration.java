package com.recruitai.ai.config;

import com.recruitai.ai.api.AiChatProvider;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.ai.service.SpringAiChatProvider;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AiConfiguration {
    @Bean
    AiChatProvider aiChatProvider(ChatModel chatModel, AiProviderProperties properties) {
        return new SpringAiChatProvider(chatModel,
                new AiProviderIdentity(properties.providerId(), properties.getChatModel()));
    }
}
