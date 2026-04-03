package com.datacollection.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 信源统计响应
 */
@Data
public class SourceStatsResponse {
    
    // 基础统计
    private Long personCount;
    private Long orgCount;
    private Long websiteCount;
    private Long socialCount;
    private Long totalSources;
    private Long validSources;
    
    // 领域分布
    private List<DistributionItem> domainDistribution;
    
    // 语种占比
    private List<DistributionItem> languageDistribution;
    
    /**
     * 分布项
     */
    @Data
    public static class DistributionItem {
        private String name;
        private Long count;
        private Double percentage;
        private String color;
        
        public DistributionItem() {}
        
        public DistributionItem(String name, Long count, Double percentage, String color) {
            this.name = name;
            this.count = count;
            this.percentage = percentage;
            this.color = color;
        }
    }
}
