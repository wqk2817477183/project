package com.datacollection.controller;

import com.datacollection.dto.*;
import com.datacollection.entity.Website;
import com.datacollection.entity.WebsiteChannel;
import com.datacollection.service.WebsiteService;
import com.datacollection.util.FileParserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
    
    @Operation(summary = "文件批量导入网站")
    @PostMapping("/batch/file")
    public ApiResponse<Void> batchImportFromFile(@RequestParam("file") MultipartFile file) {
        try {
            List<Website> websites;
            
            if (FileParserUtil.isCsvFile(file)) {
                websites = FileParserUtil.parseCsvToWebsites(file);
            } else if (FileParserUtil.isExcelFile(file)) {
                websites = FileParserUtil.parseExcelToWebsites(file);
            } else {
                return ApiResponse.error("不支持的文件格式，仅支持CSV和Excel文件");
            }
            
            if (websites.isEmpty()) {
                return ApiResponse.error("文件中没有有效数据");
            }
            
            websiteService.batchImport(websites);
            return ApiResponse.success("成功导入 " + websites.size() + " 条网站数据");
        } catch (Exception e) {
            return ApiResponse.error("文件导入失败：" + e.getMessage());
        }
    }
    
    @Operation(summary = "下载导入模板")
    @GetMapping("/template")
    public ResponseEntity<Resource> downloadTemplate() throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            Sheet sheet = workbook.createSheet("网站导入模板");
            
            // 表头
            Row headerRow = sheet.createRow(0);
            String[] headers = {"网站URL", "中文名称", "英文名称", "原文名称", "语言", "类型", "领域", "所属组织编码", "所属名称", "信源类型", "状态", "备注"};
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }
            
            // 示例数据
            String[][] sampleData = {
                {"https://www.example.com", "示例网站", "Example Website", "Example Site", "zh", "新闻", "政治", "ORG001", "示例组织", "官方媒体", "1", "示例新闻网站"},
                {"https://www.bbc.com", "BBC新闻", "BBC News", "BBC", "en", "新闻", "综合", "ORG002", "BBC", "国际媒体", "1", "BBC官方网站"},
                {"https://www.cnn.com", "CNN新闻", "CNN News", "CNN", "en", "新闻", "综合", "ORG003", "CNN", "国际媒体", "1", "CNN官方网站"},
                {"https://news.sina.com.cn", "新浪新闻", "Sina News", "新浪新闻", "zh", "新闻", "综合", "ORG004", "新浪", "商业媒体", "1", "新浪新闻官网"},
                {"https://www.reuters.com", "路透社", "Reuters", "Reuters", "en", "新闻", "财经", "ORG005", "Reuters", "国际媒体", "1", "路透社官网"}
            };
            
            for (int i = 0; i < sampleData.length; i++) {
                Row dataRow = sheet.createRow(i + 1);
                for (int j = 0; j < sampleData[i].length; j++) {
                    dataRow.createCell(j).setCellValue(sampleData[i][j]);
                }
            }
            
            workbook.write(outputStream);
            byte[] bytes = outputStream.toByteArray();
            
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=website_template.xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .contentLength(bytes.length)
                    .body(new ByteArrayResource(bytes));
        }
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
