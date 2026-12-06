package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationCvAccess;
import com.recruitai.application.api.ApplicationMatchAccess;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JdbcApplicationCvAccess implements ApplicationCvAccess, ApplicationMatchAccess {
    private final JdbcTemplate jdbc;
    public JdbcApplicationCvAccess(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public boolean isCvRetained(UUID cvId) {
        if (!applicationTableExists()) return false;
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists(select 1 from job_applications where cv_document_id=?)",
                Boolean.class, cvId.toString()));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canCompanyMemberDownload(UUID userId, UUID applicationId, UUID cvId) {
        if (!applicationTableExists()) return false;
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                    select 1 from job_applications a
                    join jobs j on j.id = a.job_id
                    join company_memberships m on m.company_id = j.company_id
                    where a.id = ? and a.cv_document_id = ? and m.user_id = ? and m.active = true
                )
                """, Boolean.class, applicationId.toString(), cvId.toString(), userId.toString()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LatestApplication> findLatest(UUID candidateProfileId, UUID jobId) {
        if (!applicationTableExists()) return Optional.empty();
        return jdbc.query("""
                select id, current_status, cv_document_id from job_applications
                 where candidate_profile_id = ? and job_id = ? order by submitted_at desc, id asc limit 1
                """, rs -> rs.next() ? Optional.of(new LatestApplication(
                        UUID.fromString(rs.getString(1)), rs.getString(2), UUID.fromString(rs.getString(3)))) : Optional.empty(),
                candidateProfileId.toString(), jobId.toString());
    }

    private boolean applicationTableExists() {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                """
                select exists(
                    select 1 from information_schema.tables
                    where table_schema = database() and table_name = 'job_applications'
                )
                """, Boolean.class));
    }
}
