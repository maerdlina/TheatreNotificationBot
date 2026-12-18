package ru.app.theatrealertservicebot.parser;

import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.util.List;

public interface TheatreParser {

    TheatreType getTheatre();

    List<Performance> parse();
}