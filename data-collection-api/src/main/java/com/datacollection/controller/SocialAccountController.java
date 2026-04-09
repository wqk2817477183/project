package com.datacollection.controller;

import com.datacollection.dto.ApiResponse;
import com.datacollection.entity.SocialAccount;
import com.datacollection.service.SocialAccountService;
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
 * 社交账号控制器
 */
@Tag(name = "社交账号管理", description = "社交账号的增删改查、批量导入等接口")
@RestController
@RequestMapping("/sources/social")
@RequiredArgsConstructor
public class SocialAccountController {
    
    private final SocialAccountService socialAccountService;
    
    @Operation(summary = "添加账号")
    @PostMapping
    public ApiResponse<SocialAccount> addAccount(@RequestBody SocialAccount account) {
        return ApiResponse.success("账号添加成功", socialAccountService.addAccount(account));
    }
    
    @Operation(summary = "批量导入账号")
    @PostMapping("/batch")
    public ApiResponse<Void> batchImport(@RequestBody List<SocialAccount> accounts) {
        socialAccountService.batchImport(accounts);
        return ApiResponse.success("批量导入成功");
    }
    
    @Operation(summary = "文件批量导入账号")
    @PostMapping("/batch/file")
    public ApiResponse<Void> batchImportFromFile(@RequestParam("file") MultipartFile file) {
        try {
            List<SocialAccount> accounts;
            
            if (FileParserUtil.isCsvFile(file)) {
                accounts = FileParserUtil.parseCsvToSocialAccounts(file);
            } else if (FileParserUtil.isExcelFile(file)) {
                accounts = FileParserUtil.parseExcelToSocialAccounts(file);
            } else {
                return ApiResponse.error("不支持的文件格式，仅支持CSV和Excel文件");
            }
            
            if (accounts.isEmpty()) {
                return ApiResponse.error("文件中没有有效数据");
            }
            
            socialAccountService.batchImport(accounts);
            return ApiResponse.success("成功导入 " + accounts.size() + " 条账号数据");
        } catch (Exception e) {
            return ApiResponse.error("文件导入失败：" + e.getMessage());
        }
    }
    
    @Operation(summary = "下载导入模板")
    @GetMapping("/template")
    public ResponseEntity<Resource> downloadTemplate() throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            Sheet sheet = workbook.createSheet("社交账号导入模板");
            
            // 表头
            Row headerRow = sheet.createRow(0);
            String[] headers = {"平台", "账号URL", "账号ID", "账号名称", "显示名称", "所属组织编码", "所属名称", "所属类型", "领域", "状态", "备注"};
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }
            
            // 示例数据
            String[][] sampleData = {
                {"Twitter", "https://twitter.com/example", "example_account", "Example Account", "示例账号", "ORG001", "示例组织", "organization", "政治", "1", "Twitter官方账号"},
                {"Facebook", "https://www.facebook.com/example", "example_fb", "Example FB Page", "示例Facebook页面", "ORG002", "示例媒体", "organization", "财经", "1", "Facebook官方页面"},
                {"Instagram", "https://www.instagram.com/example", "example_ig", "Example IG", "示例Instagram账号", "ORG003", "示例公司", "organization", "社会", "1", "Instagram官方账号"},
                {"YouTube", "https://www.youtube.com/@example", "example_yt", "Example Channel", "示例YouTube频道", "ORG004", "示例机构", "organization", "文化", "1", "YouTube官方频道"},
                {"TikTok", "https://www.tiktok.com/@example", "example_tt", "Example TikTok", "示例TikTok账号", "ORG005", "示例集团", "organization", "综合", "1", "TikTok官方账号"}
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
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=social_account_template.xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .contentLength(bytes.length)
                    .body(new ByteArrayResource(bytes));
        }
    }
    
    @Operation(summary = "更新账号")
    @PutMapping("/{id}")
    public ApiResponse<SocialAccount> updateAccount(@PathVariable Long id, @RequestBody SocialAccount account) {
        return ApiResponse.success("账号更新成功", socialAccountService.updateAccount(id, account));
    }
    
    @Operation(summary = "删除账号")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteAccount(@PathVariable Long id) {
        socialAccountService.deleteAccount(id);
        return ApiResponse.success("账号删除成功");
    }
    
    @Operation(summary = "获取账号详情")
    @GetMapping("/{id}")
    public ApiResponse<SocialAccount> getAccount(@PathVariable Long id) {
        return ApiResponse.success(socialAccountService.getAccountById(id));
    }
    
    @Operation(summary = "搜索账号")
    @GetMapping("/search")
    public ApiResponse<Page<SocialAccount>> searchAccounts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String domain,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(socialAccountService.searchAccounts(keyword, platform, domain, page, size));
    }
    
    @Operation(summary = "按平台获取账号")
    @GetMapping("/platform/{platform}")
    public ApiResponse<List<SocialAccount>> getByPlatform(@PathVariable String platform) {
        return ApiResponse.success(socialAccountService.getAccountsByPlatform(platform));
    }
    
    @Operation(summary = "获取账号数量")
    @GetMapping("/count")
    public ApiResponse<Long> countAccounts() {
        return ApiResponse.success(socialAccountService.countActive());
    }
}
