package com.eventalert.service;

import com.eventalert.domain.Alert;
import com.eventalert.domain.EventRecord;
import com.eventalert.domain.EventType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class AlertMatcher {

    public List<Alert> match(EventRecord event, List<Alert> alerts) {
        if (event == null || alerts == null || alerts.isEmpty()) {
            return List.of();
        }
        List<Alert> matches = new ArrayList<>();
        for (Alert alert : alerts) {
            if (matches(event, alert)) {
                matches.add(alert);
            }
        }
        return List.copyOf(matches);
    }

    public boolean matches(EventRecord event, Alert alert) {
        if (event == null || alert == null || !alert.isEnabled()) {
            return false;
        }
        if (alert.getEventType() != event.getEventType()) {
            return false;
        }
        return switch (event.getEventType()) {
            case BREAKING_NEWS -> matchesBreakingNews(event, alert);
            case MARKET_MOVEMENT -> matchesMarketMovement(event, alert);
            case EARTHQUAKE -> matchesEarthquake(event, alert);
        };
    }

    private static boolean matchesBreakingNews(EventRecord event, Alert alert) {
        List<String> keywords = alert.getKeywords();
        if (keywords == null || keywords.isEmpty()) {
            return true;
        }
        String haystack = searchableText(event);
        if (haystack.isEmpty()) {
            return false;
        }
        String lowerHaystack = haystack.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            String needle = keyword.trim().toLowerCase(Locale.ROOT);
            if (lowerHaystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static String searchableText(EventRecord event) {
        String title = event.getTitle();
        String summary = event.getSummary();
        if (title == null) {
            title = "";
        }
        if (summary == null || summary.isBlank()) {
            return title;
        }
        return title + "\n" + summary;
    }

    private static boolean matchesMarketMovement(EventRecord event, Alert alert) {
        if (!symbolCriterionSatisfied(event, alert)) {
            return false;
        }
        return changePercentCriterionSatisfied(event, alert);
    }

    private static boolean symbolCriterionSatisfied(EventRecord event, Alert alert) {
        String criteria = alert.getCriteriaSymbol();
        if (criteria == null || criteria.isBlank()) {
            return true;
        }
        String eventSymbol = event.getSymbol();
        if (eventSymbol == null) {
            return false;
        }
        return criteria.equals(eventSymbol);
    }

    private static boolean changePercentCriterionSatisfied(EventRecord event, Alert alert) {
        Double minAbs = alert.getMinAbsChangePercent();
        if (minAbs == null) {
            return true;
        }
        Double changePercent = event.getChangePercent();
        if (changePercent == null) {
            return false;
        }
        return Math.abs(changePercent) >= minAbs;
    }

    private static boolean matchesEarthquake(EventRecord event, Alert alert) {
        Double minMagnitude = alert.getMinMagnitude();
        if (minMagnitude == null) {
            return true;
        }
        Double magnitude = event.getMagnitude();
        if (magnitude == null) {
            return false;
        }
        return magnitude >= minMagnitude;
    }
}