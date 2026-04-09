package com.datacollection.slave.controller;

import com.datacollection.slave.dto.CollectDataMessage;
import com.datacollection.slave.dto.CollectTaskRequest;
import com.datacollection.slave.dto.CollectTaskResponse;
import com.datacollection.slave.dto.WebsiteStartRequest;
import com.datacollection.slave.entity.CollectNode;
import com.datacollection.slave.entity.TaskExecution;
import com.datacollection.slave.entity.TaskExecutionLog;
import com.datacollection.slave.kafka.DataMessageProducer;
import com.datacollection.slave.node.NodeCommunicator;
import com.datacollection.slave.node.NodeSelector;
import com.datacollection.slave.repository.CollectNodeRepository;
import com.datacollection.slave.repository.TaskExecutionRepository;
import com.datacollection.slave.service.ExecutionLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 分调度中心控制器
 * 提供数据接收接口和节点管理接口
 */
@Slf4j
@RestController
@RequestMapping("/api/slave")
@RequiredArgsConstructor
@Tag(name = "分调度中心管理", description = "分调度中心管理接口")
public class SlaveSchedulerController {
    
    private final DataMessageProducer dataMessageProducer;
    private final NodeSelector nodeSelector;
    private final NodeCommunicator nodeCommunicator;
    private final CollectNodeRepository nodeRepository;
    private final TaskExecutionRepository executionRepository;
    private final ExecutionLogService executionLogService;
    private final ObjectMapper objectMapper;
    
