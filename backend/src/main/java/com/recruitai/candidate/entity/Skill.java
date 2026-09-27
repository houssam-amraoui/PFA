package com.recruitai.candidate.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "skills")
public class Skill {
    @Id private UUID id;
    @Column(name = "normalized_name", nullable = false, unique = true, length = 100) private String normalizedName;
    @Column(name = "display_name", nullable = false, length = 100) private String displayName;
    protected Skill() {}
    public Skill(String normalizedName, String displayName) { this.id = UUID.randomUUID(); this.normalizedName = normalizedName; this.displayName = displayName; }
    public UUID id() { return id; }
    public String normalizedName() { return normalizedName; }
    public String displayName() { return displayName; }
}
