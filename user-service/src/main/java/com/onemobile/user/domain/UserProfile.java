package com.onemobile.user.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * User profile aggregate root, persisted as a MongoDB document. The {@code id} is the Keycloak
 * subject ({@code sub}) so a profile is addressable directly from a validated JWT without an
 * extra lookup table. State changes go through {@link #touch()} so {@code updatedAt} stays
 * consistent, and optimistic locking ({@link #version}) guards concurrent writes.
 */
@Document(collection = "user_profiles")
public class UserProfile {

    @Id
    private String id;                       // Keycloak subject / user id

    @Indexed(unique = true)
    private String username;

    @Indexed
    private String email;

    private String fullName;

    private List<Address> addresses = new ArrayList<>();

    /** Snapshot of the realm roles seen at the last login/provisioning. */
    private Set<String> roles = new HashSet<>();

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;

    public UserProfile() { }                 // Spring Data

    /**
     * Factory used when provisioning a profile from a JWT on first access.
     */
    public static UserProfile create(String id, String username, String email,
                                     String fullName, Set<String> roles) {
        UserProfile p = new UserProfile();
        p.id = id;
        p.username = username;
        p.email = email;
        p.fullName = fullName;
        p.roles = (roles == null) ? new HashSet<>() : new HashSet<>(roles);
        p.createdAt = Instant.now();
        p.updatedAt = p.createdAt;
        return p;
    }

    /** Append an address and mark the profile dirty. */
    public void addAddress(Address a) {
        this.addresses.add(a);
        touch();
    }

    /** Bump the modification timestamp — call on every mutation. */
    public void touch() {
        this.updatedAt = Instant.now();
    }

    public String getId()              { return id; }
    public String getUsername()        { return username; }
    public String getEmail()           { return email; }
    public String getFullName()        { return fullName; }
    public List<Address> getAddresses(){ return addresses; }
    public Set<String> getRoles()      { return roles; }
    public Instant getCreatedAt()      { return createdAt; }
    public Instant getUpdatedAt()      { return updatedAt; }
    public Long getVersion()           { return version; }

    public void setId(String id)                 { this.id = id; }
    public void setUsername(String username)     { this.username = username; }
    public void setEmail(String email)           { this.email = email; }
    public void setFullName(String fullName)     { this.fullName = fullName; }
    public void setAddresses(List<Address> a)    { this.addresses = (a == null) ? new ArrayList<>() : a; }
    public void setRoles(Set<String> roles)      { this.roles = (roles == null) ? new HashSet<>() : roles; }
    public void setCreatedAt(Instant createdAt)  { this.createdAt = createdAt; }
    public void setUpdatedAt(Instant updatedAt)  { this.updatedAt = updatedAt; }
    public void setVersion(Long version)         { this.version = version; }
}
