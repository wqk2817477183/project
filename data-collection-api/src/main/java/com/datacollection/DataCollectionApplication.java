package com.datacollection;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * 开源数据采集系统主启动类
 * 
 * @author DataCollection Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableScheduling
@Slf4j
public class DataCollectionApplication {
    
    public static void main(String[] args) throws UnknownHostException {
        ConfigurableApplicationContext run = SpringApplication.run(DataCollectionApplication.class, args);
        Environment env = run.getEnvironment();
        String ip = InetAddress.getLocalHost().getHostAddress();
        String port = env.getProperty("server.port");
        String contextPath = env.getProperty("server.servlet.context-path", "");
        log.info("\n----------------------------------------------------------\n\t" +
                "Application DataCollection is running! Access URLs:\n\t" +
                "Local: \t\thttp://localhost:" + port + contextPath + "/\n\t" +
                "External: \thttp://" + ip + ":" + port + contextPath + "/\n\t" +
                "Swagger文档: \thttp://" + ip + ":" + port + contextPath + "/swagger-ui.html\n" +
                "----------------------------------------------------------");
    }
}
