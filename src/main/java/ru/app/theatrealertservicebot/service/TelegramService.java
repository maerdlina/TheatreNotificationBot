package ru.app.theatrealertservicebot.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import ru.app.theatrealertservicebot.config.TelegramProperties;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramService {

    private static final int TELEGRAM_MESSAGE_LIMIT = 4000;

    private final RestClient restClient;
    private final TelegramProperties telegramProperties;

    public void sendMessage(String message) {
        if (message == null || message.isBlank()) {
            return;
        }

        List<String> chunks = splitMessage(
                message,
                TELEGRAM_MESSAGE_LIMIT
        );

        for (String chunk : chunks) {
            sendChunk(chunk);
        }
    }

    private void sendChunk(String message) {
        String token = telegramProperties.getBotToken();
        String chatId = telegramProperties.getChatId();

        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "Не задан TELEGRAM_BOT_TOKEN"
            );
        }

        if (chatId == null || chatId.isBlank()) {
            throw new IllegalStateException(
                    "Не задан TELEGRAM_CHAT_ID"
            );
        }

        String url = "https://api.telegram.org/bot"
                + token
                + "/sendMessage";

        JsonNode response = restClient.post()
                .uri(url)
                .body(
                        new TelegramMessageRequest(chatId, message)
                )
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.path("ok").asBoolean(false)) {
            throw new IllegalStateException(
                    "Telegram не подтвердил отправку сообщения: "
                            + response
            );
        }

        log.info("Сообщение отправлено в Telegram");
    }

    private List<String> splitMessage(
            String message,
            int maxLength
    ) {
        List<String> result = new ArrayList<>();

        StringBuilder current = new StringBuilder();

        for (String line : message.split("\n", -1)) {
            if (line.length() > maxLength) {
                if (!current.isEmpty()) {
                    result.add(current.toString());
                    current.setLength(0);
                }

                for (int i = 0; i < line.length(); i += maxLength) {
                    result.add(
                            line.substring(
                                    i,
                                    Math.min(i + maxLength, line.length())
                            )
                    );
                }

                continue;
            }

            if (current.length() + line.length() + 1 > maxLength) {
                result.add(current.toString());
                current.setLength(0);
            }

            if (!current.isEmpty()) {
                current.append("\n");
            }

            current.append(line);
        }

        if (!current.isEmpty()) {
            result.add(current.toString());
        }

        return result;
    }

    private record TelegramMessageRequest(
            String chat_id,
            String text
    ) {
    }
}