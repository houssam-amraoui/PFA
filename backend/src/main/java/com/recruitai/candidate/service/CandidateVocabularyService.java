package com.recruitai.candidate.service;

import com.recruitai.candidate.api.CandidateVocabulary;
import com.recruitai.candidate.api.VocabularyEntry;
import com.recruitai.candidate.entity.Language;
import com.recruitai.candidate.entity.Skill;
import com.recruitai.candidate.repository.LanguageRepository;
import com.recruitai.candidate.repository.SkillRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class CandidateVocabularyService implements CandidateVocabulary {
    private final SkillRepository skills;
    private final LanguageRepository languages;

    public CandidateVocabularyService(SkillRepository skills, LanguageRepository languages) {
        this.skills = skills;
        this.languages = languages;
    }

    @Override
    public VocabularyEntry resolveSkill(String name) {
        String normalized = CandidateProfileValidator.normalized(name);
        Skill skill = skills.findByNormalizedName(normalized)
                .orElseGet(() -> skills.save(new Skill(normalized, CandidateProfileValidator.display(name))));
        return new VocabularyEntry(skill.id(), skill.normalizedName(), skill.displayName());
    }

    @Override
    public VocabularyEntry resolveLanguage(String name) {
        String normalized = CandidateProfileValidator.normalized(name);
        Language language = languages.findByNormalizedName(normalized)
                .orElseGet(() -> languages.save(new Language(normalized, CandidateProfileValidator.display(name))));
        return new VocabularyEntry(language.id(), language.normalizedName(), language.displayName());
    }

    @Override
    public Map<UUID, VocabularyEntry> findSkills(Collection<UUID> ids) {
        return skills.findAllById(ids).stream().map(CandidateVocabularyService::entry)
                .collect(Collectors.toUnmodifiableMap(VocabularyEntry::id, Function.identity()));
    }

    @Override
    public Map<UUID, VocabularyEntry> findLanguages(Collection<UUID> ids) {
        return languages.findAllById(ids).stream().map(CandidateVocabularyService::entry)
                .collect(Collectors.toUnmodifiableMap(VocabularyEntry::id, Function.identity()));
    }

    private static VocabularyEntry entry(Skill value) {
        return new VocabularyEntry(value.id(), value.normalizedName(), value.displayName());
    }

    private static VocabularyEntry entry(Language value) {
        return new VocabularyEntry(value.id(), value.normalizedName(), value.displayName());
    }
}
