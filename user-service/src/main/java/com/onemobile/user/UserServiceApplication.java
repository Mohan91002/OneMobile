package com.onemobile.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * User Service — owns the User Profile aggregate (MongoDB) and serves it through a Redis
 * read-cache. Acts as an OAuth2 resource server: profiles are provisioned lazily from the
 * caller's validated JWT on first access.
 */
@SpringBootApplication
@EnableCaching   // activates @Cacheable / @CacheEvict backed by the Redis cache manager
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
