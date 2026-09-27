package com.recruitai.matching.service;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.common.exception.ApiException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class MatchingQueryParser {
    public CandidateQuery candidate(MultiValueMap<String, String> p) {
        allowed(p, Set.of("page","size","sort","q","workMode","contractType","city","country",
                "companyId","minExperience","maxExperience","educationLevel","skill","minScore"));
        return new CandidateQuery(integer(p,"page",0,0,1000000), integer(p,"size",20,1,100), one(p,"sort","totalScore,desc"),
                text(p,"q"), enums(p,"workMode",WorkMode.class), enums(p,"contractType",ContractType.class),
                text(p,"city"), upper(p,"country"), uuid(p,"companyId"), decimal(p,"minExperience",0,80),
                decimal(p,"maxExperience",0,80), enums(p,"educationLevel",EducationLevel.class),
                p.getOrDefault("skill", java.util.List.of()).stream().map(MatchingQueryParser::normalize).collect(Collectors.toSet()),
                decimal(p,"minScore",0,100));
    }
    public RecruiterQuery recruiter(MultiValueMap<String, String> p) {
        allowed(p, Set.of("page","size","sort","minScore","city","country","minExperience","maxExperience",
                "educationLevel","applicationStatus"));
        Set<String> statuses = p.getOrDefault("applicationStatus", java.util.List.of()).stream().map(String::toUpperCase)
                .peek(value -> { if (!Set.of("NONE","SUBMITTED","UNDER_REVIEW","SHORTLISTED","INTERVIEW","ACCEPTED","REJECTED","WITHDRAWN").contains(value)) invalid(); })
                .collect(Collectors.toSet());
        return new RecruiterQuery(integer(p,"page",0,0,1000000), integer(p,"size",20,1,100), one(p,"sort","totalScore,desc"),
                decimal(p,"minScore",0,100), text(p,"city"), upper(p,"country"), decimal(p,"minExperience",0,80),
                decimal(p,"maxExperience",0,80), enums(p,"educationLevel",EducationLevel.class), statuses);
    }
    private static void allowed(MultiValueMap<String,String> p, Set<String> values) { if (p.keySet().stream().anyMatch(k -> !values.contains(k))) invalid(); }
    private static String one(MultiValueMap<String,String> p,String k,String d) { var v=p.get(k); if(v==null)return d; if(v.size()!=1)invalid(); return v.getFirst(); }
    private static String text(MultiValueMap<String,String> p,String k) { String v=one(p,k,null); return v==null||v.isBlank()?null:normalize(v); }
    private static String upper(MultiValueMap<String,String> p,String k) { String v=text(p,k); if(v!=null&&!v.matches("[a-z]{2}"))invalid(); return v==null?null:v.toUpperCase(Locale.ROOT); }
    private static int integer(MultiValueMap<String,String> p,String k,int d,int min,int max) { try { int v=Integer.parseInt(one(p,k,String.valueOf(d))); if(v<min||v>max)invalid(); return v; }catch(NumberFormatException e){invalid();return d;} }
    private static BigDecimal decimal(MultiValueMap<String,String> p,String k,int min,int max) { String v=one(p,k,null); if(v==null)return null; try { var n=new BigDecimal(v); if(n.compareTo(BigDecimal.valueOf(min))<0||n.compareTo(BigDecimal.valueOf(max))>0)invalid(); return n;}catch(NumberFormatException e){invalid();return null;} }
    private static java.util.UUID uuid(MultiValueMap<String,String> p,String k){String v=one(p,k,null);if(v==null)return null;try{return java.util.UUID.fromString(v);}catch(Exception e){invalid();return null;}}
    private static <E extends Enum<E>> Set<E> enums(MultiValueMap<String,String> p,String k,Class<E> type){try{return p.getOrDefault(k,java.util.List.of()).stream().map(v->Enum.valueOf(type,v.toUpperCase(Locale.ROOT))).collect(Collectors.toSet());}catch(Exception e){invalid();return Set.of();}}
    private static String normalize(String v){return v.trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
    private static void invalid(){throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Invalid matching query parameters.");}
    public record CandidateQuery(int page,int size,String sort,String q,Set<WorkMode> workModes,Set<ContractType> contractTypes,String city,String country,java.util.UUID companyId,BigDecimal minExperience,BigDecimal maxExperience,Set<EducationLevel> educationLevels,Set<String> skills,BigDecimal minScore) {}
    public record RecruiterQuery(int page,int size,String sort,BigDecimal minScore,String city,String country,BigDecimal minExperience,BigDecimal maxExperience,Set<EducationLevel> educationLevels,Set<String> applicationStatuses) {}
}
