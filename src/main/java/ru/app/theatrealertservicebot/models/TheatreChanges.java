package ru.app.theatrealertservicebot.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TheatreChanges {

    private TheatreType theatre;

    @Builder.Default
    private Set<String> newProductions = new HashSet<>();

    @Builder.Default
    private List<Performance> newDates = new ArrayList<>();

    @Builder.Default
    private Set<String> newPremieres = new HashSet<>();

    @Builder.Default
    private List<Performance> currentPerformances = new ArrayList<>();

    public boolean hasChanges() {
        return !newProductions.isEmpty()
                || !newDates.isEmpty()
                || !newPremieres.isEmpty();
    }
}