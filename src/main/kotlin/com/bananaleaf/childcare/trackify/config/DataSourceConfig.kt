package com.bananaleaf.childcare.trackify.config

import org.apache.ibatis.session.SqlSessionFactory
import org.mybatis.spring.SqlSessionFactoryBean
import org.mybatis.spring.annotation.MapperScan
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.Resource
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import javax.sql.DataSource
import com.zaxxer.hikari.HikariDataSource
import org.springframework.core.io.support.PathMatchingResourcePatternResolver
import org.springframework.context.annotation.Primary
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.EnableTransactionManagement
import java.util.Properties

@Configuration
@EnableTransactionManagement
// MyBatis mapper interfaces will be auto-detected here
@MapperScan(basePackages = ["mybatismappers"], sqlSessionFactoryRef = "mybatisSessionFactory")
class DataSourceConfig(

    @Value("\${spring.datasource.url}")
    private val url: String,

    @Value("\${spring.datasource.username}")
    private val username: String,

    @Value("\${spring.datasource.password}")
    private val password: String,

    @Value("\${spring.datasource.driver-class-name}")
    private val driver: String,

    @Value("\${mapperLocations}")
    private val mappersLocation: String
) {

    /**
     * Unified DataSource using HikariCP (connection pooling).
     * This bean is used by both JPA (Hibernate) and MyBatis.
     * The @Primary annotation is used to tell Spring to use this DataSource
     * as the default one, which is required for JPA auto-configuration.
     */
    @Bean
    @Primary
    fun dataSource(): DataSource {
        val hikari = HikariDataSource()
        hikari.driverClassName = driver
        hikari.jdbcUrl = url
        hikari.username = username
        hikari.password = password
        hikari.maximumPoolSize = 10
        hikari.poolName = "TrackifyHikariCP"
        return hikari
    }

    /**
     * SqlSessionFactory for MyBatis (XML mappers).
     */
    @Bean
    @Qualifier("mybatisSessionFactory")
    fun sqlSessionFactory(dataSource: DataSource): SqlSessionFactory {
        val sessionFactory = SqlSessionFactoryBean()
        sessionFactory.setDataSource(dataSource)

        // Use resolver for classpath*: patterns
        val resolver = PathMatchingResourcePatternResolver()
        val resources = resolver.getResources(mappersLocation)
        sessionFactory.setMapperLocations(*resources)

        return sessionFactory.`object`!!
    }

    /**
     * Transaction manager for MyBatis.
     * JPA's transaction manager is automatically created by Spring Boot.
     */
    @Bean
    @Qualifier("mybatisTransactionManager")
    fun mybatisTransactionManager(dataSource: DataSource): DataSourceTransactionManager {
        return DataSourceTransactionManager(dataSource)
    }

    /**
     * Transaction manager for JPA (Hibernate).
     * This bean is explicitly named to avoid conflicts with MyBatis's transaction manager.
     */
    @Bean
    @Primary
    @Qualifier("transactionManager")
    fun jpaTransactionManager(): PlatformTransactionManager {
        return JpaTransactionManager()
    }
}
