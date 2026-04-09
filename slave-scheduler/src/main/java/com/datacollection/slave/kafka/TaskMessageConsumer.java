package com.datacollection.slave.kafka;

import com.datacollection.slave.dto.CollectDataMessage;
import com.datacollection.slave.dto.CollectTaskRequest;
import com.datacollection.slave.dto.CollectTaskResponse;
import com.datacollection.slave.dto.TaskExecutionMessage;
import com.datacollection.slave.entity.CollectNode;
import com.datacollection.slave.entity.TaskExecution;
import com.datacollection.slave.kafka.DataMessageProducer;
import com.datacollection.slave.node.NodeCommunicator;
import com.datacollection.slave.node.NodeSelector;
import com.datacollection.slave.repository.TaskExecutionRepository;
import com.datacollection.slave.service.ExecutionLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 任务消息消费者
 * 从Kafka消费任务并分发给采集节点执行
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskMessageConsumer {
    
    private final NodeSelector nodeSelector;
    private final NodeCommunicator nodeCommunicator;
    private final DataMessageProducer dataMessageProducer;
    private final TaskExecutionRepository executionRepository;
    private final ExecutionLogService executionLogService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private static final String TASK_QUEUE_TOPIC = "task-queue";
    
    // 日志类型常量
    private static final String LOG_TASK_START = "TASK_START";
    private static final String LOG_NODE_SELECT = "NODE_SELECT";
    private static final String LOG_REQUEST_BUILD = "REQUEST_BUILD";
    private static final String LOG_COLLECT_START = "COLLECT_START";
    private static final String LOG_COLLECT_END = "COLLECT_END";
    private static final String LOG_DATA_SEND = "DATA_SEND";
    private static final String LOG_TASK_END = "TASK_END";
    private static final String LOG_ERROR = "ERROR";
    
    /**
     * 消费任务消息
     */
    @KafkaListener(
        topics = TASK_QUEUE_TOPIC,
        groupId = "slave-scheduler-group",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeTaskMessage(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {
        log.info("[Slave] 收到任务消息: topic={}, partition={}, offset={}, key={}", 
                record.topic(), record.partition(), record.offset(), record.key());
        
        try {
            // 解析任务消息
            TaskExecutionMessage message = parseMessage(record.value());
            if (message == null) {
                log.error("[Slave] 解析任务消息失败");
                acknowledgment.acknowledge();
                return;
            }
            
            // 记录Kafka信息
            message.setKafkaPartition(record.partition());
            message.setKafkaOffset(record.offset());
            
            // 处理任务
            processTask(message);
            
            // 手动确认消息
            acknowledgment.acknowledge();
            
        } catch (Exception e) {
            log.error("[Slave] 处理任务消息失败: {}", e.getMessage(), e);
            acknowledgment.acknowledge();
        }
    }
    
    /**
     * 解析消息
     */
    @SuppressWarnings("unchecked")
    private TaskExecutionMessage parseMessage(Object value) {
        try {
            if (value instanceof TaskExecutionMessage) {
                return (TaskExecutionMessage) value;
            } else if (value instanceof Map) {
                return objectMapper.convertValue(value, TaskExecutionMessage.class);
            }
            return null;
        } catch (Exception e) {
            log.error("[Slave] 解析消息异常: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 处理任务
     */
    private void processTask(TaskExecutionMessage message) {
        String executionId = message.getExecutionId();
        String taskId = message.getTaskId();
        
        // 记录任务开始日志
        executionLogService.info(executionId, taskId, LOG_TASK_START, 
                "开始处理任务", buildTaskStartDetail(message));
        
        // 创建执行记录
        TaskExecution execution = createExecution(message);
        
        try {
            // 选择节点
            executionLogService.info(executionId, taskId, LOG_NODE_SELECT, "开始选择执行节点");
            
            Optional<CollectNode> nodeOpt = nodeSelector.selectNode(message.getTaskType());
            if (nodeOpt.isEmpty()) {
                log.error("[Slave] 没有可用节点执行任务: taskId={}", taskId);
                executionLogService.error(executionId, taskId, LOG_ERROR, "没有可用节点");
                updateExecutionFailed(execution, "没有可用节点", null);
                return;
            }
            
            CollectNode node = nodeOpt.get();
            executionLogService.info(executionId, taskId, LOG_NODE_SELECT, 
                    "选择节点成功", buildNodeDetail(node), node.getNodeId());
            
            // 更新执行记录
            execution.setNodeId(node.getNodeId());
            execution.setNodeIp(node.getIp());
            execution.setStatus("RUNNING");
            execution.setStartTime(LocalDateTime.now());
            executionRepository.save(execution);
            
            // 更新节点任务数
            nodeSelector.incrementTaskCount(node.getNodeId());
            
            // 构建采集请求
            CollectTaskRequest request = buildCollectRequest(message);
            executionLogService.info(executionId, taskId, LOG_REQUEST_BUILD, 
                    "构建采集请求完成", buildRequestDetail(request));
            
            // 保存请求参数
            try {
                execution.setRequestParams(objectMapper.writeValueAsString(request));
            } catch (Exception ignored) {}
            
            // 发送到采集引擎
            executionLogService.info(executionId, taskId, LOG_COLLECT_START, 
                    "发送采集任务到节点", Map.of(
                            "nodeId", node.getNodeId(),
                            "nodeIp", node.getIp(),
                            "urls", request.getUrls() != null ? request.getUrls().size() : 0
                    ), node.getNodeId());
            
            CollectTaskResponse response = nodeCommunicator.sendCollectTask(node, request);
            
            // 记录采集结束日志
            executionLogService.info(executionId, taskId, LOG_COLLECT_END, 
                    "采集任务执行完成", buildResponseDetail(response));
            
            // 处理响应
            if ("SUCCESS".equals(response.getStatus()) || "COMPLETED".equals(response.getStatus())) {
                // 发送采集数据到Kafka
                if (response.getDataList() != null && !response.getDataList().isEmpty()) {
                    int sentCount = sendCollectedData(message, node, response.getDataList());
                    executionLogService.info(executionId, taskId, LOG_DATA_SEND, 
                            "数据发送到Kafka完成", Map.of("sentCount", sentCount));
                }
                
                execution.setStatus("COMPLETED");
                execution.setDataCount(response.getDataCount());
                execution.setSuccessCount(response.getDataCount());
                execution.setMessage("采集完成");
                executionLogService.info(executionId, taskId, LOG_TASK_END, 
                        "任务执行成功", Map.of(
                                "status", "COMPLETED",
                                "dataCount", response.getDataCount()
                        ));
                log.info("[Slave] 任务执行成功: executionId={}, dataCount={}", 
                        executionId, response.getDataCount());
            } else {
                execution.setStatus("FAILED");
                execution.setMessage(response.getErrorMessage());
                executionLogService.error(executionId, taskId, LOG_ERROR, 
                        "采集任务失败: " + response.getErrorMessage());
                log.error("[Slave] 任务执行失败: executionId={}, error={}", 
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
            
        } catch (Exception e) {
            log.error("[Slave] 处理任务异常: executionId={}, error={}", 
                    executionId, e.getMessage(), e);
            executionLogService.error(executionId, taskId, LOG_ERROR, 
                    "处理任务异常: " + e.getMessage(), Map.of("exception", e.getClass().getName()));
            updateExecutionFailed(execution, e.getMessage(), e);
        }
    }
    
    /**
     * 构建任务开始详情
     */
    private Object buildTaskStartDetail(TaskExecutionMessage message) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("taskId", message.getTaskId());
        detail.put("taskName", message.getTaskName());
        detail.put("taskType", message.getTaskType());
        detail.put("sourceUrls", message.getSourceUrls());
        detail.put("kafkaPartition", message.getKafkaPartition());
        detail.put("kafkaOffset", message.getKafkaOffset());
        return detail;
    }
    
    /**
     * 构建节点详情
     */
    private Object buildNodeDetail(CollectNode node) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("nodeId", node.getNodeId());
        detail.put("ip", node.getIp());
        detail.put("region", node.getRegion());
        detail.put("type", node.getType());
        detail.put("supportedTypes", node.getSupportedTypes());
        return detail;
    }
    
    /**
     * 构建请求详情
     */
    private Object buildRequestDetail(CollectTaskRequest request) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("executionId", request.getExecutionId());
        detail.put("taskId", request.getTaskId());
        detail.put("taskType", request.getTaskType());
        detail.put("urls", request.getUrls());
        detail.put("config", request.getConfig());
        return detail;
    }
    
    /**
     * 构建响应详情
     */
    private Object buildResponseDetail(CollectTaskResponse response) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("executionId", response.getExecutionId());
        detail.put("status", response.getStatus());
        detail.put("dataCount", response.getDataCount());
        detail.put("errorMessage", response.getErrorMessage());
        return detail;
    }
    
    /**
     * 创建执行记录
     */
    private TaskExecution createExecution(TaskExecutionMessage message) {
        TaskExecution execution = new TaskExecution();
        execution.setExecutionId(message.getExecutionId());
        execution.setTaskId(message.getTaskId());
        execution.setTaskName(message.getTaskName());
        execution.setTaskType(message.getTaskType());
        execution.setStatus("PENDING");
        execution.setRetryCount(message.getRetryCount() != null ? message.getRetryCount() : 0);
        execution.setKafkaPartition(message.getKafkaPartition());
        execution.setKafkaOffset(message.getKafkaOffset());
        execution.setScheduleTime(message.getScheduleTime());
        
        // 保存采集URLs
        if (message.getSourceUrls() != null && !message.getSourceUrls().isEmpty()) {
            try {
                execution.setCollectUrls(objectMapper.writeValueAsString(message.getSourceUrls()));
            } catch (Exception ignored) {}
        }
        
        // 保存采集配置
        if (message.getCollectConfig() != null) {
            try {
                execution.setCollectConfig(objectMapper.writeValueAsString(message.getCollectConfig()));
            } catch (Exception ignored) {}
        }
        
        return executionRepository.save(execution);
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
    
    /**
     * 构建采集请求
     */
    private CollectTaskRequest buildCollectRequest(TaskExecutionMessage message) {
        CollectTaskRequest request = new CollectTaskRequest();
        request.setExecutionId(message.getExecutionId());
        request.setTaskId(message.getTaskId());
        request.setTaskType(message.getTaskType());
        request.setUrls(message.getSourceUrls());
        
        CollectTaskRequest.CollectConfig config = new CollectTaskRequest.CollectConfig();
        if (message.getCollectConfig() != null) {
            config.setCollectImages(message.getCollectConfig().getCollectImages());
            config.setCollectVideos(message.getCollectConfig().getCollectVideos());
            config.setCollectComments(message.getCollectConfig().getCollectComments());
            config.setMaxCount(message.getCollectConfig().getMaxCount());
            config.setCollectLevel(message.getCollectConfig().getCollectLevel());
        }
        config.setTimeout(message.getTimeout() != null ? message.getTimeout() : 300);
        request.setConfig(config);
        
        return request;
    }
    
    /**
     * 发送采集数据到Kafka
     */
    @SuppressWarnings("unchecked")
    private int sendCollectedData(TaskExecutionMessage taskMessage, CollectNode node, 
                                  List<Map<String, Object>> dataList) {
        
        int sentCount = 0;
        for (Map<String, Object> data : dataList) {
            try {
                CollectDataMessage dataMessage = new CollectDataMessage();
                dataMessage.setDataId(UUID.randomUUID().toString());
                dataMessage.setTaskId(taskMessage.getTaskId());
                dataMessage.setExecutionId(taskMessage.getExecutionId());
                dataMessage.setNodeId(node.getNodeId());
                
                // 设置数据字段
                dataMessage.setTitle((String) data.get("title"));
                dataMessage.setContent((String) data.get("content"));
                dataMessage.setSource((String) data.get("source"));
                dataMessage.setPlatform(taskMessage.getPlatform());
                dataMessage.setUrl((String) data.get("url"));
                dataMessage.setAuthor((String) data.get("author"));
                dataMessage.setMainTab("website".equals(taskMessage.getTaskType()) ? "news" : "social");
                dataMessage.setContentType((String) data.get("contentType"));
                
                // 处理图片URLs
                Object imageUrls = data.get("imageUrls");
                if (imageUrls instanceof List) {
                    dataMessage.setImageUrls((List<String>) imageUrls);
                    dataMessage.setImageCount(((List<?>) imageUrls).size());
                }
                
                // 处理互动数据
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
                
                // 发送到Kafka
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
}
