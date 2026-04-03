package com.datacollection.service.impl;

import com.datacollection.dto.*;
import com.datacollection.repository.*;
import com.datacollection.service.OverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OverviewServiceImpl implements OverviewService {
    
    private final WebsiteRepository websiteRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final PersonRepository personRepository;
    private final OrganizationRepository organizationRepository;
    private final CollectDataRepository collectDataRepository;
    private final TaskRepository taskRepository;
    private final NodeRepository nodeRepository;
    
    @Override
    public OverviewStatsResponse getOverviewStats(String dateRange, LocalDate startDate, LocalDate endDate) {
        OverviewStatsResponse response = new OverviewStatsResponse();
        
        // 解析日期范围
        LocalDate[] range = parseDateRange(dateRange, startDate, endDate);
        LocalDate queryStart = range[0];
        LocalDate queryEnd = range[1];
        
        // 统计卡片
        OverviewStatsResponse.StatCards statCards = new OverviewStatsResponse.StatCards();
        statCards.setTotalSources(websiteRepository.countActive() + socialAccountRepository.countActive());
        statCards.setValidSources(statCards.getTotalSources()); // 简化处理
        statCards.setTotalData("12.8亿");
        statCards.setTodayCollected(collectDataRepository.countToday(LocalDate.now().atStartOfDay()));
        statCards.setOnlineNodes((int) nodeRepository.countOnline().longValue());
        statCards.setTotalNodes((int) nodeRepository.findAll().size());
        statCards.setRunningTasks(taskRepository.countByStatus(com.datacollection.enums.TaskStatus.RUNNING));
        statCards.setTodayExecutions(taskRepository.countCreatedToday(LocalDate.now().atStartOfDay()));
        response.setStatCards(statCards);
        
        // 平台分布
        List<Object[]> platformCounts = socialAccountRepository.countByPlatform();
        List<OverviewStatsResponse.PlatformData> platformData = new ArrayList<>();
        Map<String, String> platformColors = Map.of(
            "X", "rgba(24,144,255,1)",
            "Facebook", "rgba(0,212,255,1)",
            "Instagram", "rgba(149,97,226,1)",
            "YouTube", "rgba(255,77,79,1)",
            "TikTok", "rgba(250,173,20,1)",
            "LinkedIn", "rgba(82,196,26,1)"
        );
        for (Object[] row : platformCounts) {
            OverviewStatsResponse.PlatformData pd = new OverviewStatsResponse.PlatformData();
            pd.setName((String) row[0]);
            pd.setCount((Long) row[1]);
            pd.setColor(platformColors.getOrDefault(pd.getName(), "rgba(120,160,210,0.8)"));
            platformData.add(pd);
        }
        response.setPlatformData(platformData);
        
        // 信源分类统计
        List<OverviewStatsResponse.SourceCategoryData> sourceCategoryData = new ArrayList<>();
        OverviewStatsResponse.SourceCategoryData websiteCat = new OverviewStatsResponse.SourceCategoryData();
        websiteCat.setLabel("媒体网站");
        websiteCat.setTotal(websiteRepository.countActive());
        websiteCat.setValid(websiteCat.getTotal());
        websiteCat.setColor("rgba(24,144,255,1)");
        sourceCategoryData.add(websiteCat);
        
        OverviewStatsResponse.SourceCategoryData socialCat = new OverviewStatsResponse.SourceCategoryData();
        socialCat.setLabel("社交平台");
        socialCat.setTotal(socialAccountRepository.countActive());
        socialCat.setValid(socialCat.getTotal());
        socialCat.setColor("rgba(149,97,226,1)");
        sourceCategoryData.add(socialCat);
        
        response.setSourceCategoryData(sourceCategoryData);
        
        // 趋势数据（根据日期范围生成）
        List<OverviewStatsResponse.TrendData> trendData = generateTrendData(queryStart, queryEnd);
        response.setTrendData(trendData);
        
        return response;
    }
    
    /**
     * 解析日期范围
     */
    private LocalDate[] parseDateRange(String dateRange, LocalDate startDate, LocalDate endDate) {
        LocalDate end = LocalDate.now();
        LocalDate start;
        
        if ("custom".equals(dateRange) && startDate != null && endDate != null) {
            start = startDate;
            end = endDate;
        } else if ("1m".equals(dateRange)) {
            start = end.minus(1, ChronoUnit.MONTHS);
        } else if ("3m".equals(dateRange)) {
            start = end.minus(3, ChronoUnit.MONTHS);
        } else {
            // 默认7天
            start = end.minus(7, ChronoUnit.DAYS);
        }
        
        return new LocalDate[]{start, end};
    }
    
    /**
     * 生成趋势数据
     */
    private List<OverviewStatsResponse.TrendData> generateTrendData(LocalDate startDate, LocalDate endDate) {
        List<OverviewStatsResponse.TrendData> list = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        Random random = new Random();
        
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        LocalDate current = startDate;
        
        for (int i = 0; i < days && i < 30; i++) {  // 最多显示30天
            OverviewStatsResponse.TrendData data = new OverviewStatsResponse.TrendData();
            data.setDay(current.format(formatter));
            data.setWebsite(150 + random.nextInt(200));
            data.setThinkTank(30 + random.nextInt(50));
            data.setX(250 + random.nextInt(300));
            data.setFacebook(180 + random.nextInt(200));
            data.setInstagram(150 + random.nextInt(180));
            data.setYoutube(50 + random.nextInt(80));
            data.setTiktok(80 + random.nextInt(100));
            list.add(data);
            current = current.plusDays(1);
        }
        
        return list;
    }
    
    @Override
    public SourceStatsResponse getSourceStats() {
        SourceStatsResponse stats = new SourceStatsResponse();
        
        // 基础统计
        stats.setPersonCount(personRepository.countActive());
        stats.setOrgCount(organizationRepository.countActive());
        stats.setWebsiteCount(websiteRepository.countActive());
        stats.setSocialCount(socialAccountRepository.countActive());
        stats.setTotalSources(stats.getPersonCount() + stats.getOrgCount() + 
                               stats.getWebsiteCount() + stats.getSocialCount());
        stats.setValidSources(stats.getTotalSources());
        
        // 领域分布统计
        stats.setDomainDistribution(calculateDomainDistribution());
        
        // 语种占比统计
        stats.setLanguageDistribution(calculateLanguageDistribution());
        
        return stats;
    }
    
    /**
     * 计算领域分布
     */
    private List<SourceStatsResponse.DistributionItem> calculateDomainDistribution() {
        // 从网站和社交账号统计领域
        Map<String, Long> domainCount = new HashMap<>();
        
        // 统计网站的领域
        List<Object[]> websiteDomains = websiteRepository.countByDomain();
        for (Object[] row : websiteDomains) {
            String domain = (String) row[0];
            Long count = (Long) row[1];
            if (domain != null && !domain.isEmpty()) {
                domainCount.merge(domain, count, Long::sum);
            }
        }
        
        // 统计社交账号的领域
        List<Object[]> socialDomains = socialAccountRepository.countByDomain();
        for (Object[] row : socialDomains) {
            String domain = (String) row[0];
            Long count = (Long) row[1];
            if (domain != null && !domain.isEmpty()) {
                domainCount.merge(domain, count, Long::sum);
            }
        }
        
        // 计算总数和百分比
        long total = domainCount.values().stream().mapToLong(Long::longValue).sum();
        
        // 领域颜色映射
        Map<String, String> domainColors = Map.of(
            "政治", "rgba(24, 144, 255, 1)",
            "财经", "rgba(82, 196, 26, 1)",
            "社会", "rgba(250, 173, 20, 1)",
            "文化", "rgba(149, 97, 226, 1)",
            "科技", "rgba(0, 212, 255, 1)",
            "综合", "rgba(140, 140, 140, 1)"
        );
        
        List<SourceStatsResponse.DistributionItem> items = new ArrayList<>();
        for (Map.Entry<String, Long> entry : domainCount.entrySet()) {
            String name = entry.getKey();
            Long count = entry.getValue();
            Double percentage = total > 0 ? Math.round(count * 1000.0 / total) / 10.0 : 0.0;
            String color = domainColors.getOrDefault(name, "rgba(120, 160, 210, 0.8)");
            items.add(new SourceStatsResponse.DistributionItem(name, count, percentage, color));
        }
        
        // 按数量降序排序
        items.sort((a, b) -> Long.compare(b.getCount(), a.getCount()));
        
        return items;
    }
    
    /**
     * 计算语种占比
     */
    private List<SourceStatsResponse.DistributionItem> calculateLanguageDistribution() {
        Map<String, Long> languageCount = new HashMap<>();
        
        // 统计网站的语种
        List<Object[]> websiteLanguages = websiteRepository.countByLanguage();
        for (Object[] row : websiteLanguages) {
            String language = (String) row[0];
            Long count = (Long) row[1];
            if (language != null && !language.isEmpty()) {
                languageCount.merge(language, count, Long::sum);
            }
        }
        
        // 计算总数和百分比
        long total = languageCount.values().stream().mapToLong(Long::longValue).sum();
        
        // 语种颜色映射
        Map<String, String> languageColors = Map.of(
            "中文", "rgba(24, 144, 255, 1)",
            "英文", "rgba(82, 196, 26, 1)",
            "日文", "rgba(250, 173, 20, 1)",
            "韩文", "rgba(149, 97, 226, 1)",
            "法文", "rgba(255, 77, 79, 1)",
            "德文", "rgba(0, 212, 255, 1)",
            "西班牙文", "rgba(250, 140, 22, 1)"
        );
        
        List<SourceStatsResponse.DistributionItem> items = new ArrayList<>();
        for (Map.Entry<String, Long> entry : languageCount.entrySet()) {
            String name = entry.getKey();
            Long count = entry.getValue();
            Double percentage = total > 0 ? Math.round(count * 1000.0 / total) / 10.0 : 0.0;
            String color = languageColors.getOrDefault(name, "rgba(120, 160, 210, 0.8)");
            items.add(new SourceStatsResponse.DistributionItem(name, count, percentage, color));
        }
        
        // 按数量降序排序
        items.sort((a, b) -> Long.compare(b.getCount(), a.getCount()));
        
        return items;
    }
}
