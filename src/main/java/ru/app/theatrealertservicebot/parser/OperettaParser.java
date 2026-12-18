package ru.app.theatrealertservicebot.parser;

import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

@Component
public class OperettaParser extends AbstractTheatreParser {

    @Override
    public TheatreType getTheatre() {
        return TheatreType.OPERETTA;
    }

    @Override
    protected String getPageUrl() {
        return TheatreType.OPERETTA.getUrl();
    }
}