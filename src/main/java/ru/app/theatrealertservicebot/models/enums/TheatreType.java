package ru.app.theatrealertservicebot.models.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum TheatreType {

    BOLSHOI(
            "Большой театр",
            "https://bolshoi.ru/timetable/all"
    ),

    NOVAYA_OPERA(
            "Новая опера",
            "https://novayaopera.ru/playbill/"
    ),

    MALY(
            "Малый театр",
            "https://www.maly.ru/afisha"
    ),

    OPERETTA(
            "Московский театр оперетты",
            "https://mosoperetta.ru/afisha/"
    );

    private final String displayName;
    private final String url;
}