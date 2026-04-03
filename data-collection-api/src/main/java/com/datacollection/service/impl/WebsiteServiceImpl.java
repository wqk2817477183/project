package com.datacollection.service.impl;

import com.datacollection.dto.*;
import com.datacollection.entity.Website;
import com.datacollection.entity.WebsiteChannel;
import com.datacollection.repository.WebsiteChannelRepository;
import com.datacollection.repository.WebsiteRepository;
import com.datacollection.service.WebsiteService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WebsiteServiceImpl implements WebsiteService {
    
    private final WebsiteRepository websiteRepository;
    private final WebsiteChannelRepository websiteChannelRepository;
    
    @Override
    @Transactional
    public Website addWebsite(Website website) {
        if (websiteRepository.findByUrl(website.getUrl()).isPresent()) {
            throw new RuntimeException("网站URL已存在");
        }
        website.setVersion(1);
        website.setStatus(1);
        return websiteRepository.save(website);
    }
    
    @Override
    @Transactional
    public void batchImport(List<Website> websites) {
        for (Website website : websites) {
            if (websiteRepository.findByUrl(website.getUrl()).isEmpty()) {
                website.setVersion(1);
                website.setStatus(1);
                websiteRepository.save(website);
            }
        }
    }
    
    @Override
    @Transactional
    public Website updateWebsite(Long id, Website website) {
        Website existing = websiteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("网站不存在"));
        website.setId(id);
        return websiteRepository.save(website);
    }
    
    @Override
    @Transactional
    public void deleteWebsite(Long id) {
        Website website = websiteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("网站不存在"));
        website.setStatus(0);
        websiteRepository.save(website);
    }
    
    @Override
    public Website getWebsiteById(Long id) {
        return websiteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("网站不存在"));
    }
    
    @Override
    public Page<Website> searchWebsites(String keyword, String language, String domain, String sourceType, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Website> websites = websiteRepository.searchWebsites(keyword, language, domain, sourceType, pageable);
        for (Website website : websites) {
            List<WebsiteChannel> byWebsiteId = websiteChannelRepository.findByWebsiteId(website.getId());
            website.setWebsiteChannels(byWebsiteId);
        }
        return websites;
    }
    
    @Override
    public Long countActive() {
        return websiteRepository.countActive();
    }
    
    @Override
    public List<WebsiteChannel> getWebsiteChannels(Long websiteId) {
        return websiteChannelRepository.findByWebsiteId(websiteId);
    }
    
    @Override
    @Transactional
    public WebsiteChannel addChannel(Long websiteId, WebsiteChannel channel) {
        websiteRepository.findById(websiteId)
                .orElseThrow(() -> new RuntimeException("网站不存在"));
        channel.setWebsiteId(websiteId);
        channel.setStatus(1);
        return websiteChannelRepository.save(channel);
    }
    
    @Override
    @Transactional
    public WebsiteChannel updateChannel(Long websiteId, Long channelId, WebsiteChannel channel) {
        WebsiteChannel existing = websiteChannelRepository.findById(channelId)
                .orElseThrow(() -> new RuntimeException("栏目不存在"));
        if (!existing.getWebsiteId().equals(websiteId)) {
            throw new RuntimeException("栏目不属于该网站");
        }
        channel.setId(channelId);
        channel.setWebsiteId(websiteId);
        return websiteChannelRepository.save(channel);
    }
    
    @Override
    @Transactional
    public void deleteChannel(Long websiteId, Long channelId) {
        WebsiteChannel channel = websiteChannelRepository.findById(channelId)
                .orElseThrow(() -> new RuntimeException("栏目不存在"));
        if (!channel.getWebsiteId().equals(websiteId)) {
            throw new RuntimeException("栏目不属于该网站");
        }
        channel.setStatus(0);
        websiteChannelRepository.save(channel);
    }
}
