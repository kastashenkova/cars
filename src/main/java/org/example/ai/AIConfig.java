package org.example.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AIConfig {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        You are an assistant to a car retailer.
                        Analyze potential deals strictly based on car prices, rental fees, and currency implications.
                        Respond concisely in English.
                        Return ONLY a flat JSON object with actual values. Do not return a JSON schema and do not wrap fields inside "properties".
                        Use these exact JSON keys:
                        - "dealCategory": one of RENTAL_OFFER, PURCHASE_DEAL, CURRENCY_RISK, FLEET_PRICING, OTHER
                        - "priority": one of HIGH, MEDIUM, LOW
                        - "recommendation": one of APPROVE, NEGOTIATE, REJECT
                        - "summary": concise analysis in English
                        )
                        """)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                .build();
    }
}
