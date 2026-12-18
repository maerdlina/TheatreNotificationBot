package ru.app.theatrealertservicebot.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public abstract class AbstractTheatreParser implements TheatreParser {

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(?<!\\d)([0-3]?\\d)[.\\-/]([01]?\\d)[.\\-/](20\\d{2})(?!\\d)"
    );

    private static final Pattern TIME_PATTERN = Pattern.compile(
            "(?<!\\d)([01]?\\d|2[0-3]):([0-5]\\d)(?!\\d)"
    );

    private static final Pattern PRICE_PATTERN = Pattern.compile(
            "(?i)(?:от\\s*)?(\\d[\\d\\s]*)\\s*(?:₽|руб\\.?)(?:\\s*[-–—]\\s*(\\d[\\d\\s]*)\\s*(?:₽|руб\\.?))?"
    );

    private static final Pattern SEATS_PATTERN = Pattern.compile(
            "(?i)(\\d+)\\s*(?:мест|билет|свободн)"
    );

    private static final Pattern PREMIERE_PATTERN = Pattern.compile(
            "(?i)премьер"
    );

    private static final List<String> CARD_SELECTORS = List.of(
            "[itemtype*=Event]",
            "article",
            "[class*=event]",
            "[class*=performance]",
            "[class*=afisha]",
            "[class*=playbill]",
            "[class*=spectacle]"
    );

    protected abstract String getPageUrl();

    protected Document loadPage() throws IOException {
        Connection connection = Jsoup.connect(getPageUrl())
                .userAgent(
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                                "Chrome/131.0.0.0 Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8")
                .timeout(25_000)
                .followRedirects(true);

        return connection.get();
    }

    @Override
    public List<Performance> parse() {
        try {
            Document document = loadPage();

            Map<String, Performance> performances = new LinkedHashMap<>();

            parseJsonLd(document, performances);
            parseHtmlCards(document, performances);

            List<Performance> result = new ArrayList<>(performances.values());

            log.info(
                    "{}: найдено спектаклей: {}",
                    getTheatre().getDisplayName(),
                    result.size()
            );

            return result;

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось загрузить афишу: " + getTheatre().getDisplayName(),
                    exception
            );
        }
    }

    private void parseJsonLd(
            Document document,
            Map<String, Performance> result
    ) {
        Elements scripts = document.select(
                "script[type=application/ld+json]"
        );

        for (Element script : scripts) {
            String json = script.data();

            if (json == null || json.isBlank()) {
                json = script.html();
            }

            if (json == null || json.isBlank()) {
                continue;
            }

            try {
                parseJsonLdText(json, result);
            } catch (Exception exception) {
                log.debug("Не удалось разобрать JSON-LD: {}", exception.getMessage());
            }
        }
    }

    private void parseJsonLdText(
            String json,
            Map<String, Performance> result
    ) {
        String normalized = json.replace("\\/", "/");

        Pattern eventPattern = Pattern.compile(
                "\\{[^{}]*\"@type\"\\s*:\\s*\"Event\"[^{}]*}",
                Pattern.CASE_INSENSITIVE
        );

        Matcher matcher = eventPattern.matcher(normalized);

        while (matcher.find()) {
            String block = matcher.group();

            String title = extractJsonValue(block, "name");
            String startDate = extractJsonValue(block, "startDate");
            String url = extractJsonValue(block, "url");

            if (title == null || startDate == null) {
                continue;
            }

            String dateTime = normalizeIsoDate(startDate);

            if (dateTime == null) {
                continue;
            }

            Performance performance = Performance.builder()
                    .title(title)
                    .category(detectCategory(title))
                    .dateTime(dateTime)
                    .seats("нет данных")
                    .minPrice("нет данных")
                    .maxPrice("нет данных")
                    .url(resolveUrl(url))
                    .premiere(false)
                    .build();

            result.put(performance.getPerformanceKey(), performance);
        }
    }

    private String extractJsonValue(String json, String key) {
        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]+)\""
        );

        Matcher matcher = pattern.matcher(json);

        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }

    private String normalizeIsoDate(String value) {
        try {
            LocalDateTime dateTime = LocalDateTime.parse(
                    value,
                    DateTimeFormatter.ISO_DATE_TIME
            );

            return dateTime.format(
                    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            );

        } catch (DateTimeParseException ignored) {
            try {
                LocalDate date = LocalDate.parse(
                        value.substring(0, 10),
                        DateTimeFormatter.ISO_DATE
                );

                return date.format(
                        DateTimeFormatter.ofPattern("dd.MM.yyyy")
                );

            } catch (Exception exception) {
                return null;
            }
        }
    }

    private void parseHtmlCards(
            Document document,
            Map<String, Performance> result
    ) {
        for (String selector : CARD_SELECTORS) {
            Elements cards = document.select(selector);

            for (Element card : cards) {
                parseCard(card, result);
            }
        }

        if (result.isEmpty()) {
            parseLinksAsFallback(document, result);
        }
    }

    private void parseCard(
            Element card,
            Map<String, Performance> result
    ) {
        String text = card.text();

        if (text == null || text.isBlank()) {
            return;
        }

        Element titleElement = card.selectFirst(
                "h1, h2, h3, h4, [itemprop=name], a[title]"
        );

        if (titleElement == null) {
            titleElement = card.selectFirst("a[href]");
        }

        if (titleElement == null) {
            return;
        }

        String title = titleElement.hasAttr("title")
                ? titleElement.attr("title")
                : titleElement.text();

        title = cleanTitle(title);

        if (!isValidTitle(title)) {
            return;
        }

        String url = titleElement.hasAttr("href")
                ? titleElement.absUrl("href")
                : card.select("a[href]").stream()
                .findFirst()
                .map(element -> element.absUrl("href"))
                .orElse("");

        List<String> dates = extractDates(text);

        if (dates.isEmpty()) {
            return;
        }

        String category = detectCategory(title + " " + text);
        String seats = extractSeats(text);
        String[] prices = extractPrices(text);
        boolean premiere = PREMIERE_PATTERN.matcher(text).find();

        for (String date : dates) {
            Performance performance = Performance.builder()
                    .title(title)
                    .category(category)
                    .dateTime(date)
                    .seats(seats)
                    .minPrice(prices[0])
                    .maxPrice(prices[1])
                    .url(resolveUrl(url))
                    .premiere(premiere)
                    .build();

            result.putIfAbsent(
                    performance.getPerformanceKey(),
                    performance
            );
        }
    }

    private void parseLinksAsFallback(
            Document document,
            Map<String, Performance> result
    ) {
        for (Element link : document.select("a[href]")) {
            String title = cleanTitle(link.text());

            if (!isValidTitle(title)) {
                continue;
            }

            Element parent = link.parent();

            if (parent == null) {
                continue;
            }

            String text = parent.parent() != null
                    ? parent.parent().text()
                    : parent.text();

            List<String> dates = extractDates(text);

            for (String date : dates) {
                Performance performance = Performance.builder()
                        .title(title)
                        .category(detectCategory(title + " " + text))
                        .dateTime(date)
                        .seats(extractSeats(text))
                        .minPrice(extractPrices(text)[0])
                        .maxPrice(extractPrices(text)[1])
                        .url(link.absUrl("href"))
                        .premiere(PREMIERE_PATTERN.matcher(text).find())
                        .build();

                result.putIfAbsent(
                        performance.getPerformanceKey(),
                        performance
                );
            }
        }
    }

    private List<String> extractDates(String text) {
        Map<String, String> dates = new LinkedHashMap<>();

        Matcher dateMatcher = DATE_PATTERN.matcher(text);
        Matcher timeMatcher = TIME_PATTERN.matcher(text);

        List<String> times = new ArrayList<>();

        while (timeMatcher.find()) {
            times.add(timeMatcher.group());
        }

        while (dateMatcher.find()) {
            String date = dateMatcher.group();

            try {
                LocalDate parsedDate = LocalDate.parse(
                        date.replace('/', '.').replace('-', '.'),
                        DateTimeFormatter.ofPattern("d.M.yyyy")
                );

                String normalizedDate = parsedDate.format(
                        DateTimeFormatter.ofPattern("dd.MM.yyyy")
                );

                dates.putIfAbsent(normalizedDate, normalizedDate);

            } catch (DateTimeParseException ignored) {
                // Некорректная дата пропускается.
            }
        }

        List<String> result = new ArrayList<>();

        for (String date : dates.keySet()) {
            if (times.isEmpty()) {
                result.add(date);
            } else {
                for (String time : times) {
                    result.add(date + " " + time);
                }
            }
        }

        return result;
    }

    private String extractSeats(String text) {
        Matcher matcher = SEATS_PATTERN.matcher(text);

        if (matcher.find()) {
            return matcher.group(1);
        }

        return "нет данных";
    }

    private String[] extractPrices(String text) {
        Matcher matcher = PRICE_PATTERN.matcher(text);

        if (!matcher.find()) {
            return new String[]{"нет данных", "нет данных"};
        }

        String minPrice = normalizePrice(matcher.group(1));
        String maxPrice = matcher.group(2) == null
                ? minPrice
                : normalizePrice(matcher.group(2));

        return new String[]{minPrice, maxPrice};
    }

    private String normalizePrice(String value) {
        if (value == null) {
            return "нет данных";
        }

        return value.replaceAll("\\s+", "") + " ₽";
    }

    private String detectCategory(String text) {
        String value = text.toLowerCase(Locale.ROOT);

        if (value.contains("балет")) {
            return "Балет";
        }

        if (value.contains("опера")) {
            return "Опера";
        }

        if (value.contains("оперетт")) {
            return "Оперетта";
        }

        if (value.contains("мюзикл")) {
            return "Мюзикл";
        }

        if (value.contains("концерт")) {
            return "Концерт";
        }

        if (value.contains("спектакль")
                || value.contains("комедия")
                || value.contains("драма")
                || value.contains("трагедия")) {
            return "Драматический спектакль";
        }

        return "Другое";
    }

    private String cleanTitle(String title) {
        if (title == null) {
            return "";
        }

        return title
                .replaceAll("\\s+", " ")
                .replaceAll("(?i)купить билет", "")
                .replaceAll("(?i)подробнее", "")
                .trim();
    }

    private boolean isValidTitle(String title) {
        if (title == null || title.length() < 3) {
            return false;
        }

        String normalized = title.toLowerCase(Locale.ROOT);

        return !normalized.contains("афиша")
                && !normalized.contains("расписание")
                && !normalized.contains("купить билет")
                && !normalized.contains("все спектакли")
                && !normalized.contains("подробнее");
    }

    private String resolveUrl(String url) {
        if (url == null || url.isBlank()) {
            return getPageUrl();
        }

        if (url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }

        return getPageUrl() + (url.startsWith("/") ? "" : "/") + url;
    }
}