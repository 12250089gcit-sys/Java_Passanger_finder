package com.taxifinder.algorithms;

import com.taxifinder.dsa.DynamicArray;
import com.taxifinder.model.MatchResult;
import com.taxifinder.model.TaxiRequest;

/** Merge sort implementations; no built-in sorting APIs are used. */
public final class SortingAlgorithms {
    private SortingAlgorithms() {}

    public static void sortRequestsByTime(DynamicArray<TaxiRequest> values) {
        TaxiRequest[] array = new TaxiRequest[values.size()];
        for (int i = 0; i < values.size(); i++) array[i] = values.get(i);
        mergeSortRequests(array, new TaxiRequest[array.length], 0, array.length - 1);
        for (int i = 0; i < array.length; i++) values.set(i, array[i]);
    }

    public static void sortMatchesByScore(DynamicArray<MatchResult> values) {
        MatchResult[] array = new MatchResult[values.size()];
        for (int i = 0; i < values.size(); i++) array[i] = values.get(i);
        mergeSortMatches(array, new MatchResult[array.length], 0, array.length - 1);
        for (int i = 0; i < array.length; i++) values.set(i, array[i]);
    }

    private static void mergeSortRequests(TaxiRequest[] a, TaxiRequest[] tmp, int left, int right) {
        if (left >= right) return;
        int mid = left + (right - left) / 2;
        mergeSortRequests(a, tmp, left, mid); mergeSortRequests(a, tmp, mid + 1, right);
        int i = left, j = mid + 1, k = left;
        while (i <= mid && j <= right) {
            if (a[i].getDepartureTime().compareTo(a[j].getDepartureTime()) <= 0) tmp[k++] = a[i++];
            else tmp[k++] = a[j++];
        }
        while (i <= mid) tmp[k++] = a[i++];
        while (j <= right) tmp[k++] = a[j++];
        for (i = left; i <= right; i++) a[i] = tmp[i];
    }

    private static void mergeSortMatches(MatchResult[] a, MatchResult[] tmp, int left, int right) {
        if (left >= right) return;
        int mid = left + (right - left) / 2;
        mergeSortMatches(a, tmp, left, mid); mergeSortMatches(a, tmp, mid + 1, right);
        int i = left, j = mid + 1, k = left;
        while (i <= mid && j <= right) {
            if (compareMatches(a[i], a[j]) <= 0) tmp[k++] = a[i++];
            else tmp[k++] = a[j++];
        }
        while (i <= mid) tmp[k++] = a[i++];
        while (j <= right) tmp[k++] = a[j++];
        for (i = left; i <= right; i++) a[i] = tmp[i];
    }

    private static int compareMatches(MatchResult a, MatchResult b) {
        int scoreComparison = Integer.compare(b.getScore(), a.getScore());
        if (scoreComparison != 0) return scoreComparison;
        return Long.compare(a.getTimeDifferenceMinutes(), b.getTimeDifferenceMinutes());
    }
}
