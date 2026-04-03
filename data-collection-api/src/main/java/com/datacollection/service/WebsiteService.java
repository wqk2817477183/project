package com.datacollection.service;

import com.datacollection.dto.*;
import com.datacollection.entity.Website;
import com.datacollection.entity.WebsiteChannel;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 网站信源服务接口
 */
public interface WebsiteService {
    
    /**
     * 添加网站
     */
    Website addWebsite(Website website);
    
    /**
     * 批量导入网站
     */
    void batchImport(List<Website> websites);
    
    /**
     * 更新网站
     */
    Website updateWebsite(Long id, Website website);
    
    /**
     * 删除网站
     */
    void deleteWebsite(Long id);
    
    /**
     * 获取网站详情
     */
    Website getWebsiteById(Long id);
    
    /**
     * 搜索网站
     */
    Page<Website> searchWebsites(String keyword, String language, String domain, String sourceType, int page, int size);
    
    /**
     * 获取网站统计
     */
    Long countActive();
    
    /**
     * 获取网站栏目列表
     */
    List<WebsiteChannel> getWebsiteChannels(Long websiteId);
    
    /**
     * 添加网站栏目
     */
    WebsiteChannel addChannel(Long websiteId, WebsiteChannel channel);
    
    /**
     * 更新网站栏目
     */
    WebsiteChannel updateChannel(Long websiteId, Long channelId, WebsiteChannel channel);
    
    /**
     * 删除网站栏目
     */
    void deleteChannel(Long websiteId, Long channelId);
}
