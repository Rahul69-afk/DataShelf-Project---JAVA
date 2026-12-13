package com.datashelf.profiler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.datashelf.model.HistogramBin;

/**
 * Numeric statistics used by the profiling engine. All methods take a plain double array so
 * they are trivial to unit test.
 */
public final class Statistics {

    private Statistics() {
    }

    public static double mean(double[] values) {
        if (values.length == 0) {
            return 0.0;
        }
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    /**
     * Median: sort a copy, then take the middle element (odd count) or the average of the two
     * middle elements (even count).
     */
    public static double median(double[] values) {
        if (values.length == 0) {
            return 0.0;
        }
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        int middle = sorted.length / 2;
        if (sorted.length % 2 == 1) {
            return sorted[middle];
        }
        return (sorted[middle - 1] + sorted[middle]) / 2.0;
    }

    /**
     * Sample standard deviation (divides by n-1). A single value has no spread, so 0.0 is
     * returned for fewer than two values.
     */
    public static double standardDeviation(double[] values) {
        if (values.length < 2) {
            return 0.0;
        }
        double mean = mean(values);
        double sumSquares = 0.0;
        for (double value : values) {
            double diff = value - mean;
            sumSquares += diff * diff;
        }
        return Math.sqrt(sumSquares / (values.length - 1));
    }

    /**
     * Splits the value range into equal-width bins. The last bin includes the maximum value.
     * When every value is identical there is nothing to split: one bin holds them all.
     */
    public static List<HistogramBin> histogram(double[] values, int binCount) {
        List<HistogramBin> bins = new ArrayList<>();
        if (values.length == 0) {
            return bins;
        }
        double min = values[0];
        double max = values[0];
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        if (min == max) {
            bins.add(new HistogramBin(min, max, values.length));
            return bins;
        }
        double width = (max - min) / binCount;
        long[] counts = new long[binCount];
        for (double value : values) {
            int index = (int) ((value - min) / width);
            if (index >= binCount) {
                index = binCount - 1; // the maximum value belongs to the last bin
            }
            counts[index]++;
        }
        for (int i = 0; i < binCount; i++) {
            bins.add(new HistogramBin(min + i * width, min + (i + 1) * width, counts[i]));
        }
        return bins;
    }
}
