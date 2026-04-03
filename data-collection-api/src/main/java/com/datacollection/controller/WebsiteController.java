package com.datacollection.controller;

import com.datacollection.dto.*;
import com.datacollection.entity.Website;
import com.datacollection.entity.WebsiteChannel;
import com.datacollection.service.WebsiteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 网站信源控制器
 */
@Tag(name = "网站信源管理", description = "网站信源的增删改查、批量导入等接口")
@RestController
@RequestMapping("/sources/websites")
@RequiredArgsConstructor
public class WebsiteController {
    
    private final WebsiteService websiteService;
    
    @Operation(summary = "添加网站")
    @PostMapping
    public ApiResponse<Website> addWebsite(@RequestBody Website website) {
        return ApiResponse.success("网站添加成功", websiteService.addWebsite(website));
    }
    
    @Operation(summary = "批量导入网站")
    @PostMapping("/batch")
    public ApiResponse<Void> batchImport(@RequestBody List<Website> websites) {
        websiteService.batchImport(websites);
        return ApiResponse.success("批量导入成功");
    }
    
    @Operation(summary = "更新网站")
    @PutMapping("/{id}")
    public ApiResponse<Website> updateWebsite(@PathVariable Long id, @RequestBody Website website) {
        return ApiResponse.success("网站更新成功", websiteService.updateWebsite(id, website));
    }
    
    @Operation(summary = "删除网站")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteWebsite(@PathVariable Long id) {
        websiteService.deleteWebsite(id);
        return ApiResponse.success("网站删除成功");
    }
    
    @Operation(summary = "获取网站详情")
    @GetMapping("/{id}")
    public ApiResponse<Website> getWebsite(@PathVariable Long id) {
        return ApiResponse.success(websiteService.getWebsiteById(id));
    }
    
    @Operation(summary = "搜索网站")
    @GetMapping("/search")
    public ApiResponse<Page<Website>> searchWebsites(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String sourceType,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.success(websiteService.searchWebsites(keyword, language, domain, sourceType, page, pageSize));
    }
    
    @Operation(summary = "获取网站数量")
    @GetMapping("/count")
    public ApiResponse<Long> countWebsites() {
        return ApiResponse.success(websiteService.countActive());
    }
    
    @Operation(summary = "获取网站栏目列表")
    @GetMapping("/{id}/channels")
    public ApiResponse<List<WebsiteChannel>> getWebsiteChannels(@PathVariable Long id) {
        return ApiResponse.success(websiteService.getWebsiteChannels(id));
    }
    
    @Operation(summary = "添加网站栏目")
    @PostMapping("/{id}/channels")
    public ApiResponse<WebsiteChannel> addChannel(@PathVariable Long id, @RequestBody WebsiteChannel channel) {
        return ApiResponse.success("栏目添加成功", websiteService.addChannel(id, channel));
    }
    
    @Operation(summary = "更新网站栏目")
    @PutMapping("/{id}/channels/{channelId}")
    public ApiResponse<WebsiteChannel> updateChannel(
            @PathVariable Long id,
            @PathVariable Long channelId,
            @RequestBody WebsiteChannel channel) {
        return ApiResponse.success("栏目更新成功", websiteService.updateChannel(id, channelId, channel));
    }
    
    @Operation(summary = "删除网站栏目")
    @DeleteMapping("/{id}/channels/{channelId}")
    public ApiResponse<Void> deleteChannel(@PathVariable Long id, @PathVariable Long channelId) {
        websiteService.deleteChannel(id, channelId);
        return ApiResponse.success("栏目删除成功");
    }
}
