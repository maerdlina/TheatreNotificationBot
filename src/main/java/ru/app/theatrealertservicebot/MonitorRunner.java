package ru.app.theatrealertservicebot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.service.MonitorService;

@Slf4j
@Component
@RequiredArgsConstructor
public class MonitorRunner implements ApplicationRunner {

    private final MonitorService monitorService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Theatre Alert Bot запущен");

        monitorService.runScan();

        log.info("Theatre Alert Bot завершил работу");
    }
}