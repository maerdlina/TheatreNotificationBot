package ru.app.theatrealertservicebot.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Performance {

    private String title;

    private String category;

    private String dateTime;

    private String seats;

    private String minPrice;

    private String maxPrice;

    private String url;

    private boolean premiere;

    public String getPerformanceKey() {
        return normalize(title) + "|" + normalize(dateTime);
    }

    public String getTitleKey() {
        return normalize(title);
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }

        return value
                .toLowerCase()
                .replace('ё', 'е')
                .replaceAll("[^а-яa-z0-9]", "");
    }
}