package com.adityansh.tradenest.market;

import com.adityansh.tradenest.common.security.CommonSecurityConfig;
import com.adityansh.tradenest.common.web.CommonWebConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@Import({CommonWebConfig.class, CommonSecurityConfig.class})
public class MarketApplication {
    public static void main(String[] args) {
        SpringApplication.run(MarketApplication.class, args);
    }
}
