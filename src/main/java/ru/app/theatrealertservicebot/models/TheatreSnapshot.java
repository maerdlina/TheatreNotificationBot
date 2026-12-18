package ru.app.theatrealertservicebot.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TheatreSnapshot {

    @Builder.Default
    private Map<String, TheatreState> theatres = new HashMap<>();

    public boolean isEmpty() {
        return theatres == null || theatres.isEmpty();
    }

    public TheatreState getState(TheatreType theatre) {
        if (theatres == null) {
            return null;
        }

        return theatres.get(theatre.name());
    }

    public void updateState(TheatreType theatre, TheatreState state) {
        if (theatres == null) {
            theatres = new HashMap<>();
        }

        theatres.put(theatre.name(), state);
    }
}