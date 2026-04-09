package com.datacollection.slave.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 任务执行记录实体
 */
@Data
@Entity
@Table(name = "slave_task_execution")
public class TaskExecution {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * 执行ID（唯一）
     */
    @Column(name = "execution_id", unique = true, length = 50)
    private String executionId;
    
    /**
     * 任务ID
     */
    @Column(name = "task_id", nullable = false, length = 30)
    private String taskId;
    
    /**
     * 任务名称
     */
    @Column(name = "task_name", length = 100)
    private String taskName;
    
    /**
     * 任务类型(website/social/thinktank)
     */
    @Column(name = "task_type", length = 20)
    private String taskType;
    
    /**
     * 执行节点ID
     */
    @Column(name = "node_id", length = 30)
    private String nodeId;
    
    /**
     * 节点IP
     */
    @Column(name = "node_ip", length = 50)
    private String nodeIp;
    
    /**
     * Kafka分区
     */
    @Column(name = "kafka_partition")
    private Integer kafkaPartition;
    
    /**
     * Kafka偏移量
     */
    @Column(name = "kafka_offset")
    private Long kafkaOffset;
    
    /**
     * 执行状态(PENDING/RUNNING/COMPLETED/FAILED)
     */
    @Column(length = 20)
    private String status;
    
    /**
     * 开始时间
     */
    @Column(name = "start_time")
    private LocalDateTime startTime;
    
    /**
     * 结束时间
     */
    @Column(name = "end_time")
    private LocalDateTime endTime;
    
    /**
     * 执行耗时（秒）
     */
    @Column(name = "duration_seconds")
    private Long durationSeconds;
    
    /**
     * 采集数据量
     */
    @Column(name = "data_count")
    private Integer dataCount;
    
    /**
     * 成功数量
     */
    @Column(name = "success_count")
    private Integer successCount;
    
    /**
     * 失败数量
     */
    @Column(name = "fail_count")
    private Integer failCount;
    
    /**
     * 采集URL列表
     */
    @Column(name = "collect_urls", columnDefinition = "TEXT")
    private String collectUrls;
    
    /**
     * 频道数量
     */
    @Column(name = "channel_count")
    private Integer channelCount;
    
    /**
     * 采集配置(JSON)
     */
    @Column(name = "collect_config", columnDefinition = "TEXT")
    private String collectConfig;
    
    /**
     * 请求参数(JSON)
     */
    @Column(name = "request_params", columnDefinition = "TEXT")
    private String requestParams;
    
    /**
     * 响应结果(JSON)
     */
    @Column(name = "response_result", columnDefinition = "TEXT")
    private String responseResult;
    
    /**
     * 错误信息
     */
    @Column(columnDefinition = "TEXT")
    private String message;
    
    /**
     * 错误堆栈
     */
    @Column(name = "error_stack", columnDefinition = "TEXT")
    private String errorStack;
    
    /**
     * 重试次数
     */
    @Column(name = "retry_count")
    private Integer retryCount;
    
    /**
     * 调度时间
     */
    @Column(name = "schedule_time")
    private LocalDateTime scheduleTime;
    
    /**
     * 创建时间
     */
    @Column(name = "create_time")
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    @Column(name = "update_time")
    private LocalDateTime updateTime;
    
    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
        if (retryCount == null) {
            retryCount = 0;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
    }
}
