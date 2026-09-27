package com.recruitai.candidate.entity;

import jakarta.persistence.*;
import java.sql.Types;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;

@Embeddable
public class PreferredLocation {
    @JdbcTypeCode(Types.CHAR) @Column(nullable = false, columnDefinition = "char(2)") private String country;
    @Column(name = "city_key", nullable = false, length = 100) private String cityKey;
    @Column(length = 100) private String city;
    protected PreferredLocation() {}
    public PreferredLocation(String country, String cityKey, String city) { this.country = country; this.cityKey = cityKey; this.city = city; }
    public String country() { return country; }
    public String cityKey() { return cityKey; }
    public String city() { return city; }
    @Override public boolean equals(Object value) { return value instanceof PreferredLocation other && country.equals(other.country) && cityKey.equals(other.cityKey); }
    @Override public int hashCode() { return Objects.hash(country, cityKey); }
}
