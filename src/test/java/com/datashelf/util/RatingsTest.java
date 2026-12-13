package com.datashelf.util;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit tests for the average rating stored in datasets.rating_avg. */
class RatingsTest {

    @Test
    void noReviewsMeansZero() {
        assertEquals(0.0, Ratings.average(List.of()));
        assertEquals(0.0, Ratings.average(null));
    }

    @Test
    void averageOfRatings() {
        assertEquals(4.0, Ratings.average(List.of(4, 5, 3)), 0.0001);
        assertEquals(4.5, Ratings.average(List.of(5, 4)), 0.0001);
        assertEquals(3.0, Ratings.average(List.of(3)), 0.0001);
    }

    @Test
    void averageIsRoundedToTwoDecimals() {
        // 4 + 4 + 5 = 13 / 3 = 4.3333... which must be stored as 4.33.
        assertEquals(4.33, Ratings.round2(Ratings.average(List.of(4, 4, 5))), 0.0001);
    }

    @Test
    void recalculationAfterDeletingAReview() {
        assertEquals(4.33, Ratings.round2(Ratings.average(List.of(4, 4, 5))), 0.0001);
        assertEquals(4.0, Ratings.round2(Ratings.average(List.of(4, 4))), 0.0001);
    }
}
