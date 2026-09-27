package com.recruitai.candidate.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface CandidateVocabulary {
    VocabularyEntry resolveSkill(String name);
    VocabularyEntry resolveLanguage(String name);
    Map<UUID, VocabularyEntry> findSkills(Collection<UUID> ids);
    Map<UUID, VocabularyEntry> findLanguages(Collection<UUID> ids);
}
