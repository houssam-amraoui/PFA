package com.recruitai.matching.repository;

import com.recruitai.matching.entity.MatchSkillDetail;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchSkillDetailRepository extends JpaRepository<MatchSkillDetail, UUID> {
}
