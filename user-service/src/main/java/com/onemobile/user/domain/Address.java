package com.onemobile.user.domain;

/**
 * Postal address embedded inside a {@link UserProfile} document. Kept as a plain class (no
 * MongoDB annotations) because Spring Data maps it inline as a sub-document of the profile.
 */
public class Address {

    private String label;       // e.g. HOME / WORK
    private String line1;
    private String line2;
    private String city;
    private String state;
    private String postalCode;
    private String country;

    public Address() { }        // Spring Data / Jackson

    public Address(String label, String line1, String line2, String city,
                   String state, String postalCode, String country) {
        this.label = label;
        this.line1 = line1;
        this.line2 = line2;
        this.city = city;
        this.state = state;
        this.postalCode = postalCode;
        this.country = country;
    }

    public String getLabel()      { return label; }
    public String getLine1()      { return line1; }
    public String getLine2()      { return line2; }
    public String getCity()       { return city; }
    public String getState()      { return state; }
    public String getPostalCode() { return postalCode; }
    public String getCountry()    { return country; }

    public void setLabel(String label)           { this.label = label; }
    public void setLine1(String line1)            { this.line1 = line1; }
    public void setLine2(String line2)            { this.line2 = line2; }
    public void setCity(String city)              { this.city = city; }
    public void setState(String state)            { this.state = state; }
    public void setPostalCode(String postalCode)  { this.postalCode = postalCode; }
    public void setCountry(String country)        { this.country = country; }
}
