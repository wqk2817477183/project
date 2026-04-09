package com.datacollection.service.impl;

import com.datacollection.entity.Person;
import com.datacollection.entity.SocialAccount;
import com.datacollection.entity.Website;
import com.datacollection.repository.PersonRepository;
import com.datacollection.repository.SocialAccountRepository;
import com.datacollection.repository.WebsiteRepository;
import com.datacollection.service.PersonService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PersonServiceImpl implements PersonService {
    
    private final PersonRepository personRepository;
    private final WebsiteRepository websiteRepository;
    private final SocialAccountRepository socialAccountRepository;
    
    @Override
    @Transactional
    public Person addPerson(Person person) {
        person.setStatus(1);
        person.setCode(UUID.randomUUID().toString());
        return personRepository.save(person);
    }
    
    @Override
    @Transactional
    public Person updatePerson(Long id, Person person) {
        Person existing = personRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("人物不存在"));
        person.setId(id);
        return personRepository.save(person);
    }
    
    @Override
    @Transactional
    public void deletePerson(Long id) {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("人物不存在"));
        person.setStatus(0);
        personRepository.save(person);
    }
    
    @Override
    public Person getPersonById(Long id) {
        return personRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("人物不存在"));
    }
    
    @Override
    public Page<Person> searchPersons(String keyword, String country, String role, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Person> people = personRepository.searchPersons(keyword, country, role, pageable);
        for (Person person : people) {
            List<Website> websites = new ArrayList<>();
            if (person.getWebsiteCode() != null){
                String[] split = person.getWebsiteCode().split(",");
                for (String code : split) {
                    Website website = websiteRepository.findByCode(code);
                    if (website != null) {
                        websites.add(website);
                    }
                }
            }
            List<SocialAccount> socialAccounts = new ArrayList<>();

            if (person.getAccountCode() != null){
                String[] split1 = person.getAccountCode().split(",");
                for (String code : split1) {
                    SocialAccount socialAccount = socialAccountRepository.findByCode(code);
                    if (socialAccount != null) {
                        socialAccounts.add(socialAccount);
                    }
                }
            }
            person.setWebsites(websites);
            person.setSocialAccounts(socialAccounts);
        }
        return people;
    }
    
    @Override
    public Long countActive() {
        return personRepository.countActive();
    }
    
    @Override
    public List<Website> getPersonWebsites(String Code) {
        return websiteRepository.findByOwnerCode(Code);
    }
    
    @Override
    public List<SocialAccount> getPersonAccounts(String Code) {
        return socialAccountRepository.findByOwnerCodeAndOwnerType(Code, "person");
    }
}
