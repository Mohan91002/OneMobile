package com.onemobile.user.application;

import com.onemobile.user.domain.Address;
import com.onemobile.user.domain.UserProfile;
import com.onemobile.user.infrastructure.persistence.UserProfileRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Application service for user profiles. Reads go through the {@code "profiles"} Redis cache
 * (keyed by the Keycloak user id); every mutation evicts that key so the next read re-populates
 * from MongoDB. Cache TTL and serialization are defined in {@code RedisCacheConfig}.
 */
@Service
public class UserProfileService {

    private final UserProfileRepository repository;

    public UserProfileService(UserProfileRepository repository) {
        this.repository = repository;
    }

    /** Fetch a profile by user id, serving from cache when warm. */
    @Cacheable(value = "profiles", key = "#userId")
    public UserProfile getById(String userId) {
        return repository.findById(userId)
                .orElseThrow(() -> new ProfileNotFoundException(userId));
    }

    /**
     * Return the caller's profile, lazily provisioning it from the JWT claims on first access.
     * Not cached: it both reads and (potentially) writes, so we let the next {@link #getById}
     * warm the cache instead.
     */
    public UserProfile getOrCreateFromJwt(Jwt jwt) {
        String userId = jwt.getSubject();
        return repository.findById(userId).orElseGet(() -> {
            UserProfile profile = UserProfile.create(
                    userId,
                    jwt.getClaimAsString("preferred_username"),
                    jwt.getClaimAsString("email"),
                    resolveFullName(jwt),
                    realmRoles(jwt));
            return repository.save(profile);
        });
    }

    /** Update the display name; evicts the cached copy. */
    @CacheEvict(value = "profiles", key = "#userId")
    public UserProfile updateProfile(String userId, String fullName) {
        UserProfile profile = repository.findById(userId)
                .orElseThrow(() -> new ProfileNotFoundException(userId));
        profile.setFullName(fullName);
        profile.touch();
        return repository.save(profile);
    }

    /** Append an address; evicts the cached copy. */
    @CacheEvict(value = "profiles", key = "#userId")
    public UserProfile addAddress(String userId, Address address) {
        UserProfile profile = repository.findById(userId)
                .orElseThrow(() -> new ProfileNotFoundException(userId));
        profile.addAddress(address);   // also touches updatedAt
        return repository.save(profile);
    }

    /** {@code name} claim, falling back to {@code given_name} + {@code family_name}. */
    private static String resolveFullName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name;
        }
        String given = jwt.getClaimAsString("given_name");
        String family = jwt.getClaimAsString("family_name");
        return ((given == null ? "" : given) + " " + (family == null ? "" : family)).trim();
    }

    /** Extract {@code realm_access.roles[]} as a plain string set. */
    @SuppressWarnings("unchecked")
    private static Set<String> realmRoles(Jwt jwt) {
        Object realmAccess = jwt.getClaims().get("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            Set<String> result = new HashSet<>();
            for (Object role : roles) {
                result.add(role.toString());
            }
            return result;
        }
        return new HashSet<>();
    }
}
