package com.rj.esqueleto.DBContext;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

@Configuration
public class JPAConfig {
    private static final List<String> DEFAULT_ENTITY_PACKAGES = List.of("com.rj.esqueleto");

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
    private final Map<String, EntityManagerFactory> emfCache = new ConcurrentHashMap<>();
    private final AtomicInteger poolCounter = new AtomicInteger(1);

    private List<String> resolvePackages(List<String> packagesToScan) {
        return (packagesToScan == null || packagesToScan.isEmpty()) ? DEFAULT_ENTITY_PACKAGES : packagesToScan;
    }

    private String buildCacheKey(String target, List<String> packages) {
        return target + ":" + String.join(",", packages);
    }

    private EntityManagerFactory buildEntityManager(String poolKey, String url, String user, String pass, String driver, int maxPoolSize,List<String> packagesToScan){
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url != null ? url : defaultUrl);
        config.setUsername(user != null ? user : defaultUser);
        config.setPassword(pass != null ? pass : defaultPassword);
        config.setDriverClassName(driver != null ? driver : defaultDriver);
        config.setMaximumPoolSize(maxPoolSize); 
        config.setPoolName("HikariPool-"+poolKey+"-"+poolCounter.getAndIncrement());

        DataSource dataSource = new HikariDataSource(config);
        LocalContainerEntityManagerFactoryBean emfb = new LocalContainerEntityManagerFactoryBean();
        emfb.setDataSource(dataSource);
        emfb.setPackagesToScan(packagesToScan.toArray(new String[0]));
        emfb.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties props = new Properties();
        props.setProperty("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        emfb.setJpaProperties(props);
        emfb.afterPropertiesSet();

        return emfb.getObject();
    }

    @Bean
    @Primary
    public EntityManagerFactory entityManagerFactory() {
        List<String> packages = resolvePackages(DEFAULT_ENTITY_PACKAGES);
        String cacheKey = buildCacheKey("default", packages);
        EntityManagerFactory emf = emfCache.computeIfAbsent(cacheKey, key -> 
            buildEntityManager("default", defaultUrl, defaultUser, defaultPassword, defaultDriver, 20, packages)
        ); 
        return emf;
    }
   
    @Bean
    @Primary
    public EntityManager entityManager(EntityManagerFactory emf) {
        return emf.createEntityManager();
    }

    /* // -> Método específico para obtener un EntityManager con configuración personalizada
        *Abajo tenemos que usamos defaultDriver sinembargo podemos usar otro driver dependiendo el     
    */
    public EntityManager getEntityManagerForHistorical(List<String> packagesToScan) {
        if (ds1Url == null || ds1User == null || ds1Pass == null) throw new IllegalStateException("La BD historical no está configurada.");
        String driveToUse = (ds1Driver != null && !ds1Driver.isBlank()) ? ds1Driver : defaultDriver;
        List<String> packages = resolvePackages(packagesToScan);
        String cacheKey = buildCacheKey("historical", packages);
        EntityManagerFactory emf = emfCache.computeIfAbsent(cacheKey, key -> 
            buildEntityManager("historical",ds1Url, ds1User, ds1Pass, driveToUse, 5, packages)
        );
        return emf.createEntityManager();
    }

    public EntityManager getEntityManagerForAudit(List<String> packagesToScan) {
        if (ds2Url == null || ds2User == null || ds2Pass == null) throw new IllegalStateException("La BD audit no está configurada.");
        String driveToUse = (ds2Driver != null && !ds2Driver.isBlank()) ? ds2Driver : defaultDriver;
        List<String> packages = resolvePackages(packagesToScan);
        String cacheKey = buildCacheKey("audit", packages);
        EntityManagerFactory emf = emfCache.computeIfAbsent(cacheKey, key -> 
            buildEntityManager("audit", ds2Url, ds2User, ds2Pass, driveToUse, 5, packages)
        );
        return emf.createEntityManager();
    }

    @PreDestroy
    public void closeEntityManagerFactories() {
        emfCache.forEach((key, emf) -> {
            if (emf != null && emf.isOpen()) {
                emf.close();
            }
        });
        emfCache.clear();
    }

}
