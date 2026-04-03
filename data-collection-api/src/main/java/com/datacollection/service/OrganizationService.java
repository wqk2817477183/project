package com.datacollection.service;

import com.datacollection.entity.Organization;
import com.datacollection.entity.SocialAccount;
import com.datacollection.entity.Website;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * 组织服务接口
 */
public interface OrganizationService {
    
    /**
     * 添加组织
     */
    Organization addOrganization(Organization organization);
    
    /**
     * 更新组织
     */
    Organization updateOrganization(Long id, Organization organization);
    
    /**
     * 删除组织
     */
    void deleteOrganization(Long id);
    
    /**
     * 获取组织详情
     */
    Organization getOrganizationById(Long id);
    
    /**
     * 搜索组织
     */
    Page<Organization> searchOrganizations(String keyword, String country, String type, int page, int size);
    
    /**
     * 获取活跃组织数量
     */
    Long countActive();
    
    /**
     * 获取组织关联的网站
     */
    List<Website> getOrganizationWebsites(Long organizationId);
    
    /**
     * 获取组织关联的社交账号
     */
    List<SocialAccount> getOrganizationAccounts(Long organizationId);
}
