package com.recruitai.matching.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MatchRankingRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public MatchRankingRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc=jdbc; }

    public RankedIds candidate(UUID candidateId,CandidateCriteria criteria,String scoringVersion) {
        String base="""
                from jobs j join companies co on co.id=j.company_id join candidate_profiles cp on cp.id=:ownerId
                left join match_results m on m.job_id=j.id and m.candidate_profile_id=:ownerId
                left join candidate_embeddings ce on ce.candidate_profile_id=:ownerId
                left join job_embeddings je on je.job_id=j.id
                where j.status='PUBLISHED' and co.verification_status='VERIFIED' and j.application_deadline>:asOf
                  and (:q is null or lower(j.title) like :q escape '\\' or lower(co.name) like :q escape '\\'
                       or lower(coalesce(j.description,'')) like :q escape '\\')
                  and (:workModesEmpty or j.work_mode in (:workModes))
                  and (:contractTypesEmpty or j.contract_type in (:contractTypes))
                  and (:city is null or lower(j.city)=:city) and (:country is null or j.country=:country)
                  and (:companyId is null or j.company_id=:companyId)
                  and (:minExperience is null or j.minimum_experience_years>=:minExperience)
                  and (:maxExperience is null or j.minimum_experience_years<=:maxExperience)
                  and (:educationEmpty or j.education_level in (:educationLevels))
                  and (:skillsEmpty or exists(select 1 from job_skills js join skills s on s.id=js.skill_id
                       where js.job_id=j.id and s.normalized_name in (:skills)))
                """;
        MapSqlParameterSource p=common(candidateId,criteria,scoringVersion);
        return execute(base,p,criteria.minScore(),criteria.sortSql(),criteria.page(),criteria.size(),scoringVersion,false);
    }

    public RankedIds recruiter(UUID jobId,RecruiterCriteria criteria,String scoringVersion) {
        String base="""
                from candidate_profiles cp join users u on u.id=cp.user_id join jobs j on j.id=:ownerId
                left join match_results m on m.candidate_profile_id=cp.id and m.job_id=:ownerId
                left join candidate_embeddings ce on ce.candidate_profile_id=cp.id
                left join job_embeddings je on je.job_id=:ownerId
                where cp.source_analysis_id is not null and cp.profile_visibility='DISCOVERABLE' and u.enabled=true
                  and (:city is null or lower(cp.city)=:city) and (:country is null or cp.country=:country)
                  and (:minExperience is null or cp.total_experience_years>=:minExperience)
                  and (:maxExperience is null or cp.total_experience_years<=:maxExperience)
                  and (:educationEmpty or cp.education_level in (:educationLevels))
                """;
        MapSqlParameterSource p=new MapSqlParameterSource().addValue("ownerId",jobId).addValue("asOf",criteria.asOf())
                .addValue("city",criteria.city()).addValue("country",criteria.country())
                .addValue("minExperience",criteria.minExperience()).addValue("maxExperience",criteria.maxExperience())
                .addValue("educationEmpty",criteria.educationLevels().isEmpty())
                .addValue("educationLevels",criteria.educationLevels().isEmpty()?Set.of("__NONE__"):criteria.educationLevels())
                .addValue("scoringVersion",scoringVersion);
        return execute(base,p,criteria.minScore(),criteria.sortSql(),criteria.page(),criteria.size(),scoringVersion,true);
    }

    private RankedIds execute(String base,MapSqlParameterSource p,BigDecimal minScore,String order,int page,int size,
            String scoringVersion,boolean recruiter) {
        String stale=staleSql();
        Summary summary=jdbc.query("select count(*) eligible_count,count(m.id) scored_count,count(m.id) filter(where "+stale+") stale_count "+base,
                p,rs->{rs.next();return new Summary(rs.getLong(1),rs.getLong(2),rs.getLong(3));});
        p.addValue("minScore",minScore).addValue("limit",size).addValue("offset",page*size);
        String scoredWhere=" and m.id is not null and (:minScore is null or m.total_score>=:minScore)";
        long total=Optional.ofNullable(jdbc.queryForObject("select count(*) "+base+scoredWhere,p,Long.class)).orElse(0L);
        List<UUID> ids=jdbc.query("select m.id "+base+scoredWhere+" order by "+order+",m.id asc limit :limit offset :offset",
                p,(rs,row)->rs.getObject(1,UUID.class));
        return new RankedIds(ids,total,summary.eligibleCount(),summary.scoredCount(),summary.staleCount());
    }

    private static String staleSql(){return """
            ce.id is null or je.id is null or m.profile_revision<>cp.profile_revision or m.job_revision<>j.content_revision
            or m.profile_revision<>ce.source_revision or m.job_revision<>je.source_revision
            or m.scoring_version<>:scoringVersion or ce.status<>'READY' or je.status<>'READY'
            or m.provider<>ce.provider or m.provider<>je.provider or m.model<>ce.model or m.model<>je.model
            or m.model_revision<>ce.model_revision or m.model_revision<>je.model_revision
            or m.dimensions<>ce.dimensions or m.dimensions<>je.dimensions
            """;}
    private static MapSqlParameterSource common(UUID id,CandidateCriteria c,String version){return new MapSqlParameterSource()
            .addValue("ownerId",id).addValue("asOf",c.asOf()).addValue("q",c.q()==null?null:"%"+escape(c.q())+"%")
            .addValue("workModesEmpty",c.workModes().isEmpty()).addValue("workModes",safe(c.workModes()))
            .addValue("contractTypesEmpty",c.contractTypes().isEmpty()).addValue("contractTypes",safe(c.contractTypes()))
            .addValue("city",c.city()).addValue("country",c.country()).addValue("companyId",c.companyId())
            .addValue("minExperience",c.minExperience()).addValue("maxExperience",c.maxExperience())
            .addValue("educationEmpty",c.educationLevels().isEmpty()).addValue("educationLevels",safe(c.educationLevels()))
            .addValue("skillsEmpty",c.skills().isEmpty()).addValue("skills",safe(c.skills())).addValue("scoringVersion",version);}
    private static Collection<?> safe(Collection<?> values){return values.isEmpty()?Set.of("__NONE__"):values;}
    private static String escape(String value){return value.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");}
    public record RankedIds(List<UUID> ids,long totalElements,long eligibleCount,long scoredCount,long staleCount) {}
    private record Summary(long eligibleCount,long scoredCount,long staleCount) {}
    public record CandidateCriteria(java.time.Instant asOf,String q,Set<String> workModes,Set<String> contractTypes,
            String city,String country,UUID companyId,BigDecimal minExperience,BigDecimal maxExperience,
            Set<String> educationLevels,Set<String> skills,BigDecimal minScore,String sortSql,int page,int size) {}
    public record RecruiterCriteria(java.time.Instant asOf,String city,String country,BigDecimal minExperience,
            BigDecimal maxExperience,Set<String> educationLevels,BigDecimal minScore,String sortSql,int page,int size) {}
}
