package com.adityansh.tradenest.analytics;

import com.adityansh.tradenest.analytics.dto.WhatIfRequest;
import com.adityansh.tradenest.analytics.dto.WhatIfResponse;
import com.adityansh.tradenest.analytics.engine.RiskReport;
import com.adityansh.tradenest.analytics.engine.StressTester;
import com.adityansh.tradenest.common.web.AuthUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/me")
public class AnalyticsController {

    private final RiskService risk;
    private final WhatIfService whatIf;
    private final TradingAnalyticsService analytics;
    private final InsightsService insights;

    public AnalyticsController(RiskService risk, WhatIfService whatIf, TradingAnalyticsService analytics, InsightsService insights) {
        this.risk = risk;
        this.whatIf = whatIf;
        this.analytics = analytics;
        this.insights = insights;
    }

    @GetMapping("/risk")
    public RiskReport risk(@AuthenticationPrincipal AuthUser me,
                           @RequestParam(defaultValue = "21") int horizon,
                           @RequestParam(defaultValue = "3000") int paths) {
        return risk.risk(me.id(), clamp(horizon, 1, 126), clamp(paths, 500, 5000));
    }

    @GetMapping("/risk/stress")
    public List<StressTester.StressResult> stress(@AuthenticationPrincipal AuthUser me) {
        return risk.stress(me.id());
    }

    @PostMapping("/whatif")
    public WhatIfResponse whatIf(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody WhatIfRequest request) {
        return whatIf.run(me.id(), request);
    }

    @GetMapping("/analytics")
    public TradingAnalytics analytics(@AuthenticationPrincipal AuthUser me, @RequestParam(defaultValue = "7") int days) {
        return analytics.compute(me.id(), clamp(days, 1, 30));
    }

    @GetMapping("/insights")
    public Map<String, Object> insights(@AuthenticationPrincipal AuthUser me) {
        return insights.insights(me.id());
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
