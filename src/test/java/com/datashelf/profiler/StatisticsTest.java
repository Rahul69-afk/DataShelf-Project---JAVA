package com.datashelf.profiler;

import java.util.List;

import com.datashelf.model.HistogramBin;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the numeric statistics used by the profiler. */
class StatisticsTest {

    @Test
    void meanOfValues() {
        assertEquals(2.5, Statistics.mean(new double[]{1, 2, 3, 4}), 0.0001);
        assertEquals(0.0, Statistics.mean(new double[]{}));
    }

    @Test
    void medianOfOddAndEvenCounts() {
        assertEquals(2.0, Statistics.median(new double[]{3, 1, 2}), 0.0001);
        assertEquals(2.5, Statistics.median(new double[]{1, 2, 3, 4}), 0.0001);
        assertEquals(5.0, Statistics.median(new double[]{5}), 0.0001);
    }

    @Test
    void sampleStandardDeviation() {
        // Sample (n-1) deviation of {2,4,4,4,5,5,7,9} is sqrt(32/7) = 2.1381;
        // the population deviation would be 2.0, so this also proves which one is used.
        double[] values = {2, 4, 4, 4, 5, 5, 7, 9};
        assertEquals(2.1381, Statistics.standardDeviation(values), 0.0001);
    }

    @Test
    void deviationNeedsTwoValues() {
        assertEquals(0.0, Statistics.standardDeviation(new double[]{7}));
        assertEquals(0.0, Statistics.standardDeviation(new double[]{}));
    }

    @Test
    void histogramHasTenBinsForASpread() {
        double[] values = new double[100];
        for (int i = 0; i < 100; i++) {
            values[i] = i;
        }
        List<HistogramBin> bins = Statistics.histogram(values, 10);
        assertEquals(10, bins.size());
        long total = bins.stream().mapToLong(HistogramBin::count).sum();
        assertEquals(100, total);
        assertEquals(0.0, bins.get(0).from(), 0.0001);
        assertEquals(99.0, bins.get(9).to(), 0.0001);
    }

    @Test
    void histogramOfIdenticalValuesIsOneBin() {
        List<HistogramBin> bins = Statistics.histogram(new double[]{4, 4, 4}, 10);
        assertEquals(1, bins.size());
        assertEquals(3, bins.get(0).count());
        assertTrue(bins.get(0).from() == 4.0 && bins.get(0).to() == 4.0);
    }
}
