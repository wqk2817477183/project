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

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {
    
    private final OrganizationRepository organizationRepository;
    private final WebsiteRepository websiteRepository;
    private final SocialAccountRepository socialAccountRepository;
    
    @Override
    @Transactional
    public Organization addOrganization(Organization organization) {
        organization.setStatus(1);
        return organizationRepository.save(organization);
    }
    
    @Override
    @Transactional
    public Organization updateOrganization(Long id, Organization organization) {
        Organization existing = organizationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("组织不存在"));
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
        return organizationRepository.searchOrganizations(keyword, country, type, pageable);
    }
    
    @Override
    public Long countActive() {
        return organizationRepository.countActive();
    }
    
    @Override
    public List<Website> getOrganizationWebsites(Long organizationId) {
        return websiteRepository.findByOwnerId(organizationId);
    }
    
    @Override
    public List<SocialAccount> getOrganizationAccounts(Long organizationId) {
        return socialAccountRepository.findByOwnerIdAndOwnerType(organizationId, "organization");
    }
}
