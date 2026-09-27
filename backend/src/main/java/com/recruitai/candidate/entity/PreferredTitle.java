package com.recruitai.candidate.entity;

import jakarta.persistence.*;
import java.util.Objects;

@Embeddable
public class PreferredTitle {
    @Column(name = "normalized_title", nullable = false, length = 200) private String normalizedTitle;
    @Column(name = "display_title", nullable = false, length = 200) private String displayTitle;
    protected PreferredTitle() {}
    public PreferredTitle(String normalizedTitle, String displayTitle) { this.normalizedTitle = normalizedTitle; this.displayTitle = displayTitle; }
    public String normalizedTitle() { return normalizedTitle; }
    public String displayTitle() { return displayTitle; }
    @Override public boolean equals(Object value) { return value instanceof PreferredTitle other && normalizedTitle.equals(other.normalizedTitle); }
    @Override public int hashCode() { return Objects.hash(normalizedTitle); }
}
