package com.rj.esqueleto.DBContext;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;

@Configuration
public class JDBCConfig {
    @Value("${spring.datasource.url}")
    private String defaultUrl;
    @Value("${spring.datasource.username}")
    private String defaultUser;
    @Value("${spring.datasource.password}")
    private String defaultPassword;
    @Value("${spring.datasource.driver-class-name}")
    private String defaultDriver;
    //#region -> This region catch all propreties for x databases to managment EntityManager
    @Value("${spring.datasource1.url:#{null}}")
    private String ds1Url;
    @Value("${spring.datasource1.username:#{null}}")
    private String ds1User;
    @Value("${spring.datasource1.password:#{null}}")
    private String ds1Pass;
    @Value("${spring.datasource1.driver-class-name:#{null}}")
    private String ds1Driver;

    @Value("${spring.datasource2.url:#{null}}")
    private String ds2Url;
    @Value("${spring.datasource2.username:#{null}}")
    private String ds2User;
    @Value("${spring.datasource2.password:#{null}}")
    private String ds2Pass;
    @Value("${spring.datasource2.driver-class-name:#{null}}")
    private String ds2Driver;
    //#endregion

    private final Map<String, HikariDataSource> dataSourceCache = new ConcurrentHashMap<>();

    private HikariDataSource getOrCreatePool(String key, String url, String user, String pass, String driver) {
        return dataSourceCache.computeIfAbsent(key, k -> {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(url != null ? url : defaultUrl);
            config.setUsername(user != null ? user : defaultUser);
            config.setPassword(pass != null ? pass : defaultPassword);
            config.setDriverClassName(driver != null ? driver : defaultDriver);
            config.setMaximumPoolSize(15);
            config.setPoolName("HikariPool-" + k);
            return new HikariDataSource(config);
        });
    }
    //here last method to create a DataSource
    /* public DataSource createDataSource(String url, String user, String pass, String driver){
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url != null ? url : defaultUrl);
        config.setUsername(user != null ? user : defaultUser);
        config.setPassword(pass != null ? pass : defaultPassword);
        config.setDriverClassName(driver != null ? driver : defaultDriver);
        config.setMaximumPoolSize(15);
        return new HikariDataSource(config);
    } */

    @Bean
    @Primary
    public DataSource dataSource() {
        return getOrCreatePool("default", null, null, null, null);
    }
    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    public DataSource AuditdataSource() {
        if (ds1Url == null || ds1User == null || ds1Pass == null) {
            throw new IllegalArgumentException("Base de datos de auditoría no está configurada.");
        }
        String driveToUse = (ds1Driver != null && !ds1Driver.isBlank()) ? ds1Driver : defaultDriver;
        return getOrCreatePool("audit", ds1Url, ds1User, ds1Pass,driveToUse);
    }

    public DataSource ReportingdataSource() {
        if (ds2Url == null || ds2User == null || ds2Pass == null) {
            throw new IllegalArgumentException("Base de datos de reportes no está configurada.");
        }
        String driveToUse = (ds2Driver != null && !ds2Driver.isBlank()) ? ds2Driver : defaultDriver;
        return getOrCreatePool("reporting", ds2Url, ds2User, ds2Pass, driveToUse);
    }

    public DataSource getDefaultDataSource() {
        return getOrCreatePool("default", null, null, null, null);
    }

    public JdbcTemplate getJdbcTemplateForDefault() {
        return new JdbcTemplate(getDefaultDataSource());
    }

    public JdbcTemplate getJdbcTemplateForAudit() {
        return new JdbcTemplate(AuditdataSource());
    }
    
    public JdbcTemplate getJdbcTemplateForReporting() {
        return new JdbcTemplate(ReportingdataSource());
    }

    @PreDestroy
    public void closePools() {
        dataSourceCache.values().forEach(HikariDataSource::close);
    }
}
