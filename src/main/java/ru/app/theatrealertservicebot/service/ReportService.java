
package ru.app.theatrealertservicebot.service;

import org.springframework.stereotype.Service;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.ScanResult;
import ru.app.theatrealertservicebot.models.TheatreChanges;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private static final String SEPARATOR = "━━━━━━━━━━━━━━━━━━";

    private static final List<String> CATEGORY_ORDER = List.of(
            "Опера",
            "Балет",
            "Оперетта",
            "Мюзикл",
            "Драматический спектакль",
            "Концерт",
            "Другое"
    );

    public String createSummary(ScanResult scanResult) {
        StringBuilder message = new StringBuilder();

        message.append("🎭 РЕЗУЛЬТАТЫ ПРОВЕРКИ АФИШ\n\n");

        for (TheatreChanges changes : scanResult.getChanges()) {
            if (!changes.hasChanges()) {
                continue;
            }

            message.append("🏛 ")
                    .append(changes.getTheatre().getDisplayName())
                    .append("\n\n");

            appendNames(
                    message,
                    "🆕 НОВЫЕ ПОСТАНОВКИ",
                    changes.getNewProductions()
            );

            appendNames(
                    message,
                    "📅 НОВЫЕ ДАТЫ",
                    changes.getNewDates().stream()
                            .map(Performance::getTitle)
                            .collect(Collectors.toSet())
            );

            appendNames(
                    message,
                    "✨ ПРЕМЬЕРЫ",
                    changes.getNewPremieres()
            );

            message.append(SEPARATOR).append("\n\n");
        }

        return message.toString().trim();
    }

    public String createTheatreDetails(TheatreChanges changes) {
        StringBuilder message = new StringBuilder();

        message.append("🎭 ")
                .append(changes.getTheatre().getDisplayName())
                .append("\n")
                .append(SEPARATOR)
                .append("\n\n");

        Map<String, List<Performance>> grouped =
                groupByCategory(changes.getCurrentPerformances());

        for (String category : CATEGORY_ORDER) {
            List<Performance> performances = grouped.get(category);

            if (performances == null || performances.isEmpty()) {
                continue;
            }

            message.append("◆ ")
                    .append(category.toUpperCase())
                    .append("\n\n");

            for (Performance performance : performances) {
                appendPerformance(message, performance);
            }
        }

        return message.toString().trim();
    }

    private Map<String, List<Performance>> groupByCategory(
            List<Performance> performances
    ) {
        Map<String, List<Performance>> result = new LinkedHashMap<>();

        if (performances == null) {
            return result;
        }

        performances.stream()
                .sorted(Comparator.comparing(
                        Performance::getDateTime,
                        Comparator.nullsLast(String::compareTo)
                ))
                .forEach(performance -> {
                    String category = performance.getCategory();

                    if (category == null || category.isBlank()) {
                        category = "Другое";
                    }

                    result.computeIfAbsent(
                            category,
                            key -> new ArrayList<>()
                    ).add(performance);
                });

        return result;
    }

    private void appendPerformance(
            StringBuilder message,
            Performance performance
    ) {
        message.append("🎭 ")
                .append(performance.getTitle())
                .append("\n");

        if (performance.getDateTime() != null
                && !performance.getDateTime().isBlank()) {
            message.append("   📅 ")
                    .append(performance.getDateTime())
                    .append("\n");
        }

        if (performance.getUrl() != null
                && !performance.getUrl().isBlank()) {
            message.append("   🔗 ")
                    .append(performance.getUrl())
                    .append("\n");
        }

        message.append("\n");
    }

    private void appendNames(
            StringBuilder message,
            String heading,
            Set<String> values
    ) {
        message.append(heading).append("\n");

        if (values == null || values.isEmpty()) {
            message.append("   — нет\n\n");
            return;
        }

        values.stream()
                .sorted()
                .forEach(value ->
                        message.append("   • ")
                                .append(value)
                                .append("\n")
                );

        message.append("\n");
    }
}
