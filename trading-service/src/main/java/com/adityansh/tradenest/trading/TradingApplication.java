package com.adityansh.tradenest.trading;

import com.adityansh.tradenest.common.client.ServiceClient;
import com.adityansh.tradenest.common.security.CommonSecurityConfig;
import com.adityansh.tradenest.common.web.CommonWebConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@Import({CommonWebConfig.class, CommonSecurityConfig.class})
public class TradingApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradingApplication.class, args);
    }

    @Bean
    ServiceClient marketClient(@Value("${tradenest.services.market-url}") String url,
                               @Value("${tradenest.internal.key}") String key) {
        return new ServiceClient("Market service", url, key, 1500, 3000);
    }
}
