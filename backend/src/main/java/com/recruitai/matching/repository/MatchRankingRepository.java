package com.recruitai.matching.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Types;
import java.sql.Timestamp;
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
                where j.status='PUBLISHED' and co.verification_status='VERIFIED' and j.application_deadline>:asOf
                  and (:q is null or lower(j.title) like :q ESCAPE '!' or lower(co.name) like :q ESCAPE '!'
                       or lower(coalesce(j.description,'')) like :q ESCAPE '!')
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
                where cp.source_analysis_id is not null and cp.profile_visibility='DISCOVERABLE' and u.enabled=true
                  and (:city is null or lower(cp.city)=:city) and (:country is null or cp.country=:country)
                  and (:minExperience is null or cp.total_experience_years>=:minExperience)
                  and (:maxExperience is null or cp.total_experience_years<=:maxExperience)
                  and (:educationEmpty or cp.education_level in (:educationLevels))
                """;
        MapSqlParameterSource p=new MapSqlParameterSource().addValue("ownerId",jobId.toString(),Types.VARCHAR).addValue("asOf",timestamp(criteria.asOf()))
                .addValue("city",criteria.city(),Types.VARCHAR).addValue("country",criteria.country(),Types.VARCHAR)
                .addValue("minExperience",criteria.minExperience(),Types.NUMERIC)
                .addValue("maxExperience",criteria.maxExperience(),Types.NUMERIC)
                .addValue("educationEmpty",criteria.educationLevels().isEmpty())
                .addValue("educationLevels",criteria.educationLevels().isEmpty()?Set.of("__NONE__"):criteria.educationLevels())
                .addValue("scoringVersion",scoringVersion);
        return execute(base,p,criteria.minScore(),criteria.sortSql(),criteria.page(),criteria.size(),scoringVersion,true);
    }

    private RankedIds execute(String base,MapSqlParameterSource p,BigDecimal minScore,String order,int page,int size,
            String scoringVersion,boolean recruiter) {
        String stale=staleSql();
        Summary summary=jdbc.query("select count(*) eligible_count,count(m.id) scored_count,sum(case when m.id is not null and ("+stale+") then 1 else 0 end) stale_count "+base,
                p,rs->{rs.next();return new Summary(rs.getLong(1),rs.getLong(2),rs.getLong(3));});
        p.addValue("minScore",minScore,Types.NUMERIC).addValue("limit",size).addValue("offset",page*size);
        String scoredWhere=" and m.id is not null and (:minScore is null or m.total_score>=:minScore)";
        long total=Optional.ofNullable(jdbc.queryForObject("select count(*) "+base+scoredWhere,p,Long.class)).orElse(0L);
        List<UUID> ids=jdbc.query("select m.id "+base+scoredWhere+" order by "+order+",m.id asc limit :limit offset :offset",
                p,(rs,row)->UUID.fromString(rs.getString(1)));
        return new RankedIds(ids,total,summary.eligibleCount(),summary.scoredCount(),summary.staleCount());
    }

    private static String staleSql(){return """
            m.profile_revision<>cp.profile_revision or m.job_revision<>j.content_revision
            or m.scoring_version<>:scoringVersion
            """;}
    private static MapSqlParameterSource common(UUID id,CandidateCriteria c,String version){return new MapSqlParameterSource()
            .addValue("ownerId",id.toString(),Types.VARCHAR).addValue("asOf",timestamp(c.asOf()))
            .addValue("q",c.q()==null?null:"%"+escape(c.q())+"%",Types.VARCHAR)
            .addValue("workModesEmpty",c.workModes().isEmpty()).addValue("workModes",safe(c.workModes()))
            .addValue("contractTypesEmpty",c.contractTypes().isEmpty()).addValue("contractTypes",safe(c.contractTypes()))
            .addValue("city",c.city(),Types.VARCHAR).addValue("country",c.country(),Types.VARCHAR)
            .addValue("companyId",c.companyId()==null?null:c.companyId().toString(),Types.VARCHAR)
            .addValue("minExperience",c.minExperience(),Types.NUMERIC).addValue("maxExperience",c.maxExperience(),Types.NUMERIC)
            .addValue("educationEmpty",c.educationLevels().isEmpty()).addValue("educationLevels",safe(c.educationLevels()))
            .addValue("skillsEmpty",c.skills().isEmpty()).addValue("skills",safe(c.skills())).addValue("scoringVersion",version);}
    private static Collection<?> safe(Collection<?> values){return values.isEmpty()?Set.of("__NONE__"):values;}
    private static Timestamp timestamp(java.time.Instant value){return Timestamp.from(value);}
    private static String escape(String value){return value.replace("!","!!").replace("%","!%").replace("_","!_");}
    public record RankedIds(List<UUID> ids,long totalElements,long eligibleCount,long scoredCount,long staleCount) {}
    private record Summary(long eligibleCount,long scoredCount,long staleCount) {}
    public record CandidateCriteria(java.time.Instant asOf,String q,Set<String> workModes,Set<String> contractTypes,
            String city,String country,UUID companyId,BigDecimal minExperience,BigDecimal maxExperience,
            Set<String> educationLevels,Set<String> skills,BigDecimal minScore,String sortSql,int page,int size) {}
    public record RecruiterCriteria(java.time.Instant asOf,String city,String country,BigDecimal minExperience,
            BigDecimal maxExperience,Set<String> educationLevels,BigDecimal minScore,String sortSql,int page,int size) {}
}

