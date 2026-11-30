package com.adityansh.tradenest.auth;

import com.adityansh.tradenest.common.security.CommonSecurityConfig;
import com.adityansh.tradenest.common.web.CommonWebConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({CommonWebConfig.class, CommonSecurityConfig.class})
public class AuthApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
