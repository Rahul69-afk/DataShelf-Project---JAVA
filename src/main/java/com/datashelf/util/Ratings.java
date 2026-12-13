package com.datashelf.util;

import java.util.List;

/**
 * Rating average, kept as a pure function so it can be unit tested without a database.
 *
 * <p>The value is stored with two decimals in datasets.rating_avg (DECIMAL(3,2)); Math.round
 * avoids binary floating point surprises such as 4.499999999.</p>
 */
public final class Ratings {

    private Ratings() {
    }

    /** Mean of the ratings; 0.0 when there are none (the dataset has no reviews yet). */
    public static double average(List<Integer> ratings) {
        if (ratings == null || ratings.isEmpty()) {
            return 0.0;
        }
        long sum = 0;
        for (Integer rating : ratings) {
            sum += rating == null ? 0 : rating;
        }
        return (double) sum / ratings.size();
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
