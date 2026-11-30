package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.common.client.ServiceClient;
import com.adityansh.tradenest.common.security.CommonSecurityConfig;
import com.adityansh.tradenest.common.web.CommonWebConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({CommonWebConfig.class, CommonSecurityConfig.class})
public class AnalyticsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalyticsApplication.class, args);
    }

    @Bean("tradingClient")
    ServiceClient tradingClient(@Value("${tradenest.services.trading-url}") String url,
                                @Value("${tradenest.internal.key}") String key) {
        return new ServiceClient("Trading service", url, key, 1500, 4000);
    }

    @Bean("marketClient")
    ServiceClient marketClient(@Value("${tradenest.services.market-url}") String url,
                               @Value("${tradenest.internal.key}") String key) {
        return new ServiceClient("Market service", url, key, 1500, 3000);
    }
}
