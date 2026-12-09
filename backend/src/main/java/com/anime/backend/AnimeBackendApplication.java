package com.anime.backend;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * 动漫商城后端启动类
 * - @MapperScan 只扫带 @Mapper 的接口，避免把别的 bean 当 Mapper
 * - @EnableCaching 开启 @Cacheable / @CacheEvict
 */
@SpringBootApplication
@EnableCaching
@MapperScan(basePackages = "com.anime.backend.mapper", annotationClass = Mapper.class)//这句告诉 Spring："mapper 包下带 @Mapper 的都是数据库接口，你要用 MyBatis 的方式帮造出实现类（里面才有 SQL 能力）"。所以第 3 轮那个空接口 UserMapper 能直接用，就是这一句在背后造了它
public class AnimeBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnimeBackendApplication.class, args);
    }
}
