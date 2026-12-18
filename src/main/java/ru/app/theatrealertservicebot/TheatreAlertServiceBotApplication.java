package ru.app.theatrealertservicebot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TheatreAlertServiceBotApplication {

    public static void main(String[] args) {
        SpringApplication.run(
                TheatreAlertServiceBotApplication.class,
                args);
    }

}