    /**
     * 数据接收接口
     * 供Python数据推送服务调用，将采集数据推送到Kafka
     */
    @Operation(summary = "接收采集数据", description = "接收采集节点推送的采集数据")
    @PostMapping("/data/receive")
    public ResponseEntity<Map<String, Object>> receiveData(
            @RequestBody CollectDataMessage dataMessage) {
        
        log.info("[Slave] 收到数据推送: dataId={}, taskId={}, title={}", 
                dataMessage.getDataId(), 
                dataMessage.getTaskId(),
                truncate(dataMessage.getTitle(), 50));
        
        try {
            // 设置数据ID和时间
            if (dataMessage.getDataId() == null || dataMessage.getDataId().isEmpty()) {
                dataMessage.setDataId(UUID.randomUUID().toString());
            }
            if (dataMessage.getCollectTime() == null) {
                dataMessage.setCollectTime(LocalDateTime.now());
            }
            
            // 发送到Kafka
            dataMessageProducer.sendDataMessage(dataMessage);
            
            return ResponseEntity.ok(Map.<String, Object>of(
                "success", true,
                "message", "数据已接收并发送",
                "dataId", dataMessage.getDataId()
            ));
            
        } catch (Exception e) {
            log.error("[Slave] 处理数据失败: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.<String, Object>of(
                "success", false,
                "message", "处理失败: " + e.getMessage()
            ));
        }
    }
    
    /**
     * 批量数据接收接口
     */
    @Operation(summary = "批量接收采集数据", description = "批量接收采集节点推送的采集数据")
    @PostMapping("/data/receive/batch")
    public ResponseEntity<Map<String, Object>> receiveDataBatch(
            @RequestBody List<CollectDataMessage> dataList) {
        
        log.info("[Slave] 收到批量数据推送: count={}", dataList.size());
        
        try {
            int successCount = 0;
            for (CollectDataMessage data : dataList) {
                if (data.getDataId() == null || data.getDataId().isEmpty()) {
                    data.setDataId(UUID.randomUUID().toString());
                }
                if (data.getCollectTime() == null) {
                    data.setCollectTime(LocalDateTime.now());
                }
                dataMessageProducer.sendDataMessage(data);
                successCount++;
            }
            
            return ResponseEntity.ok(Map.<String, Object>of(
                "success", true,
                "message", "批量数据已接收",
                "total", dataList.size(),
                "successCount", successCount
            ));
            
        } catch (Exception e) {
            log.error("[Slave] 批量处理数据失败: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(Map.<String, Object>of(
                "success", false,
                "message", "处理失败: " + e.getMessage()
            ));
        }
    }
    
    /**
     * 获取分调度中心状态
     */
    @Operation(summary = "获取调度状态", description = "获取分调度中心运行状态")
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("service", "slave-scheduler");
        status.put("status", "running");
        status.put("timestamp", System.currentTimeMillis());
        status.put("onlineNodes", nodeSelector.countOnlineNodes());
        status.put("runningTasks", executionRepository.findByStatus("RUNNING").size());
        
        return ResponseEntity.ok(status);
    }
    
    /**
     * 获取在线节点列表
     */
    @Operation(summary = "获取在线节点", description = "获取所有在线节点列表")
    @GetMapping("/nodes")
    public ResponseEntity<List<CollectNode>> getOnlineNodes() {
        List<CollectNode> nodes = nodeSelector.getOnlineNodes();
        return ResponseEntity.ok(nodes);
    }
    
    /**
     * 获取节点详情
     */
    @Operation(summary = "获取节点详情", description = "获取指定节点详细信息")
    @GetMapping("/nodes/{nodeId}")
    public ResponseEntity<?> getNode(@PathVariable String nodeId) {
        return nodeSelector.getNode(nodeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    /**
     * 注册节点
     */
    @Operation(summary = "注册节点", description = "注册新的采集节点")
    @PostMapping("/nodes/register")
    public ResponseEntity<Map<String, Object>> registerNode(@RequestBody CollectNode node) {
        log.info("[Slave] 注册节点: nodeId={}, ip={}", node.getNodeId(), node.getIp());
        
        node.setStatus("NORMAL");
        node.setTaskCount(0);
        node.setLastHeartbeat(LocalDateTime.now());
        node.setCreateTime(LocalDateTime.now());
        node.setUpdateTime(LocalDateTime.now());
        
        nodeRepository.save(node);
        
        return ResponseEntity.ok(Map.<String, Object>of(
            "success", true,
            "message", "节点注册成功",
            "nodeId", node.getNodeId()
        ));
    }
    
    /**
     * 节点心跳
     */
    @Operation(summary = "节点心跳", description = "更新节点心跳状态")
    @PostMapping("/nodes/{nodeId}/heartbeat")
    public ResponseEntity<Map<String, Object>> heartbeat(@PathVariable String nodeId) {
        return nodeSelector.getNode(nodeId)
                .map(node -> {
                    node.setLastHeartbeat(LocalDateTime.now());
                    node.setUpdateTime(LocalDateTime.now());
                    nodeRepository.save(node);
                    
                    return ResponseEntity.ok(Map.<String, Object>of(
                        "success", true,
                        "message", "心跳更新成功"
                    ));
                })
                .orElse(ResponseEntity.notFound().build());
    }
    
    // ==================== 采集任务启动接口 ====================
    
    /**
     * 启动网站采集任务
     * 供采集节点调用，启动网站采集任务
     */
    @Operation(summary = "启动采集任务", description = "启动网站采集任务")
    @PostMapping("/website/start")
    public ResponseEntity<Map<String, Object>> startWebsiteCollect(
            @jakarta.validation.Valid @RequestBody WebsiteStartRequest request) {
        
        log.info("[Slave] 收到采集任务启动请求: user={}, channelCount={}, maxDepth={}, maxPages={}",
                request.getUser(), 
                request.getChannelList().size(),
                request.getMaxDepth(),
                request.getMaxPages());
        
        // 生成执行ID
        String executionId = UUID.randomUUID().toString();
        String taskId = "TASK-" + System.currentTimeMillis();
        
        // 创建执行记录
        TaskExecution execution = new TaskExecution();
        execution.setExecutionId(executionId);
        execution.setTaskId(taskId);
        execution.setTaskName("网站采集任务-" + request.getChannelList().get(0).getMediaCname());
        execution.setTaskType("website");
        execution.setChannelCount(request.getChannelList().size());
        execution.setStatus("PENDING");
        execution.setCreateTime(LocalDateTime.now());
        
        // 保存请求参数
        try {
            execution.setRequestParams(objectMapper.writeValueAsString(request));
            execution.setCollectConfig(objectMapper.writeValueAsString(Map.of(
                "maxDepth", request.getMaxDepth(),
                "maxPages", request.getMaxPages(),
                "authConfig", request.getAuthConfig()
            )));
        } catch (Exception ignored) {}
        
        // 保存采集URLs
        List<String> urls = request.getChannelList().stream()
                .map(WebsiteStartRequest.ChannelInfo::getChannelUrl)
                .collect(Collectors.toList());
        try {
            execution.setCollectUrls(objectMapper.writeValueAsString(urls));
        } catch (Exception ignored) {}
        
        executionRepository.save(execution);
        
        // 记录日志
        executionLogService.info(executionId, taskId, "TASK_START", 
                "开始处理采集任务", Map.of(
                    "channelCount", request.getChannelList().size(),
                    "maxDepth", request.getMaxDepth(),
                    "maxPages", request.getMaxPages()
                ));
        
        try {
            // 选择执行节点
            executionLogService.info(executionId, taskId, "NODE_SELECT", "开始选择执行节点");
            
            Optional<CollectNode> nodeOpt = nodeSelector.selectNode("website");
            if (nodeOpt.isEmpty()) {
                log.error("[Slave] 没有可用节点执行采集任务");
                executionLogService.error(executionId, taskId, "ERROR", "没有可用节点");
                updateExecutionFailed(execution, "没有可用节点", null);
                return ResponseEntity.ok(Map.<String, Object>of(
                    "success", false,
                    "message", "没有可用节点",
                    "executionId", executionId
                ));
            }
            
            CollectNode node = nodeOpt.get();
            executionLogService.info(executionId, taskId, "NODE_SELECT", 
                    "选择节点成功", Map.of(
                        "nodeId", node.getNodeId(),
                        "ip", node.getIp()
                    ), node.getNodeId());
            
            // 更新执行记录
            execution.setNodeId(node.getNodeId());
            execution.setNodeIp(node.getIp());
            execution.setStatus("RUNNING");
            execution.setStartTime(LocalDateTime.now());
            executionRepository.save(execution);
            
            // 更新节点任务数
            nodeSelector.incrementTaskCount(node.getNodeId());
            
            // 构建采集请求
            CollectTaskRequest collectRequest = buildCollectRequest(executionId, taskId, request);
            executionLogService.info(executionId, taskId, "REQUEST_BUILD", 
                    "构建采集请求完成", Map.of(
                        "urls", collectRequest.getUrls(),
                        "config", collectRequest.getConfig()
                    ));
            
            // 发送到采集引擎执行
            executionLogService.info(executionId, taskId, "COLLECT_START", 
                    "发送采集任务到节点", Map.of(
                        "nodeId", node.getNodeId(),
                        "nodeIp", node.getIp()
                    ), node.getNodeId());
            
            CollectTaskResponse response = nodeCommunicator.sendCollectTask(node, collectRequest);
            
            // 处理响应
            executionLogService.info(executionId, taskId, "COLLECT_END", 
                    "采集任务执行完成", Map.of(
                        "status", response.getStatus(),
                        "dataCount", response.getDataCount(),
                        "errorMessage", response.getErrorMessage()
                    ));
            
            if ("SUCCESS".equals(response.getStatus()) || "COMPLETED".equals(response.getStatus())) {
                // 发送采集数据到Kafka
                if (response.getDataList() != null && !response.getDataList().isEmpty()) {
                    int sentCount = sendCollectedData(taskId, executionId, node, response.getDataList());
                    executionLogService.info(executionId, taskId, "DATA_SEND", 
                            "数据发送到Kafka完成", Map.of("sentCount", sentCount));
                }
                
                execution.setStatus("COMPLETED");
                execution.setDataCount(response.getDataCount());
                execution.setSuccessCount(response.getDataCount());
                execution.setMessage("采集完成");
                
                log.info("[Slave] 采集任务执行成功: executionId={}, dataCount={}", 
                        executionId, response.getDataCount());
            } else {
                execution.setStatus("FAILED");
                execution.setMessage(response.getErrorMessage());
                executionLogService.error(executionId, taskId, "ERROR", 
                        "采集任务失败: " + response.getErrorMessage());
                log.error("[Slave] 采集任务执行失败: executionId={}, error={}", 
                        executionId, response.getErrorMessage());
            }
            
            // 计算耗时
            execution.setEndTime(LocalDateTime.now());
            if (execution.getStartTime() != null) {
                execution.setDurationSeconds(
                        Duration.between(execution.getStartTime(), execution.getEndTime()).getSeconds());
            }
            
            // 保存响应结果
            try {
                execution.setResponseResult(objectMapper.writeValueAsString(response));
            } catch (Exception ignored) {}
            
            executionRepository.save(execution);
            
            // 更新节点任务数
            nodeSelector.decrementTaskCount(node.getNodeId());
            
            executionLogService.info(executionId, taskId, "TASK_END", 
                    "任务执行结束", Map.of(
                        "status", execution.getStatus(),
                        "dataCount", execution.getDataCount()
                    ));
            
            return ResponseEntity.ok(Map.<String, Object>of(
                "success", "COMPLETED".equals(execution.getStatus()),
                "message", execution.getMessage(),
                "executionId", executionId,
                "taskId", taskId,
                "status", execution.getStatus(),
                "dataCount", execution.getDataCount() != null ? execution.getDataCount() : 0,
                "duration", execution.getDurationSeconds() != null ? execution.getDurationSeconds() : 0
            ));
            
        } catch (Exception e) {
            log.error("[Slave] 启动采集任务失败: {}", e.getMessage(), e);
            executionLogService.error(executionId, taskId, "ERROR", 
                    "处理任务异常: " + e.getMessage(), Map.of("exception", e.getClass().getName()));
            updateExecutionFailed(execution, e.getMessage(), e);
            
            return ResponseEntity.ok(Map.<String, Object>of(
                "success", false,
                "message", "启动失败: " + e.getMessage(),
                "executionId", executionId
            ));
        }
    }
    
    /**
     * 构建采集请求
     */
    private CollectTaskRequest buildCollectRequest(String executionId, String taskId, 
                                                    WebsiteStartRequest request) {
        CollectTaskRequest collectRequest = new CollectTaskRequest();
        collectRequest.setExecutionId(executionId);
        collectRequest.setTaskId(taskId);
        collectRequest.setTaskName("网站采集任务");
        collectRequest.setTaskType("website");
        
        // 设置采集URLs
        List<String> urls = request.getChannelList().stream()
                .map(WebsiteStartRequest.ChannelInfo::getChannelUrl)
                .collect(Collectors.toList());
        collectRequest.setUrls(urls);
        
        // 设置采集配置
        CollectTaskRequest.CollectConfig config = new CollectTaskRequest.CollectConfig();
        config.setCollectLevel(request.getMaxDepth());
        config.setMaxCount(request.getMaxPages());
        config.setTimeout(300);
        collectRequest.setConfig(config);
        
        // 设置额外配置（认证信息）
        if (request.getAuthConfig() != null) {
            Map<String, Object> extraConfig = new HashMap<>();
            extraConfig.put("authConfig", request.getAuthConfig());
            
            // 添加栏目详情
            List<Map<String, String>> channelDetails = request.getChannelList().stream()
                    .map(ch -> {
                        Map<String, String> detail = new HashMap<>();
                        detail.put("mediaCode", ch.getMediaCode());
                        detail.put("mediaCname", ch.getMediaCname());
                        detail.put("mediaUrl", ch.getMediaUrl());
                        detail.put("channelCode", ch.getChannelCode());
                        detail.put("channelCname", ch.getChannelCname());
                        detail.put("channelUrl", ch.getChannelUrl());
                        return detail;
                    })
                    .collect(Collectors.toList());
            extraConfig.put("channelList", channelDetails);
            
            collectRequest.setExtraConfig(extraConfig);
        }
        
        return collectRequest;
    }
    
    /**
     * 发送采集数据到Kafka
     */
    @SuppressWarnings("unchecked")
    private int sendCollectedData(String taskId, String executionId, CollectNode node, 
                                  List<Map<String, Object>> dataList) {
        int sentCount = 0;
        for (Map<String, Object> data : dataList) {
            try {
                CollectDataMessage dataMessage = new CollectDataMessage();
                dataMessage.setDataId(UUID.randomUUID().toString());
                dataMessage.setTaskId(taskId);
                dataMessage.setExecutionId(executionId);
                dataMessage.setNodeId(node.getNodeId());
                
                dataMessage.setTitle((String) data.get("title"));
                dataMessage.setContent((String) data.get("content"));
                dataMessage.setSource((String) data.get("source"));
                dataMessage.setPlatform("website");
                dataMessage.setUrl((String) data.get("url"));
                dataMessage.setAuthor((String) data.get("author"));
                dataMessage.setMainTab("news");
                dataMessage.setContentType((String) data.get("contentType"));
                
                Object imageUrls = data.get("imageUrls");
                if (imageUrls instanceof List) {
                    dataMessage.setImageUrls((List<String>) imageUrls);
                    dataMessage.setImageCount(((List<?>) imageUrls).size());
                }
                
                Object interaction = data.get("interaction");
                if (interaction instanceof Map) {
                    CollectDataMessage.InteractionData interactionData = new CollectDataMessage.InteractionData();
                    Map<String, Object> interactionMap = (Map<String, Object>) interaction;
                    interactionData.setLikes(getLong(interactionMap, "likes"));
                    interactionData.setComments(getLong(interactionMap, "comments"));
                    interactionData.setShares(getLong(interactionMap, "shares"));
                    interactionData.setViews(getLong(interactionMap, "views"));
                    dataMessage.setInteraction(interactionData);
                }
                
                dataMessage.setCollectTime(LocalDateTime.now());
                
                dataMessageProducer.sendDataMessage(dataMessage);
                sentCount++;
                
            } catch (Exception e) {
                log.error("[Slave] 处理采集数据异常: {}", e.getMessage());
            }
        }
        return sentCount;
    }
    
    private Long getLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return 0L;
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return 0L;
    }
    
    /**
     * 更新执行失败状态
     */
    private void updateExecutionFailed(TaskExecution execution, String errorMessage, Exception e) {
        execution.setStatus("FAILED");
        execution.setMessage(errorMessage);
        execution.setEndTime(LocalDateTime.now());
        if (execution.getStartTime() != null) {
            execution.setDurationSeconds(
                    Duration.between(execution.getStartTime(), execution.getEndTime()).getSeconds());
        }
        if (e != null) {
            execution.setErrorStack(getStackTrace(e));
        }
        executionRepository.save(execution);
    }
    
    private String getStackTrace(Exception e) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        e.printStackTrace(pw);
        return sw.toString();
    }
    
    // ==================== 任务执行相关接口 ====================
    
    /**
     * 获取任务执行记录列表
     */
    @Operation(summary = "获取执行记录列表", description = "获取任务执行记录列表")
    @GetMapping("/executions")
    public ResponseEntity<List<TaskExecution>> getExecutions() {
        List<TaskExecution> executions = executionRepository.findAll();
        return ResponseEntity.ok(executions);
    }
    
    /**
     * 根据任务ID获取执行记录
     */
    @Operation(summary = "根据任务ID获取执行记录", description = "获取指定任务的所有执行记录")
    @GetMapping("/tasks/{taskId}/executions")
    public ResponseEntity<List<TaskExecution>> getTaskExecutions(@PathVariable String taskId) {
        List<TaskExecution> executions = executionRepository.findByTaskIdOrderByCreateTimeDesc(taskId);
        return ResponseEntity.ok(executions);
    }
    
    /**
     * 获取执行详情
     */
    @Operation(summary = "获取执行详情", description = "获取指定执行的详细信息")
    @GetMapping("/executions/{executionId}")
    public ResponseEntity<?> getExecutionDetail(@PathVariable String executionId) {
        TaskExecution execution = executionRepository.findByExecutionId(executionId);
        if (execution == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(execution);
    }
    
    /**
     * 获取执行日志
     */
    @Operation(summary = "获取执行日志", description = "获取指定执行的详细日志")
    @GetMapping("/executions/{executionId}/logs")
    public ResponseEntity<List<TaskExecutionLog>> getExecutionLogs(@PathVariable String executionId) {
        List<TaskExecutionLog> logs = executionLogService.getExecutionLogs(executionId);
        return ResponseEntity.ok(logs);
    }
    
    /**
     * 获取执行错误日志
     */
    @Operation(summary = "获取执行错误日志", description = "获取指定执行的错误日志")
    @GetMapping("/executions/{executionId}/errors")
    public ResponseEntity<List<TaskExecutionLog>> getExecutionErrorLogs(@PathVariable String executionId) {
        List<TaskExecutionLog> errors = executionLogService.getErrorLogs(executionId);
        return ResponseEntity.ok(errors);
    }
    
    /**
     * 获取任务所有日志
     */
    @Operation(summary = "获取任务所有日志", description = "获取指定任务的所有执行日志")
    @GetMapping("/tasks/{taskId}/logs")
    public ResponseEntity<List<TaskExecutionLog>> getTaskLogs(@PathVariable String taskId) {
        List<TaskExecutionLog> logs = executionLogService.getTaskLogs(taskId);
        return ResponseEntity.ok(logs);
    }
    
    /**
     * 获取正在运行的任务
     */
    @Operation(summary = "获取正在运行的任务", description = "获取所有正在运行的任务执行记录")
    @GetMapping("/executions/running")
    public ResponseEntity<List<TaskExecution>> getRunningExecutions() {
        List<TaskExecution> executions = executionRepository.findByStatus("RUNNING");
        return ResponseEntity.ok(executions);
    }
    
    private String truncate(String str, int maxLength) {
        if (str == null) return null;
        return str.length() > maxLength ? str.substring(0, maxLength) + "..." : str;
    }
}
