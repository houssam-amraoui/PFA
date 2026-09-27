package com.recruitai.matching.config;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.matching.scoring")
public class MatchScoringProperties {
    @NotBlank private String version = "v1";
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal skillWeight = new BigDecimal("0.45");
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal experienceWeight = new BigDecimal("0.20");
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal educationWeight = new BigDecimal("0.10");
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal locationWeight = new BigDecimal("0.10");
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal languageWeight = new BigDecimal("0.05");
    @NotNull @DecimalMin(value = "0", inclusive = false) private BigDecimal semanticWeight = new BigDecimal("0.10");

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public BigDecimal getSkillWeight() { return skillWeight; }
    public void setSkillWeight(BigDecimal value) { skillWeight = value; }
    public BigDecimal getExperienceWeight() { return experienceWeight; }
    public void setExperienceWeight(BigDecimal value) { experienceWeight = value; }
    public BigDecimal getEducationWeight() { return educationWeight; }
    public void setEducationWeight(BigDecimal value) { educationWeight = value; }
    public BigDecimal getLocationWeight() { return locationWeight; }
    public void setLocationWeight(BigDecimal value) { locationWeight = value; }
    public BigDecimal getLanguageWeight() { return languageWeight; }
    public void setLanguageWeight(BigDecimal value) { languageWeight = value; }
    public BigDecimal getSemanticWeight() { return semanticWeight; }
    public void setSemanticWeight(BigDecimal value) { semanticWeight = value; }
}
