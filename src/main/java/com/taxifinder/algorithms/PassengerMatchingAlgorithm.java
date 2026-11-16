package com.taxifinder.algorithms;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.model.MatchResult;
import com.taxifinder.model.TaxiRequest;
import java.time.Duration;

/** Hard-filter matching followed by compatibility scoring and custom merge-sort ranking. */
public final class PassengerMatchingAlgorithm {
    private final long toleranceMinutes;
    public PassengerMatchingAlgorithm(long toleranceMinutes) {
        if (toleranceMinutes < 0) throw new IllegalArgumentException("Tolerance cannot be negative");
        this.toleranceMinutes = toleranceMinutes;
    }

    public DynamicArray<MatchResult> findMatches(TaxiRequest target, DynamicArray<TaxiRequest> allRequests) {
        DynamicArray<MatchResult> matches = new DynamicArray<>();
        if (target == null || target.getStatus() != TaxiRequest.Status.WAITING) return matches;

        for (int i = 0; i < allRequests.size(); i++) {
            TaxiRequest candidate = allRequests.get(i);
            if (candidate.getId().equals(target.getId())) continue;
            if (candidate.getStatus() != TaxiRequest.Status.WAITING) continue;
            if (!target.getTravelDate().equals(candidate.getTravelDate())) continue;
            if (!target.normalizedPickup().equals(candidate.normalizedPickup())) continue;
            if (!target.normalizedDestination().equals(candidate.normalizedDestination())) continue;

            long difference = Math.abs(Duration.between(target.getDepartureTime(), candidate.getDepartureTime()).toMinutes());
            if (difference > toleranceMinutes) continue;

            int timeScore = toleranceMinutes == 0 ? 30 :
                    (int) Math.round(30.0 * (toleranceMinutes - difference) / toleranceMinutes);
            int score = 40 + 30 + timeScore;
            matches.add(new MatchResult(candidate, score, difference));
        }
        SortingAlgorithms.sortMatchesByScore(matches);
        return matches;
    }
}
