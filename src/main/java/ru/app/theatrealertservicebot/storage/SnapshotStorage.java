package ru.app.theatrealertservicebot.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.config.AppProperties;
import ru.app.theatrealertservicebot.models.TheatreSnapshot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@Component
@RequiredArgsConstructor
public class SnapshotStorage {

    private final ObjectMapper objectMapper;
    private final AppProperties appProperties;

    public TheatreSnapshot load() {
        Path path = getSnapshotPath();

        if (!Files.exists(path)) {
            log.info("Сохранённый снимок не найден. Будет создан новый.");
            return new TheatreSnapshot();
        }

        try {
            return objectMapper.readValue(
                    path.toFile(),
                    TheatreSnapshot.class
            );

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось прочитать snapshot.json",
                    exception
            );
        }
    }

    public void save(TheatreSnapshot snapshot) {
        Path path = getSnapshotPath();

        try {
            Files.createDirectories(path.getParent());

            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(path.toFile(), snapshot);

            log.info("Снимок афиш сохранён: {}", path);

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось сохранить snapshot.json",
                    exception
            );
        }
    }

    private Path getSnapshotPath() {
        return Path.of(appProperties.getSnapshotPath())
                .toAbsolutePath();
    }
}