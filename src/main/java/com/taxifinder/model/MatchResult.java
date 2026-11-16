package com.taxifinder.model;

public final class MatchResult {
    private final TaxiRequest request;
    private final int score;
    private final long timeDifferenceMinutes;
    public MatchResult(TaxiRequest request, int score, long timeDifferenceMinutes) {
        this.request = request; this.score = score; this.timeDifferenceMinutes = timeDifferenceMinutes;
    }
    public TaxiRequest getRequest() { return request; }
    public int getScore() { return score; }
    public long getTimeDifferenceMinutes() { return timeDifferenceMinutes; }
    @Override public String toString() {
        return "score=" + score + ", timeDifference=" + timeDifferenceMinutes + " min, " + request;
    }
}
