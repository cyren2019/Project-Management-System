package com.company.pms.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProgressCalculatorTest {

    @Test
    void noMilestonesMeansZero() {
        assertThat(ProgressCalculator.compute(0, 0)).isZero();
    }

    @Test
    void oneOfThreeIsThirtyThree() {
        assertThat(ProgressCalculator.compute(1, 3)).isEqualTo(33);
    }

    @Test
    void twoOfThreeIsSixtySeven() {
        assertThat(ProgressCalculator.compute(2, 3)).isEqualTo(67);
    }

    @Test
    void allDoneIsOneHundred() {
        assertThat(ProgressCalculator.compute(10, 10)).isEqualTo(100);
    }

    @Test
    void roundsHalfUp() {
        assertThat(ProgressCalculator.compute(1, 8)).isEqualTo(13);
        assertThat(ProgressCalculator.compute(3, 8)).isEqualTo(38);
    }
}
