package ru.app.theatrealertservicebot.service;

import org.springframework.stereotype.Service;
import ru.app.theatrealertservicebot.models.Performance;
import ru.app.theatrealertservicebot.models.TheatreChanges;
import ru.app.theatrealertservicebot.models.TheatreSnapshot;
import ru.app.theatrealertservicebot.models.TheatreState;
import ru.app.theatrealertservicebot.models.enums.TheatreType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ComparisonService {

    public TheatreChanges compare(
            TheatreType theatre,
            List<Performance> currentPerformances,
            TheatreState previousState
    ) {
        TheatreChanges changes = TheatreChanges.builder()
                .theatre(theatre)
                .currentPerformances(new ArrayList<>(currentPerformances))
                .build();

        // Если данных по театру ещё нет, это его первый успешный сбор.
        // Не объявляем все существующие спектакли новыми.
        if (previousState == null) {
            return changes;
        }

        Set<String> oldPerformanceKeys = previousState.getPerformances()
                .stream()
                .map(Performance::getPerformanceKey)
                .collect(Collectors.toSet());

        Set<String> oldTitles = previousState.getPerformances()
                .stream()
                .map(Performance::getTitleKey)
                .collect(Collectors.toSet());

        Set<String> oldPremiereKeys = previousState.getPremiereKeys() == null
                ? new HashSet<>()
                : new HashSet<>(previousState.getPremiereKeys());

        for (Performance performance : currentPerformances) {
            String titleKey = performance.getTitleKey();
            String performanceKey = performance.getPerformanceKey();

            if (!oldTitles.contains(titleKey)) {
                changes.getNewProductions().add(performance.getTitle());
            }

            if (!oldPerformanceKeys.contains(performanceKey)) {
                changes.getNewDates().add(performance);
            }

            if (performance.isPremiere()
                    && !oldPremiereKeys.contains(performanceKey)) {
                changes.getNewPremieres().add(performance.getTitle());
            }
        }

        return changes;
    }

    public TheatreState createState(List<Performance> performances) {
        Set<String> premiereKeys = performances.stream()
                .filter(Performance::isPremiere)
                .map(Performance::getPerformanceKey)
                .collect(Collectors.toSet());

        return TheatreState.builder()
                .performances(new ArrayList<>(performances))
                .premiereKeys(premiereKeys)
                .build();
    }

    public void updateSnapshot(
            TheatreSnapshot snapshot,
            TheatreType theatre,
            List<Performance> performances
    ) {
        snapshot.updateState(
                theatre,
                createState(performances)
        );
    }
}