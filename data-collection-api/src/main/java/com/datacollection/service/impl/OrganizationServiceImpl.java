package com.datacollection.service.impl;

import com.datacollection.entity.Organization;
import com.datacollection.entity.SocialAccount;
import com.datacollection.entity.Website;
import com.datacollection.repository.OrganizationRepository;
import com.datacollection.repository.SocialAccountRepository;
import com.datacollection.repository.WebsiteRepository;
import com.datacollection.service.OrganizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {
    
    private final OrganizationRepository organizationRepository;
    private final WebsiteRepository websiteRepository;
    private final SocialAccountRepository socialAccountRepository;
    
    @Override
    @Transactional
    public Organization addOrganization(Organization organization) {
        organization.setCode(UUID.randomUUID().toString());
        organization.setStatus(1);
        return organizationRepository.save(organization);
    }
    
    @Override
    @Transactional
    public Organization updateOrganization(Long id, Organization organization) {
        Organization existing = organizationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
        if (!existing.getCode().equals(organization.getCode()) 
                && organizationRepository.existsByCode(organization.getCode())) {
            throw new RuntimeException("组织编码已存在: " + organization.getCode());
        }
        organization.setId(id);
        return organizationRepository.save(organization);
    }
    
    @Override
    @Transactional
    public void deleteOrganization(Long id) {
        Organization organization = organizationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
        organization.setStatus(0);
        organizationRepository.save(organization);
    }
    
    @Override
    public Organization getOrganizationById(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
    }
    
    @Override
    public Page<Organization> searchOrganizations(String keyword, String country, String type, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Organization> organizations = organizationRepository.searchOrganizations(keyword, country, type, pageable);
        organizations.getContent().forEach(organization -> {
            List<Website> websites = new ArrayList<>();
            if (organization.getWebsiteCode() != null){
                String[] split = organization.getWebsiteCode().split(",");
                for (String code : split) {
                    Website website = websiteRepository.findByCode(code);
                    if (website != null) {
                        websites.add(website);
                    }
                }
            }
            List<SocialAccount> socialAccounts = new ArrayList<>();

            if (organization.getAccountCode() != null){
                String[] split1 = organization.getAccountCode().split(",");
                for (String code : split1) {
                    SocialAccount socialAccount = socialAccountRepository.findByCode(code);
                    if (socialAccount != null) {
                        socialAccounts.add(socialAccount);
                    }
                }
            }
            organization.setWebsites(websites);
            organization.setSocialAccounts(socialAccounts);
        });
        return organizations;
    }
    
    @Override
    public Long countActive() {
        return organizationRepository.countActive();
    }
    
    @Override
    public List<Website> getOrganizationWebsites(Long organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
        return websiteRepository.findByOwnerCode(organization.getCode());
    }
    
    @Override
    public List<SocialAccount> getOrganizationAccounts(Long organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
        return socialAccountRepository.findByOwnerCodeAndOwnerType(organization.getCode(), "organization");
    }
}
