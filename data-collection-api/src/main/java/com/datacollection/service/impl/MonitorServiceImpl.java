package com.datacollection.service.impl;

import com.datacollection.dto.*;
import com.datacollection.entity.Alert;
import com.datacollection.enums.AlertLevel;
import com.datacollection.enums.AlertStatus;
import com.datacollection.repository.AlertRepository;
import com.datacollection.service.MonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MonitorServiceImpl implements MonitorService {
    
    private final AlertRepository alertRepository;
    
    @Override
    public PageResponse<Alert> getAlerts(String status, String level, int page, int size) {
        AlertStatus alertStatus = status != null ? AlertStatus.valueOf(status.toUpperCase()) : null;
        AlertLevel alertLevel = level != null ? AlertLevel.valueOf(level.toUpperCase()) : null;

        LocalDateTime startTime = LocalDate.now().atStartOfDay();
        Pageable pageable = PageRequest.of(page - 1, size);
        
        Page<Alert> alertPage = alertRepository.searchAlertsPage(alertStatus, alertLevel, startTime, pageable);

        System.out.println("查询结果数量: " + alertPage.getTotalElements());

        return PageResponse.of(alertPage.getContent(), alertPage.getTotalElements(), page, size);
    }
    
    @Override
    public Alert getAlertById(Long id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("预警不存在"));
    }
    
    @Override
    @Transactional
    public void processAlert(Long id, String action) {
        Alert alert = getAlertById(id);
        alert.setStatus(AlertStatus.PROCESSING);
        alertRepository.save(alert);
    }
    
    @Override
    @Transactional
    public void resolveAlert(Long id, String resolveUser) {
        Alert alert = getAlertById(id);
        alert.setStatus(AlertStatus.RESOLVED);
        alert.setResolveTime(LocalDateTime.now());
        alert.setResolveUser(resolveUser);
        alertRepository.save(alert);
    }
    
    @Override
    public MonitorStatsResponse getMonitorStats() {
        MonitorStatsResponse stats = new MonitorStatsResponse();
        stats.setPendingAlerts(alertRepository.countPending());
        stats.setProcessingCount(alertRepository.countProcessing());
        stats.setTodayTotal(alertRepository.countToday(LocalDate.now().atStartOfDay()));
        stats.setTodayResolved(alertRepository.countTodayResolved(LocalDate.now().atStartOfDay()));
        return stats;
    }
    
    @Override
    @Transactional
    public Alert createAlert(Alert alert) {
        return alertRepository.save(alert);
    }
}
