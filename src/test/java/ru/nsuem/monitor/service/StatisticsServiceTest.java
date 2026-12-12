package ru.nsuem.monitor.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StatisticsServiceTest {

    @Test
    void computeUptimePercentage_fullUptime() {
        assertThat(StatisticsService.computeUptimePercentage(3600, 0)).isEqualTo(100.0);
    }

    @Test
    void computeUptimePercentage_partialDowntime() {
        // 600s downtime out of 3600s -> 3000/3600 = 83.33%
        assertThat(StatisticsService.computeUptimePercentage(3600, 600)).isEqualTo(83.33);
    }

    @Test
    void computeUptimePercentage_fullDowntime() {
        assertThat(StatisticsService.computeUptimePercentage(3600, 3600)).isEqualTo(0.0);
    }

    @Test
    void computeUptimePercentage_clampsExcessDowntime() {
        assertThat(StatisticsService.computeUptimePercentage(1000, 1500)).isEqualTo(0.0);
    }
}
