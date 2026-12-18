package ru.app.theatrealertservicebot.models;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TheatreState {

    @Builder.Default
    private List<Performance> performances = new ArrayList<>();

    @Builder.Default
    private Set<String> premiereKeys = new HashSet<>();
}