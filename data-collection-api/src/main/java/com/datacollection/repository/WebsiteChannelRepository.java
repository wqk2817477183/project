package com.datacollection.repository;

import com.datacollection.entity.WebsiteChannel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface WebsiteChannelRepository extends JpaRepository<WebsiteChannel, Long> {
    
    Optional<WebsiteChannel> findByCode(String code);
    
    boolean existsByCode(String code);
    
    List<WebsiteChannel> findByWebsiteCode(String websiteCode);
    
    void deleteByWebsiteCode(String websiteCode);

    long countByWebsiteCode(String websiteCode);
}
