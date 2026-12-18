
package ru.app.theatrealertservicebot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.ScanResult;
import ru.app.theatrealertservicebot.models.TheatreChanges;
import ru.app.theatrealertservicebot.models.TheatreSnapshot;
import ru.app.theatrealertservicebot.models.enums.TheatreType;
import ru.app.theatrealertservicebot.parser.TheatreParser;
import ru.app.theatrealertservicebot.storage.SnapshotStorage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorService {

    private final List<TheatreParser> parsers;
    private final SnapshotStorage snapshotStorage;
    private final ComparisonService comparisonService;
    private final ReportService reportService;
    private final TelegramService telegramService;

    public void runScan() {
        log.info("Начинаем проверку театральных афиш");

        TheatreSnapshot snapshot = snapshotStorage.load();

        boolean baseline = snapshot.isEmpty();

        List<TheatreChanges> allChanges = new ArrayList<>();
        List<String> failedTheatres = new ArrayList<>();

        boolean hasSuccessfulParser = false;

        for (TheatreParser parser : parsers) {
            TheatreType theatre = parser.getTheatre();

            try {
                log.info(
                        "Проверяем афишу: {}",
                        theatre.getDisplayName()
                );

                List<Performance> performances = parser.parse();

                if (performances == null || performances.isEmpty()) {
                    throw new IllegalStateException(
                            "Парсер не нашёл спектакли. Снимок не будет обновлён."
                    );
                }

                performances.sort(
                        Comparator.comparing(
                                Performance::getDateTime,
                                Comparator.nullsLast(String::compareTo)
                        )
                );

                TheatreChanges changes = comparisonService.compare(
                        theatre,
                        performances,
                        snapshot.getState(theatre)
                );

                allChanges.add(changes);

                comparisonService.updateSnapshot(
                        snapshot,
                        theatre,
                        performances
                );

                hasSuccessfulParser = true;

                log.info(
                        "{}: успешно обработано спектаклей: {}",
                        theatre.getDisplayName(),
                        performances.size()
                );

            } catch (Exception exception) {
                failedTheatres.add(theatre.getDisplayName());

                log.error(
                        "Ошибка при обработке театра {}. Старый снимок сохранён.",
                        theatre.getDisplayName(),
                        exception
                );
            }
        }

        // Если не удалось проверить ни один театр
        if (!hasSuccessfulParser) {
            log.warn(
                    "Не удалось получить данные ни от одного театра."
            );

            telegramService.sendMessage(
                    "⚠️ Theatre Alert Bot\n\n" +
                            "Проверка афиш завершилась с ошибкой.\n" +
                            "Не удалось получить данные ни от одного театра.\n\n" +
                            "Старый снимок сохранён.\n" +
                            "Необходимо проверить доступность сайтов и работу парсеров."
            );

            return;
        }

        // Первичный сбор
        if (baseline) {
            log.info(
                    "Первичный сбор завершён. " +
                            "Существующие спектакли не отправляются как новые."
            );

            snapshotStorage.save(snapshot);

            telegramService.sendMessage(
                    "✅ Theatre Alert Bot\n\n" +
                            "Первичная проверка афиш завершена.\n" +
                            "Сохранён первоначальный снимок спектаклей.\n\n" +
                            "Существующие спектакли не отправлялись как новые." +
                            createFailureMessage(failedTheatres)
            );

            return;
        }

        ScanResult scanResult = ScanResult.builder()
                .baseline(false)
                .changes(allChanges)
                .build();

        // Если найдены изменения
        if (scanResult.hasChanges()) {
            String summary = reportService.createSummary(scanResult);

            telegramService.sendMessage(summary);

            for (TheatreChanges changes : scanResult.getChanges()) {
                if (!changes.hasChanges()) {
                    continue;
                }

                String details = reportService.createTheatreDetails(changes);

                telegramService.sendMessage(details);
            }

        } else {
            // Если изменений нет
            telegramService.sendMessage(
                    "✅ Theatre Alert Bot\n\n" +
                            "Проверка театральных афиш завершена.\n" +
                            "Новых спектаклей, дат и премьер не обнаружено." +
                            createFailureMessage(failedTheatres)
            );
        }

        snapshotStorage.save(snapshot);

        log.info("Проверка театральных афиш завершена");
    }

    private String createFailureMessage(List<String> failedTheatres) {
        if (failedTheatres.isEmpty()) {
            return "\n\nВсе театры успешно проверены.";
        }

        return "\n\n⚠️ Не удалось проверить следующие театры:\n" +
                String.join("\n", failedTheatres);
    }
}
