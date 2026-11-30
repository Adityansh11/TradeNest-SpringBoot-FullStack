package com.adityansh.tradenest.analytics.dto;

import com.adityansh.tradenest.analytics.engine.RiskReport;
import com.adityansh.tradenest.analytics.engine.StressTester.StressResult;
import com.adityansh.tradenest.analytics.engine.WhatIfEngine.LegResult;

import java.util.List;

public record WhatIfResponse(
        boolean feasible,
        List<String> issues,
        List<LegResult> legs,
        double totalFees,
        RiskReport before,
        RiskReport after,
        StressResult scenarioBefore,
        StressResult scenarioAfter,
        List<PresetCompare> presets,
        List<String> insights) {

    public record PresetCompare(String name, String description, double beforePnl, double afterPnl,
                                double beforePct, double afterPct) {
    }
}
