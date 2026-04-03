package com.datacollection.service;

import com.datacollection.dto.*;

import java.time.LocalDate;

/**
 * 概览统计服务接口
 */
public interface OverviewService {
    
    /**
     * 获取概览统计数据
     * 
     * @param dateRange 日期范围类型(7d/1m/3m/custom)
     * @param startDate 开始日期(自定义时使用)
     * @param endDate 结束日期(自定义时使用)
     */
    OverviewStatsResponse getOverviewStats(String dateRange, LocalDate startDate, LocalDate endDate);
    
    /**
     * 获取信源统计
     */
    SourceStatsResponse getSourceStats();
}
