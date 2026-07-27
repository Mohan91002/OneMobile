package com.onemobile.user.infrastructure.persistence;

import com.onemobile.user.domain.UserProfile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

/** Spring Data MongoDB repository for {@link UserProfile} documents. */
public interface UserProfileRepository extends MongoRepository<UserProfile, String> {

    Optional<UserProfile> findByUsername(String username);
}
