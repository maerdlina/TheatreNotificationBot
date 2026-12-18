
package ru.app.theatrealertservicebot.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public abstract class AbstractTheatreParser implements TheatreParser {

    private static final int MAX_EVENTS_PER_THEATRE = 200;

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "\\b(?:[0-3]?\\d[./-][01]?\\d(?:[./-](?:20)?\\d{2})?"
                    + "|[0-3]?\\d\\s+(?:января|янв\\.?|февраля|фев\\.?|марта|мар\\.?|"
                    + "апреля|апр\\.?|мая|июня|июн\\.?|июля|июл\\.?|августа|авг\\.?|"
                    + "сентября|сен\\.?|октября|окт\\.?|ноября|ноя\\.?|декабря|дек\\.?)"
                    + "(?:\\s+20\\d{2})?(?:\\s*,?\\s*\\d{1,2}:\\d{2})?)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern PREMIERE_PATTERN =
            Pattern.compile("\\bпремьера\\b",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final List<String> IGNORE_WORDS = List.of(
            "купить билет",
            "подробнее",
            "афиша",
            "репертуар",
            "все спектакли",
            "узнать больше",
            "подписаться"
    );

    private static final List<String> EVENT_WORDS = List.of(
            "балет",
            "опера",
            "спектакль",
            "мюзикл",
            "оперетта",
            "постановка",
            "драма",
            "комедия",
            "трагедия"
    );

    private static final List<String> IGNORE_URL_PARTS = List.of(
            "ticket",
            "buy",
            "login",
            "search",
            "calendar",
            "javascript:"
    );

    protected abstract String getPageUrl();

    @Override
    public List<Performance> parse() {
        String pageUrl = getPageUrl();

        try {
            Document document = Jsoup.connect(pageUrl)
                    .userAgent(
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                                    + "AppleWebKit/537.36 (KHTML, like Gecko) "
                                    + "Chrome/131.0.0.0 Safari/537.36"
                    )
                    .header(
                            "Accept",
                            "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                    )
                    .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
                    .timeout(25_000)
                    .followRedirects(true)
                    .get();

            List<Performance> performances =
                    parseDocument(document, pageUrl);

            if (performances.isEmpty()) {
                throw new IllegalStateException(
                        "Парсер не нашёл спектаклей: "
                                + getTheatre().getDisplayName()
                );
            }

            return performances;

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Не удалось загрузить афишу: "
                            + getTheatre().getDisplayName()
                            + ". URL: " + pageUrl,
                    e
            );
        }
    }

    private List<Performance> parseDocument(
            Document document,
            String baseUrl
    ) {
        Map<String, Performance> found = new LinkedHashMap<>();

        Elements anchors = document.select("a[href]");

        for (Element anchor : anchors) {
            String href = resolveUrl(baseUrl, anchor.attr("href"));
            String title = cleanText(anchor.text());

            if (href == null || !isValidTitle(title)) {
                continue;
            }

            if (!isSameSite(baseUrl, href)) {
                continue;
            }

            if (containsAny(
                    href.toLowerCase(Locale.ROOT),
                    IGNORE_URL_PARTS
            )) {
                continue;
            }

            Element container = findContainer(anchor);
            String cardText = cleanText(container.text());

            String context = (title + " " + cardText)
                    .toLowerCase(Locale.ROOT);

            if (!looksLikeEvent(cardText, context, href)) {
                continue;
            }

            String candidateTitle = extractTitle(container, title);

            if (!isValidTitle(candidateTitle)) {
                continue;
            }

            List<String> dates = extractDates(cardText);
            String dateTime = dates.isEmpty() ? "" : dates.get(0);

            boolean premiere =
                    PREMIERE_PATTERN.matcher(cardText).find();

            String eventId = createStableId(
                    getTheatre().name(),
                    candidateTitle,
                    href
            );

            Performance performance = Performance.builder()
                    .title(candidateTitle)
                    .category(detectCategory(context))
                    .dateTime(dateTime)
                    .seats(null)
                    .minPrice(null)
                    .maxPrice(null)
                    .url(href)
                    .premiere(premiere)
                    .build();

            found.putIfAbsent(eventId, performance);

            if (found.size() >= MAX_EVENTS_PER_THEATRE) {
                break;
            }
        }

        return new ArrayList<>(found.values());
    }

    private Element findContainer(Element anchor) {
        Element container = anchor;

        for (int i = 0; i < 4; i++) {
            Element parent = container.parent();

            if (parent == null) {
                break;
            }

            container = parent;

            String text = cleanText(container.text());

            if (text.length() >= 25 && text.length() <= 1200) {
                break;
            }
        }

        return container;
    }

    private String extractTitle(
            Element container,
            String fallbackTitle
    ) {
        Element heading = container.selectFirst("h1, h2, h3, h4");

        if (heading == null) {
            return fallbackTitle;
        }

        String headingText = cleanText(heading.text());

        if (!isValidTitle(headingText)) {
            return fallbackTitle;
        }

        return headingText;
    }

    private boolean looksLikeEvent(
            String cardText,
            String context,
            String href
    ) {
        boolean hasDate = DATE_PATTERN.matcher(cardText).find();
        boolean hasPremiere =
                PREMIERE_PATTERN.matcher(cardText).find();
        boolean hasEventWord = containsAny(context, EVENT_WORDS);

        String lowerHref = href.toLowerCase(Locale.ROOT);

        boolean hasEventUrlWord = containsAny(
                lowerHref,
                List.of(
                        "performance",
                        "spectacle",
                        "event",
                        "repertoire",
                        "show"
                )
        );

        return hasDate || hasPremiere || hasEventWord || hasEventUrlWord;
    }

    private List<String> extractDates(String text) {
        List<String> dates = new ArrayList<>();
        Matcher matcher = DATE_PATTERN.matcher(text);

        while (matcher.find()) {
            String date = cleanText(matcher.group());

            if (!date.isBlank() && !dates.contains(date)) {
                dates.add(date);
            }
        }

        return dates;
    }

    private String detectCategory(String text) {
        String lower = text.toLowerCase(Locale.ROOT);

        if (lower.contains("балет")) {
            return "Балет";
        }

        if (lower.contains("опера")) {
            return "Опера";
        }

        if (lower.contains("оперетта")) {
            return "Оперетта";
        }

        if (lower.contains("мюзикл")) {
            return "Мюзикл";
        }

        if (lower.contains("комедия")) {
            return "Комедия";
        }

        if (lower.contains("драма")) {
            return "Драма";
        }

        if (lower.contains("трагедия")) {
            return "Трагедия";
        }

        if (lower.contains("спектакль")
                || lower.contains("постановка")) {
            return "Спектакль";
        }

        return null;
    }

    private boolean isValidTitle(String title) {
        if (title == null || title.length() < 3 || title.length() > 160) {
            return false;
        }

        String lower = title.toLowerCase(Locale.ROOT);

        return !containsAny(lower, IGNORE_WORDS);
    }

    private boolean isSameSite(
            String baseUrl,
            String candidateUrl
    ) {
        try {
            String baseHost = new URI(baseUrl).getHost();
            String candidateHost = new URI(candidateUrl).getHost();

            if (baseHost == null || candidateHost == null) {
                return false;
            }

            return normalizeHost(baseHost)
                    .equals(normalizeHost(candidateHost));

        } catch (URISyntaxException | IllegalArgumentException e) {
            return false;
        }
    }

    private String normalizeHost(String host) {
        return host.toLowerCase(Locale.ROOT)
                .replaceFirst("^www\\.", "");
    }

    private String resolveUrl(String baseUrl, String href) {
        if (href == null || href.isBlank()) {
            return null;
        }

        String normalizedHref = href.trim();

        try {
            URI reference = new URI(normalizedHref);

            // Пропускаем ссылки с неподдерживаемыми схемами:
            // tel:, mailto:, javascript:, data: и т.д.
            if (reference.isAbsolute()) {
                String scheme = reference.getScheme();

                if (!"http".equalsIgnoreCase(scheme)
                        && !"https".equalsIgnoreCase(scheme)) {
                    return null;
                }
            }

            URI base = new URI(baseUrl);
            URI resolved = base.resolve(reference);

            String resultScheme = resolved.getScheme();

            if (!"http".equalsIgnoreCase(resultScheme)
                    && !"https".equalsIgnoreCase(resultScheme)) {
                return null;
            }

            return resolved.toString();

        } catch (URISyntaxException | IllegalArgumentException e) {
            return null;
        }
    }

    private boolean containsAny(String text, List<String> words) {
        if (text == null) {
            return false;
        }

        return words.stream().anyMatch(text::contains);
    }

    private String cleanText(String value) {
        if (value == null) {
            return "";
        }

        return value.replaceAll("\\s+", " ")
                .replaceAll("^[\\s•|—–-]+|[\\s•|—–-]+$", "")
                .trim();
    }

    private String createStableId(
            String theatreKey,
            String title,
            String url
    ) {
        String normalizedUrl = url.split("\\?", 2)[0];

        String raw = theatreKey
                + "|"
                + cleanText(title).toLowerCase(Locale.ROOT)
                + "|"
                + normalizedUrl;

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(
                    raw.getBytes(StandardCharsets.UTF_8)
            );

            StringBuilder result = new StringBuilder();

            for (int i = 0; i < 10; i++) {
                result.append(String.format("%02x", hash[i]));
            }

            return result.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "SHA-256 недоступен",
                    e
            );
        }
    }
}
