package ru.app.theatrealertservicebot.parser;

import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

@Component
public class MalyParser extends AbstractTheatreParser {

    @Override
    public TheatreType getTheatre() {
        return TheatreType.MALY;
    }

    @Override
    protected String getPageUrl() {
        return TheatreType.MALY.getUrl();
    }
}