package org.example.wearthercheckdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WeartherCheckDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(WeartherCheckDemoApplication.class, args);
    }

}
