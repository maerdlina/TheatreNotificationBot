package ru.app.theatrealertservicebot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String snapshotPath = "storage/snapshot.json";
}