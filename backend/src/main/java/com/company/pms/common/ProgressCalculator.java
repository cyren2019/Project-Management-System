package com.company.pms.common;

public final class ProgressCalculator {

    private ProgressCalculator() {
    }

    /**
     * Progress is based on non-canceled milestones only. No milestones means 0%.
     */
    public static int compute(int doneCount, int totalCount) {
        if (totalCount <= 0) {
            return 0;
        }
        return (int) Math.round(doneCount * 100.0 / totalCount);
    }
}
