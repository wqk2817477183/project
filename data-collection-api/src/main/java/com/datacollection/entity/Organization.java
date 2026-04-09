package com.datacollection.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 组织实体
 */
@Data
@Entity
@Table(name = "source_organization")
public class Organization {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "code", length = 50, unique = true, nullable = false)
    private String code;
    
    @Column(name = "name_cn", length = 100)
    private String nameCn;
    
    @Column(name = "name_en", length = 100)
    private String nameEn;
    
    @Column(name = "name_origin", length = 100)
    private String nameOrigin;
    
    @Column(name = "short_name", length = 50)
    private String shortName;
    
    @Column(length = 50)
    private String country;
    
    @Column(length = 30)
    private String type;
    
    @Column(length = 50)
    private String industry;
    
    @Column(length = 255)
    private String website;
    
    @Column(columnDefinition = "TEXT")
    private String tags;
    
    @Column(name = "website_count")
    private Integer websiteCount = 0;
    
    @Column(name = "account_count")
    private Integer accountCount = 0;
    
    @Column(nullable = false)
    private Integer status = 1;
    
    @Column(name = "create_time")
    private LocalDateTime createTime;
    
    @Column(name = "update_time")
    private LocalDateTime updateTime;
    
    @Column(columnDefinition = "TEXT")
    private String remark;


    @Column(name = "website_code")
    private String websiteCode;

    @Column(name = "account_code")
    private String accountCode;


    @Transient
    private List<Website> websites;


    @Transient
    private List<SocialAccount> socialAccounts;
    
    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
    }
}
