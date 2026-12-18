package ru.app.theatrealertservicebot.parser;

import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

@Component
public class BolshoiParser extends AbstractTheatreParser {

    @Override
    public TheatreType getTheatre() {
        return TheatreType.BOLSHOI;
    }

    @Override
    protected String getPageUrl() {
        return TheatreType.BOLSHOI.getUrl();
    }
}