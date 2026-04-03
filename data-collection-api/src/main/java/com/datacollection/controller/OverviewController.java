package com.datacollection.controller;

import com.datacollection.dto.*;
import com.datacollection.service.OverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * 概览统计控制器
 */
@Tag(name = "概览统计", description = "系统首页统计数据、信源统计等接口")
@RestController
@RequestMapping("/overview")
@RequiredArgsConstructor
public class OverviewController {
    
    private final OverviewService overviewService;
    
    @Operation(summary = "获取概览统计数据")
    @GetMapping("/stats")
    public ApiResponse<OverviewStatsResponse> getOverviewStats(
            @Parameter(description = "日期范围类型: 7d(近7日), 1m(近一月), 3m(近三月), custom(自定义)")
            @RequestParam(required = false, defaultValue = "7d") String dateRange,
            @Parameter(description = "开始日期(自定义时需要)")
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @Parameter(description = "结束日期(自定义时需要)")
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return ApiResponse.success(overviewService.getOverviewStats(dateRange, startDate, endDate));
    }
    
    @Operation(summary = "获取信源统计")
    @GetMapping("/sources/stats")
    public ApiResponse<SourceStatsResponse> getSourceStats() {
        return ApiResponse.success(overviewService.getSourceStats());
    }
}
