
package ru.app.theatrealertservicebot.service;

import org.springframework.stereotype.Service;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.ScanResult;
import ru.app.theatrealertservicebot.models.TheatreChanges;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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

    private static final Set<String> IGNORED_TITLES = Set.of(
            "ближайшие спектакли",
            "состав",
            "афиша",
            "репертуар",
            "мюзиклы-проекты",
            "репертуарные спектакли",
            "изменения в составах"
    );

    public String createSummary(ScanResult scanResult) {
        StringBuilder message = new StringBuilder();

        message.append("🎭 РЕЗУЛЬТАТЫ ПРОВЕРКИ АФИШ\n");
        message.append("━━━━━━━━━━━━━━━━━━━━\n\n");

        boolean hasChanges = false;

        for (TheatreChanges changes : scanResult.getChanges()) {
            if (!changes.hasChanges()) {
                continue;
            }

            hasChanges = true;

            message.append("🏛 ")
                    .append(changes.getTheatre().getDisplayName())
                    .append("\n\n");

            appendNames(
                    message,
                    "🆕 Новые постановки",
                    changes.getNewProductions()
            );

            appendNewDates(message, changes.getNewDates());

            appendNames(
                    message,
                    "✨ Премьеры",
                    changes.getNewPremieres()
            );

            message.append("━━━━━━━━━━━━━━━━━━━━\n\n");
        }

        if (!hasChanges) {
            message.append("Новых спектаклей, дат и премьер не обнаружено.");
        }

        return message.toString().trim();
    }

    public String createTheatreDetails(TheatreChanges changes) {
        StringBuilder message = new StringBuilder();

        message.append("🎭 ")
                .append(changes.getTheatre().getDisplayName())
                .append("\n");

        message.append("━━━━━━━━━━━━━━━━━━━━\n\n");

        List<Performance> performances = changes.getCurrentPerformances()
                .stream()
                .filter(this::isDisplayable)
                .sorted(Comparator
                        .comparing(
                                Performance::getDateTime,
                                Comparator.nullsLast(String::compareTo)
                        )
                        .thenComparing(
                                Performance::getTitle,
                                Comparator.nullsLast(String::compareTo)
                        ))
                .collect(Collectors.toMap(
                        this::createDisplayKey,
                        performance -> performance,
                        (first, second) -> first,
                        LinkedHashMap::new
                ))
                .values()
                .stream()
                .toList();

        Map<String, List<Performance>> grouped =
                groupByCategory(performances);

        boolean hasPerformances = false;

        for (String category : CATEGORY_ORDER) {
            List<Performance> categoryPerformances = grouped.get(category);

            if (categoryPerformances == null || categoryPerformances.isEmpty()) {
                continue;
            }

            hasPerformances = true;

            message.append("▸ ")
                    .append(category.toUpperCase(Locale.ROOT))
                    .append("\n\n");

            for (Performance performance : categoryPerformances) {
                appendPerformance(message, performance);
            }
        }

        if (!hasPerformances) {
            message.append("Не удалось найти спектакли.");
        }

        return message.toString().trim();
    }

    private Map<String, List<Performance>> groupByCategory(
            List<Performance> performances
    ) {
        Map<String, List<Performance>> result = new LinkedHashMap<>();

        for (Performance performance : performances) {
            String category = normalizeCategory(performance.getCategory());

            result.computeIfAbsent(
                    category,
                    key -> new ArrayList<>()
            ).add(performance);
        }

        return result;
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "Другое";
        }

        String value = category.trim();

        if (value.equalsIgnoreCase("Драма")
                || value.equalsIgnoreCase("Комедия")
                || value.equalsIgnoreCase("Трагедия")
                || value.equalsIgnoreCase("Спектакль")) {
            return "Драматический спектакль";
        }

        for (String known : CATEGORY_ORDER) {
            if (known.equalsIgnoreCase(value)) {
                return known;
            }
        }

        return "Другое";
    }

    private void appendPerformance(
            StringBuilder message,
            Performance performance
    ) {
        message.append("🎟 ")
                .append(performance.getTitle())
                .append("\n");

        if (performance.getDateTime() != null
                && !performance.getDateTime().isBlank()) {
            message.append("📅 ")
                    .append(performance.getDateTime())
                    .append("\n");
        }

        message.append("💰 Цена: ")
                .append(formatPrice(performance))
                .append("\n");

        message.append("💺 Билеты: ")
                .append(formatSeats(performance))
                .append("\n");

        if (performance.getUrl() != null
                && !performance.getUrl().isBlank()) {
            message.append("🔗 ")
                    .append(performance.getUrl())
                    .append("\n");
        }

        message.append("\n");
    }

    private void appendNewDates(
            StringBuilder message,
            List<Performance> performances
    ) {
        message.append("📅 Новые даты\n");

        if (performances == null || performances.isEmpty()) {
            message.append("— нет\n\n");
            return;
        }

        performances.stream()
                .filter(this::isDisplayable)
                .sorted(Comparator.comparing(
                        Performance::getDateTime,
                        Comparator.nullsLast(String::compareTo)
                ))
                .forEach(performance -> {
                    message.append("• ");

                    if (performance.getDateTime() != null) {
                        message.append(performance.getDateTime())
                                .append(" — ");
                    }

                    message.append(performance.getTitle())
                            .append("\n");
                });

        message.append("\n");
    }

    private void appendNames(
            StringBuilder message,
            String heading,
            Set<String> values
    ) {
        message.append(heading)
                .append("\n");

        if (values == null || values.isEmpty()) {
            message.append("— нет\n\n");
            return;
        }

        values.stream()
                .filter(this::isValidTitle)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(value ->
                        message.append("• ")
                                .append(value)
                                .append("\n")
                );

        message.append("\n");
    }

    private String formatPrice(Performance performance) {
        String min = performance.getMinPrice();
        String max = performance.getMaxPrice();

        if (isUnknown(min) && isUnknown(max)) {
            return "уточнить на сайте театра";
        }

        if (isUnknown(min)) {
            return max;
        }

        if (isUnknown(max)) {
            return min;
        }

        if (min.equals(max)) {
            return min;
        }

        return "от " + min + " до " + max;
    }

    private String formatSeats(Performance performance) {
        if (performance.getSeats() == null
                || performance.getSeats().isBlank()) {
            return "уточнить на сайте театра";
        }

        return performance.getSeats();
    }

    private boolean isUnknown(String value) {
        return value == null
                || value.isBlank()
                || value.equalsIgnoreCase("нет данных");
    }

    private boolean isDisplayable(Performance performance) {
        if (performance == null || !isValidTitle(performance.getTitle())) {
            return false;
        }

        String url = performance.getUrl();

        if (url != null) {
            String lowerUrl = url.toLowerCase(Locale.ROOT);

            if (lowerUrl.contains("/staff")
                    || lowerUrl.contains("theater_managment/staff")) {
                return false;
            }
        }

        return true;
    }

    private boolean isValidTitle(String title) {
        if (title == null || title.isBlank()) {
            return false;
        }

        String normalized = title.trim().toLowerCase(Locale.ROOT);

        return !IGNORED_TITLES.contains(normalized)
                && normalized.length() >= 3;
    }

    private String createDisplayKey(Performance performance) {
        return normalizeKey(performance.getTitle())
                + "|"
                + normalizeKey(performance.getDateTime());
    }

    private String normalizeKey(String value) {
        return value == null
                ? ""
                : value.trim().toLowerCase(Locale.ROOT);
    }
}
