package ru.app.theatrealertservicebot.parser;

import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.util.List;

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