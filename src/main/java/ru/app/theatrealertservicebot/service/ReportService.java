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

        message.append("🎭 Результаты проверки афиш\n\n");

        for (TheatreChanges changes : scanResult.getChanges()) {
            if (!changes.hasChanges()) {
                continue;
            }

            message.append(changes.getTheatre().getDisplayName())
                    .append("\n");

            appendNames(
                    message,
                    "Новые постановки:",
                    changes.getNewProductions()
            );

            appendNames(
                    message,
                    "Новые даты:",
                    changes.getNewDates().stream()
                            .map(Performance::getTitle)
                            .collect(Collectors.toSet())
            );

            appendNames(
                    message,
                    "Премьеры:",
                    changes.getNewPremieres()
            );

            message.append("\n");
        }

        return message.toString().trim();
    }

    public String createTheatreDetails(TheatreChanges changes) {
        StringBuilder message = new StringBuilder();

        message.append("🎭 ")
                .append(changes.getTheatre().getDisplayName())
                .append("\n\n");

        Map<String, List<Performance>> grouped =
                groupByCategory(changes.getCurrentPerformances());

        for (String category : CATEGORY_ORDER) {
            List<Performance> performances = grouped.get(category);

            if (performances == null || performances.isEmpty()) {
                continue;
            }

            message.append(">> ")
                    .append(category)
                    .append("\n");

            for (Performance performance : performances) {
                appendPerformance(message, performance);
            }

            message.append("\n");
        }

        return message.toString().trim();
    }

    private Map<String, List<Performance>> groupByCategory(
            List<Performance> performances
    ) {
        Map<String, List<Performance>> result = new LinkedHashMap<>();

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
        message.append(performance.getTitle())
                .append("\n");

        message.append(performance.getDateTime())
                .append("\n");

        message.append("Места: ")
                .append(valueOrUnknown(performance.getSeats()))
                .append("\n");

        message.append("Цена: ")
                .append(formatPrice(performance))
                .append("\n");

        if (performance.getUrl() != null
                && !performance.getUrl().isBlank()) {
            message.append(performance.getUrl())
                    .append("\n");
        }

        message.append("\n");
    }

    private String formatPrice(Performance performance) {
        String min = valueOrUnknown(performance.getMinPrice());
        String max = valueOrUnknown(performance.getMaxPrice());

        if ("нет данных".equals(min) && "нет данных".equals(max)) {
            return "нет данных";
        }

        if (min.equals(max)) {
            return min;
        }

        return "от " + min + " до " + max;
    }

    private String valueOrUnknown(String value) {
        return value == null || value.isBlank()
                ? "нет данных"
                : value;
    }

    private void appendNames(
            StringBuilder message,
            String heading,
            Set<String> values
    ) {
        message.append(heading)
                .append("\n");

        if (values == null || values.isEmpty()) {
            message.append("— нет\n");
            return;
        }

        values.stream()
                .sorted()
                .forEach(value ->
                        message.append("• ")
                                .append(value)
                                .append("\n")
                );
    }
}