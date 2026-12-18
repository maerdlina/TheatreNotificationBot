package ru.app.theatrealertservicebot.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScanResult {

    private boolean baseline;

    @Builder.Default
    private List<TheatreChanges> changes = new ArrayList<>();

    public boolean hasChanges() {
        return changes.stream().anyMatch(TheatreChanges::hasChanges);
    }
}