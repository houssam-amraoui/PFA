package com.recruitai.matching.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.application.api.ApplicationMatchAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.candidate.api.ProfileVisibility;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.api.CvAnalysisProvenance;
import com.recruitai.job.api.JobMatchingAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.matching.config.MatchScoringProperties;
import com.recruitai.matching.dto.MatchingDtos.*;
import com.recruitai.matching.entity.*;
import com.recruitai.matching.repository.*;
import com.recruitai.matching.repository.MatchRankingRepository.CandidateCriteria;
import com.recruitai.matching.repository.MatchRankingRepository.RecruiterCriteria;
import com.recruitai.matching.service.MatchingQueryParser.CandidateQuery;
import com.recruitai.matching.service.MatchingQueryParser.RecruiterQuery;
import com.recruitai.matching.api.MatchingDashboardAccess;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class MatchQueryService implements MatchingDashboardAccess {
    private final MatchResultRepository matches; private final MatchRankingRepository rankings; private final CandidateEmbeddingRepository candidateEmbeddings;
    private final JobEmbeddingRepository jobEmbeddings; private final CandidateMatchingAccess candidates;
    private final JobMatchingAccess jobs; private final ApplicationMatchAccess applications;
    private final CvAnalysisProvenance provenance; private final MatchScoringProperties scoring;
    private final ObjectMapper mapper; private final Clock clock;
    public MatchQueryService(MatchResultRepository matches, MatchRankingRepository rankings, CandidateEmbeddingRepository candidateEmbeddings,
            JobEmbeddingRepository jobEmbeddings, CandidateMatchingAccess candidates, JobMatchingAccess jobs,
            ApplicationMatchAccess applications, CvAnalysisProvenance provenance,
            MatchScoringProperties scoring, ObjectMapper mapper, Clock clock) {
        this.matches=matches;this.rankings=rankings;this.candidateEmbeddings=candidateEmbeddings;this.jobEmbeddings=jobEmbeddings;
        this.candidates=candidates;this.jobs=jobs;this.applications=applications;this.provenance=provenance;
        this.scoring=scoring;this.mapper=mapper;this.clock=clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Ranking<Recommendation> recommendations(UUID userId, String role, CandidateQuery query) {
        validateCandidateSort(query.sort()); Instant asOf=clock.instant();
        var candidate=candidates.findOwned(userId,role).orElseThrow(MatchQueryService::notFound);
        var result=rankings.candidate(candidate.id(),new CandidateCriteria(asOf,query.q(),names(query.workModes()),names(query.contractTypes()),
                query.city(),query.country(),query.companyId(),query.minExperience(),query.maxExperience(),names(query.educationLevels()),query.skills(),
                query.minScore(),candidateOrder(query.sort()),query.page(),query.size()),scoring.getVersion());
        List<MatchResult> displayed=orderedMatches(result.ids());
        List<Recommendation> items=displayed.stream().map(m->{var job=jobs.findEligible(m.jobId(),asOf).orElseThrow(MatchQueryService::notFound);
            return new Recommendation(m.id(),jobCard(job),availability(m,candidate,job));}).toList();
        long unscored=Math.max(0,result.eligibleCount()-result.scoredCount());
        return ranking(items,query.page(),query.size(),result.totalElements(),rankingReadiness(readiness(candidate.id(),null),unscored),result.eligibleCount(),
                result.scoredCount(),result.staleCount(),unscored,asOf);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MatchingDashboardAccess.Summary candidate(UUID userId, String role, int limit) {
        Ranking<Recommendation> result = recommendations(userId, role,
                new CandidateQuery(0, limit, "totalScore,desc", null, Set.of(), Set.of(), null, null,
                        null, null, null, Set.of(), Set.of(), null));
        return new MatchingDashboardAccess.Summary(dashboardReadiness(result.readiness()), result.scoredCount(),
                result.items().stream().map(MatchQueryService::dashboardRecommendation).toList());
    }

    @Transactional(readOnly = true)
    public MatchAvailability candidateDetail(UUID userId,String role,UUID jobId) {
        var candidate=candidates.findOwned(userId,role).orElseThrow(MatchQueryService::notFound);
        var job=jobs.findEligible(jobId,clock.instant()).orElseThrow(MatchQueryService::notFound);
        return matches.findByCandidateProfileIdAndJobId(candidate.id(),jobId).map(m->availability(m,candidate,job))
                .orElseGet(()->unavailable(candidate.id(),jobId));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Ranking<CandidateMatchCard> candidateMatches(UUID jobId,UUID userId,String role,RecruiterQuery query) {
        validateRecruiterSort(query.sort()); Instant asOf=clock.instant(); var job=ownedEligible(jobId,userId,role,asOf);
        if(!query.applicationStatuses().isEmpty()&&!query.applicationStatuses().contains("NONE"))
            return ranking(List.of(),query.page(),query.size(),0,readiness(null,jobId),0,0,0,0,asOf);
        var result=rankings.recruiter(jobId,new RecruiterCriteria(asOf,query.city(),query.country(),query.minExperience(),query.maxExperience(),
                names(query.educationLevels()),query.minScore(),recruiterOrder(query.sort()),query.page(),query.size()),scoring.getVersion());
        List<MatchResult> displayed=orderedMatches(result.ids());
        List<CandidateMatchCard> items=displayed.stream().map(m->{var c=candidates.findById(m.candidateProfileId()).orElseThrow(MatchQueryService::notFound);
            return new CandidateMatchCard(m.id(),summary(c),availability(m,c,job),latest(c.id(),jobId));}).toList();
        long unscored=Math.max(0,result.eligibleCount()-result.scoredCount());
        return ranking(items,query.page(),query.size(),result.totalElements(),rankingReadiness(readiness(null,jobId),unscored),result.eligibleCount(),result.scoredCount(),
                result.staleCount(),unscored,asOf);
    }

    @Transactional(readOnly = true)
    public CandidateMatchDetail recruiterDetail(UUID jobId,UUID candidateId,UUID userId,String role) {
        var job=ownedEligible(jobId,userId,role,clock.instant());
        var candidate=candidates.findById(candidateId).filter(c->c.accountEnabled()&&c.visibility()==ProfileVisibility.DISCOVERABLE
                &&c.sourceAnalysisId()!=null).orElseThrow(MatchQueryService::notFound);
        MatchAvailability match=matches.findByCandidateProfileIdAndJobId(candidateId,jobId)
                .map(m->availability(m,candidate,job)).orElseGet(()->unavailable(candidateId,jobId));
        var latest=applications.findLatest(candidateId,jobId);
        CvAccess cv=latest.map(a->new CvAccess(true,a.cvId(),a.id())).orElseGet(()->new CvAccess(false,null,null));
        return new CandidateMatchDetail(new ProfessionalDiscovery(candidate.id(),candidate.displayName(),candidate.city(),candidate.country(),
                new ProfessionalView(candidate.headline(),candidate.summary(),candidate.totalExperienceYears(),candidate.educationLevel(),
                        candidate.skills().stream().map(s->new ProfessionalSkill(s.id(),s.name(),s.proficiencyLevel(),s.yearsOfExperience(),s.source())).toList(),
                        candidate.experiences().stream().map(e->new ProfessionalExperience(e.id(),e.jobTitle(),e.companyName(),e.startDate(),e.endDate(),e.current(),e.description())).toList(),
                        candidate.education().stream().map(e->new ProfessionalEducation(e.id(),e.degree(),e.fieldOfStudy(),e.institution(),e.level(),e.startDate(),e.endDate())).toList(),
                        candidate.certifications().stream().map(c->new ProfessionalCertification(c.id(),c.name(),c.issuer(),c.issueDate(),c.expirationDate(),c.credentialUrl())).toList(),
                        candidate.languages().stream().map(l->new ProfessionalLanguage(l.id(),l.name(),l.level())).toList())),match,
                latest.map(a->new LatestApplication(a.id(),a.status())).orElse(null),cv);
    }

    private MatchAvailability availability(MatchResult m,CandidateMatchingAccess.CandidateMatchSource c,JobMatchingAccess.JobMatchSource j){
        boolean stale=stale(m,c,j); return new MatchAvailability(stale?Readiness.PENDING:Readiness.READY,
                stale?"RECALCULATING":null,score(m,stale));
    }
    private MatchScore score(MatchResult m,boolean stale){JsonNode root=json(m.componentEvidence());return new MatchScore(m.id(),m.totalScore(),
            new Components(component(m.skillApplicable(),m.skillScore(),m.skillWeight(),root,"skill"),
                    component(m.experienceApplicable(),m.experienceScore(),m.experienceWeight(),root,"experience"),
                    component(m.educationApplicable(),m.educationScore(),m.educationWeight(),root,"education"),
                    component(m.locationApplicable(),m.locationScore(),m.locationWeight(),root,"location"),
                    component(m.languageApplicable(),m.languageScore(),m.languageWeight(),root,"language"),
                    component(m.semanticApplicable(),m.semanticScore(),m.semanticWeight(),root,"semantic")),
            skill(m,MatchSkillType.MATCHED),skill(m,MatchSkillType.MISSING_REQUIRED),skill(m,MatchSkillType.MISSING_OPTIONAL),
            m.explanation(),m.calculatedAt(),stale,provenance.findSourceCvId(m.sourceAnalysisId(),m.candidateProfileId())
                    .orElseThrow(()->new IllegalStateException("Stored match source analysis is missing")),
            m.sourceAnalysisId(),m.profileRevision(),m.jobRevision(),m.scoringVersion());}
    private ScoreComponent component(boolean applicable,BigDecimal score,BigDecimal weight,JsonNode root,String key){return new ScoreComponent(applicable,score,weight,root.path(key).path("evidence").asText(""));}
    private List<SkillView> skill(MatchResult m,MatchSkillType type){return m.skillDetails().stream().filter(s->s.matchType()==type).map(s->new SkillView(s.skillId(),s.skillName())).toList();}
    private JsonNode json(String value){try{return mapper.readTree(value);}catch(Exception e){throw new IllegalStateException("Stored match evidence is invalid",e);}}
    private boolean stale(MatchResult m,CandidateMatchingAccess.CandidateMatchSource c,JobMatchingAccess.JobMatchSource j){
        if(m.profileRevision()!=c.profileRevision()||m.jobRevision()!=j.contentRevision()||!m.scoringVersion().equals(scoring.getVersion()))return true;
        var ce=candidateEmbeddings.findByCandidateProfileId(c.id()).orElse(null);var je=jobEmbeddings.findByJobId(j.id()).orElse(null);
        return ce==null||je==null||ce.status()!=EmbeddingStatus.READY||je.status()!=EmbeddingStatus.READY
                ||!m.provider().equals(ce.provider())||!m.provider().equals(je.provider())||!m.model().equals(ce.model())
                ||!m.model().equals(je.model())||!m.modelRevision().equals(ce.modelRevision())||!m.modelRevision().equals(je.modelRevision())
                ||m.dimensions()!=ce.dimensions()||m.dimensions()!=je.dimensions();}
    private ReadinessView readiness(UUID candidateId,UUID jobId){var c=candidateId==null?null:candidateEmbeddings.findByCandidateProfileId(candidateId).orElse(null);
        var j=jobId==null?null:jobEmbeddings.findByJobId(jobId).orElse(null);EmbeddingStatus es=c!=null?c.status():j!=null?j.status():null;
        MatchingStatus ms=c!=null?c.matchingStatus():j!=null?j.matchingStatus():null;Instant at=c!=null?c.matchingUpdatedAt():j!=null?j.matchingUpdatedAt():null;
        return new ReadinessView(map(es),map(ms),reason(candidateId,jobId),at);}
    private MatchAvailability unavailable(UUID c,UUID j){ReadinessView r=readiness(c,j);Readiness state=r.embedding()==Readiness.READY?Readiness.PENDING:r.embedding();return new MatchAvailability(state,r.reasonCode()==null?"RECALCULATING":r.reasonCode(),null);}
    private static ReadinessView rankingReadiness(ReadinessView value,long unscored){if(unscored>0&&value.embedding()==Readiness.READY)return new ReadinessView(value.embedding(),Readiness.PENDING,"RECALCULATING",value.updatedAt());return value;}
    private String reason(UUID c,UUID j){var ce=c==null?null:candidateEmbeddings.findByCandidateProfileId(c).orElse(null);var je=j==null?null:jobEmbeddings.findByJobId(j).orElse(null);
        if((c!=null&&ce==null)||(j!=null&&je==null))return "NO_ANALYZED_PROFILE"; if((ce!=null&&ce.status()==EmbeddingStatus.FAILED)||(je!=null&&je.status()==EmbeddingStatus.FAILED))return "EMBEDDING_FAILED";
        if((ce!=null&&ce.status()!=EmbeddingStatus.READY)||(je!=null&&je.status()!=EmbeddingStatus.READY))return "EMBEDDING_PENDING";
        MatchingStatus ms=ce!=null?ce.matchingStatus():je!=null?je.matchingStatus():null;
        if(ms==MatchingStatus.FAILED)return "MATCH_RECALCULATION_FAILED";if(ms==MatchingStatus.PENDING||ms==MatchingStatus.PROCESSING)return "RECALCULATING";return null;}
    private static Readiness map(Enum<?> s){return s==null?Readiness.NOT_READY:Readiness.valueOf(s.name());}
    private LatestApplication latest(UUID c,UUID j){return applications.findLatest(c,j).map(a->new LatestApplication(a.id(),a.status())).orElse(null);}
    private JobMatchingAccess.JobMatchSource ownedEligible(UUID id,UUID u,String r,Instant now){var job=jobs.findOwned(id,u,r).orElseThrow(MatchQueryService::notFound);
        if(job.companyVerificationStatus()!=VerificationStatus.VERIFIED)throw new ApiException(HttpStatus.CONFLICT,"COMPANY_NOT_VERIFIED","The company must be verified for candidate matching.");
        if(job.status()!=JobStatus.PUBLISHED||job.applicationDeadline()==null||!job.applicationDeadline().isAfter(now))throw new ApiException(HttpStatus.CONFLICT,"JOB_NOT_ELIGIBLE","The job is not eligible for candidate matching.");return job;}
    private static JobCard jobCard(JobMatchingAccess.JobMatchSource j){return new JobCard(j.id(),j.title(),new CompanyCard(j.companyId(),j.companyName(),j.companyLogoUrl()),j.city(),j.country(),j.workMode(),j.contractType(),j.minimumExperienceYears(),j.status(),j.applicationDeadline(),j.publishedAt(),new Eligibility(true,null),null);}
    private static MatchingDashboardAccess.DashboardRecommendation dashboardRecommendation(Recommendation value) {
        var job = value.job();
        var match = value.match();
        MatchingDashboardAccess.DashboardMatchScore score = match.score() == null ? null : dashboardScore(match.score());
        return new MatchingDashboardAccess.DashboardRecommendation(value.id(),
                new MatchingDashboardAccess.DashboardJob(job.id(), job.title(),
                        new MatchingDashboardAccess.DashboardCompany(job.company().id(), job.company().name(), job.company().logoUrl()),
                        job.city(), job.country(), job.workMode(), job.contractType(), job.minimumExperienceYears(),
                        job.status(), job.applicationDeadline(), job.publishedAt(),
                        new MatchingDashboardAccess.DashboardEligibility(job.eligibility().canApply(), job.eligibility().reasonCode()),
                        job.favorite()),
                new MatchingDashboardAccess.DashboardMatchAvailability(match.state(), match.reasonCode(), score));
    }
    private static MatchingDashboardAccess.DashboardMatchScore dashboardScore(MatchScore value) {
        Components parts = value.components();
        return new MatchingDashboardAccess.DashboardMatchScore(value.id(), value.totalScore(),
                new MatchingDashboardAccess.DashboardComponents(dashboardComponent(parts.skills()),
                        dashboardComponent(parts.experience()), dashboardComponent(parts.education()),
                        dashboardComponent(parts.locationAndWorkMode()), dashboardComponent(parts.language()),
                        dashboardComponent(parts.semantic())),
                value.matchedSkills().stream().map(MatchQueryService::dashboardSkill).toList(),
                value.missingRequiredSkills().stream().map(MatchQueryService::dashboardSkill).toList(),
                value.missingOptionalSkills().stream().map(MatchQueryService::dashboardSkill).toList(),
                value.explanation(), value.calculatedAt(), value.stale(), value.sourceCvId(),
                value.sourceAnalysisId(), value.profileRevision(), value.jobRevision(), value.scoringVersion());
    }
    private static MatchingDashboardAccess.DashboardScoreComponent dashboardComponent(ScoreComponent value) {
        return new MatchingDashboardAccess.DashboardScoreComponent(value.applicable(), value.score(),
                value.effectiveWeight(), value.evidence());
    }
    private static MatchingDashboardAccess.DashboardSkill dashboardSkill(SkillView value) {
        return new MatchingDashboardAccess.DashboardSkill(value.id(), value.name());
    }
    private static MatchingDashboardAccess.DashboardReadiness dashboardReadiness(ReadinessView value) {
        return new MatchingDashboardAccess.DashboardReadiness(value.embedding(), value.matching(),
                value.reasonCode(), value.updatedAt());
    }
    private static CandidateSummary summary(CandidateMatchingAccess.CandidateMatchSource c){return new CandidateSummary(c.id(),c.displayName(),c.headline(),c.city(),c.country(),c.totalExperienceYears(),c.educationLevel());}
    private static <T>Ranking<T>ranking(List<T>i,int p,int s,long total,ReadinessView r,long e,long sc,long st,long un,Instant as){return new Ranking<>(i,p,s,total,(int)Math.ceil((double)total/s),r,e,sc,st,un,as);}
    private List<MatchResult> orderedMatches(List<UUID> ids){if(ids.isEmpty())return List.of();Map<UUID,MatchResult> found=matches.findAllById(ids).stream().collect(Collectors.toMap(MatchResult::id,Function.identity()));return ids.stream().map(found::get).filter(Objects::nonNull).toList();}
    private static <E extends Enum<E>>Set<String> names(Set<E> values){return values.stream().map(Enum::name).collect(Collectors.toSet());}
    private static String candidateOrder(String sort){boolean asc=sort.endsWith(",asc");return switch(sort.split(",")[0]){case"publishedAt"->"j.published_at "+(asc?"asc":"desc")+" nulls last";case"title"->"lower(j.title) "+(asc?"asc":"desc")+" nulls last";default->"m.total_score "+(asc?"asc":"desc");};}
    private static String recruiterOrder(String sort){boolean asc=sort.endsWith(",asc");return switch(sort.split(",")[0]){case"totalExperienceYears"->"cp.total_experience_years "+(asc?"asc":"desc")+" nulls last";case"displayName"->"lower(u.first_name||' '||u.last_name) "+(asc?"asc":"desc");default->"m.total_score "+(asc?"asc":"desc");};}
    private static void validateCandidateSort(String s){if(!s.matches("(totalScore|publishedAt|title),(asc|desc)"))badSort();}
    private static void validateRecruiterSort(String s){if(!s.matches("(totalScore|totalExperienceYears|displayName),(asc|desc)"))badSort();}
    private static void badSort(){throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Unsupported matching sort.");}
    private static ApiException notFound(){return new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Match resource was not found.");}
}
