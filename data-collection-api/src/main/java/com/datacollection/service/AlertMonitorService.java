package com.datacollection.service;

import com.datacollection.dto.AlertMonitorTaskRequest;
import com.datacollection.dto.AlertMonitorTaskResponse;
import com.datacollection.dto.AlertRankingResponse;
import com.datacollection.entity.AlertMonitorTask;
import com.datacollection.entity.SocialAccount;
import com.datacollection.entity.Website;
import com.datacollection.repository.AlertMonitorTaskRepository;
import com.datacollection.repository.AlertRepository;
import com.datacollection.repository.SocialAccountRepository;
import com.datacollection.repository.WebsiteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 预警监测任务服务
 */
@Service
@RequiredArgsConstructor
public class AlertMonitorService {

    private final AlertMonitorTaskRepository taskRepository;
    private final AlertRepository alertRepository;
    private final WebsiteRepository websiteRepository;
    private final SocialAccountRepository socialAccountRepository;
    
    /**
     * 创建预警监测任务
     */
    @Transactional
    public AlertMonitorTaskResponse createTask(AlertMonitorTaskRequest request) {
        AlertMonitorTask task = new AlertMonitorTask();
        copyProperties(request, task);
        task = taskRepository.save(task);
        return convertToResponse(task);
    }
    
    /**
     * 更新预警监测任务
     */
    @Transactional
    public AlertMonitorTaskResponse updateTask(Long id, AlertMonitorTaskRequest request) {
        AlertMonitorTask task = taskRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("预警监测任务不存在: " + id));
        copyProperties(request, task);
        task = taskRepository.save(task);
        return convertToResponse(task);
    }
    
    /**
     * 删除预警监测任务
     */
    @Transactional
    public void deleteTask(Long id) {
        taskRepository.deleteById(id);
    }
    
    /**
     * 获取预警监测任务详情
     */
    public AlertMonitorTaskResponse getTask(Long id) {
        AlertMonitorTask task = taskRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("预警监测任务不存在: " + id));
        return convertToResponse(task);
    }
    
    /**
     * 分页查询预警监测任务
     */
    public Page<AlertMonitorTaskResponse> listTasks(String status, String targetType, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<AlertMonitorTask> tasks;
        
        if (status != null && !status.isEmpty()) {
            tasks = taskRepository.findByStatus(status, pageable);
        } else {
            tasks = taskRepository.findAll(pageable);
        }
        
        return tasks.map(this::convertToResponse);
    }
    
    /**
     * 启动任务
     */
    @Transactional
    public AlertMonitorTaskResponse startTask(Long id) {
        AlertMonitorTask task = taskRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("预警监测任务不存在: " + id));
        task.setStatus("running");
        task = taskRepository.save(task);
        return convertToResponse(task);
    }
    
    /**
     * 暂停任务
     */
    @Transactional
    public AlertMonitorTaskResponse pauseTask(Long id) {
        AlertMonitorTask task = taskRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("预警监测任务不存在: " + id));
        task.setStatus("paused");
        task = taskRepository.save(task);
        return convertToResponse(task);
    }
    
    /**
     * 获取预警排名数据
     */
    public AlertRankingResponse getRanking(String period, String targetType) {
        AlertRankingResponse response = new AlertRankingResponse();
        response.setPeriod(period);
        response.setTargetType(targetType);

        // 计算时间范围
        LocalDateTime startTime = calculateStartTime(period);

        System.out.println("=== 预警排名查询 ===");
        System.out.println("时间周期: " + period);
        System.out.println("目标类型: " + targetType);
        System.out.println("起始时间: " + startTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        List<AlertRankingResponse.RankItem> items;

        if ("website".equals(targetType)) {
            items = getWebsiteRanking(startTime);
        } else if ("social".equals(targetType)) {
            items = getSocialRanking(startTime);
        } else {
            items = new ArrayList<>();
        }

        // 设置排名
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setRank(i + 1);
        }

        response.setItems(items);

        System.out.println("查询结果数量: " + items.size());
        for (AlertRankingResponse.RankItem item : items) {
            System.out.println(String.format("排名: %d, 名称: %s, 数量: %d",
                item.getRank(), item.getName(), item.getCount()));
        }

        return response;
    }
    
    // ============= 私有方法 =============

    /**
     * 计算起始时间
     */
    private LocalDateTime calculateStartTime(String period) {
        LocalDateTime now = LocalDateTime.now();
        if ("7d".equals(period)) {
            return now.minusDays(7);
        } else if ("30d".equals(period)) {
            return now.minusDays(30);
        } else if ("90d".equals(period)) {
            return now.minusDays(90);
        }
        return now.minusDays(7); // 默认7天
    }

    /**
     * 获取网站预警排名
     */
    private List<AlertRankingResponse.RankItem> getWebsiteRanking(LocalDateTime startTime) {
        // 统计每个网站的预警数量
        List<Object[]> alertCounts = alertRepository.countAlertsBySource(startTime);

        // 获取所有网站
        List<Website> websites = websiteRepository.findAll();
        Map<Long, Website> websiteMap = websites.stream()
            .collect(Collectors.toMap(Website::getId, w -> w));

        // 构建排名数据
        List<AlertRankingResponse.RankItem> items = new ArrayList<>();
        for (Object[] row : alertCounts) {
            String source = (String) row[0];
            Long sourceId = (Long) row[1];
            Long count = (Long) row[2];

            if (sourceId != null && websiteMap.containsKey(sourceId)) {
                Website website = websiteMap.get(sourceId);
                AlertRankingResponse.RankItem item = new AlertRankingResponse.RankItem();
                item.setName(getWebsiteName(website));
                item.setCount(count.intValue());
                item.setType("website");
                items.add(item);
            }
        }

        return items;
    }

    /**
     * 获取社交媒体预警排名
     */
    private List<AlertRankingResponse.RankItem> getSocialRanking(LocalDateTime startTime) {
        // 统计每个社交媒体账号的预警数量
        List<Object[]> alertCounts = alertRepository.countAlertsBySourceWithPlatform(startTime);

        // 获取所有社交媒体账号
        List<SocialAccount> accounts = socialAccountRepository.findAll();
        Map<Long, SocialAccount> accountMap = accounts.stream()
            .collect(Collectors.toMap(SocialAccount::getId, a -> a));

        // 构建排名数据
        List<AlertRankingResponse.RankItem> items = new ArrayList<>();
        for (Object[] row : alertCounts) {
            String source = (String) row[0];
            Long sourceId = (Long) row[1];
            String platform = (String) row[2];
            Long count = (Long) row[3];

            if (sourceId != null && accountMap.containsKey(sourceId)) {
                SocialAccount account = accountMap.get(sourceId);
                AlertRankingResponse.RankItem item = new AlertRankingResponse.RankItem();
                item.setName(getSocialAccountName(account));
                item.setCount(count.intValue());
                item.setType("social");
                item.setPlatform(platform != null ? platform : account.getPlatform());
                items.add(item);
            }
        }

        return items;
    }

    /**
     * 获取网站名称
     */
    private String getWebsiteName(Website website) {
        if (website.getNameCn() != null && !website.getNameCn().isEmpty()) {
            return website.getNameCn();
        }
        if (website.getNameEn() != null && !website.getNameEn().isEmpty()) {
            return website.getNameEn();
        }
        return website.getUrl();
    }

    /**
     * 获取社交媒体账号名称
     */
    private String getSocialAccountName(SocialAccount account) {
        if (account.getDisplayName() != null && !account.getDisplayName().isEmpty()) {
            return account.getDisplayName();
        }
        if (account.getName() != null && !account.getName().isEmpty()) {
            return account.getName();
        }
        return account.getAccountId();
    }

    private void copyProperties(AlertMonitorTaskRequest request, AlertMonitorTask task) {
        task.setTaskName(request.getTaskName());
        task.setTargetType(request.getTargetType());
        if (request.getTargetIds() != null) {
            task.setTargetIds(String.join(",", request.getTargetIds()));
        }
        task.setFrequency(request.getFrequency());
        task.setMonitorTimeStart(request.getMonitorTimeStart());
        task.setMonitorTimeEnd(request.getMonitorTimeEnd());
        task.setNoDataThreshold(request.getNoDataThreshold());
        task.setNoDataUnit(request.getNoDataUnit());
        task.setSuccessRateThreshold(request.getSuccessRateThreshold());
        task.setDataChangeThreshold(request.getDataChangeThreshold());
        task.setStructureChangeDetect(request.getStructureChangeDetect());
        task.setRateLimitDetect(request.getRateLimitDetect());
        if (request.getNotifyChannels() != null) {
            task.setNotifyChannels(String.join(",", request.getNotifyChannels()));
        }
    }
    
    private AlertMonitorTaskResponse convertToResponse(AlertMonitorTask task) {
        AlertMonitorTaskResponse response = new AlertMonitorTaskResponse();
        response.setId(task.getId());
        response.setTaskName(task.getTaskName());
        response.setTargetType(task.getTargetType());
        if (task.getTargetIds() != null && !task.getTargetIds().isEmpty()) {
            response.setTargetIds(Arrays.asList(task.getTargetIds().split(",")));
        } else {
            response.setTargetIds(Collections.emptyList());
        }
        response.setFrequency(task.getFrequency());
        response.setMonitorTimeStart(task.getMonitorTimeStart());
        response.setMonitorTimeEnd(task.getMonitorTimeEnd());
        response.setNoDataThreshold(task.getNoDataThreshold());
        response.setNoDataUnit(task.getNoDataUnit());
        response.setSuccessRateThreshold(task.getSuccessRateThreshold());
        response.setDataChangeThreshold(task.getDataChangeThreshold());
        response.setStructureChangeDetect(task.getStructureChangeDetect());
        response.setRateLimitDetect(task.getRateLimitDetect());
        if (task.getNotifyChannels() != null && !task.getNotifyChannels().isEmpty()) {
            response.setNotifyChannels(Arrays.asList(task.getNotifyChannels().split(",")));
        } else {
            response.setNotifyChannels(Collections.emptyList());
        }
        response.setStatus(task.getStatus());
        response.setCreateTime(task.getCreateTime());
        response.setUpdateTime(task.getUpdateTime());
        response.setLastExecuteTime(task.getLastExecuteTime());
        return response;
    }
}
