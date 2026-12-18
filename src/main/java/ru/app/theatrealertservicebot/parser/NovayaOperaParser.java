package ru.app.theatrealertservicebot.parser;

import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

@Component
public class NovayaOperaParser extends AbstractTheatreParser {

    @Override
    public TheatreType getTheatre() {
        return TheatreType.NOVAYA_OPERA;
    }

    @Override
    protected String getPageUrl() {
        return TheatreType.NOVAYA_OPERA.getUrl();
    }
}