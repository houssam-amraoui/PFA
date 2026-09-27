-- Synthetic local demonstration data. Loaded only with the explicit local-seed profile.
-- The shared password for these accounts is documented and is not a production secret.

INSERT INTO users (id, first_name, last_name, email, password_hash, role, enabled,
                   email_verified_at, security_version, terms_version, terms_accepted_at,
                   created_at, updated_at, version)
VALUES
    ('10000000-0000-0000-0000-000000000001', 'Casey', 'Candidate', 'candidate@recruitai.local',
     '${seedPasswordHash}', 'CANDIDATE', true, '2026-01-01T00:00:00Z', 0, '2026-01',
     '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', 0),
    ('10000000-0000-0000-0000-000000000002', 'Riley', 'Recruiter', 'recruiter@recruitai.local',
     '${seedPasswordHash}', 'RECRUITER', true, '2026-01-01T00:00:00Z', 0, '2026-01',
     '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', 0),
    ('10000000-0000-0000-0000-000000000003', 'Avery', 'Administrator', 'company-admin@recruitai.local',
     '${seedPasswordHash}', 'COMPANY_ADMIN', true, '2026-01-01T00:00:00Z', 0, '2026-01',
     '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', 0),
    ('10000000-0000-0000-0000-000000000004', 'Parker', 'Platform', 'platform-admin@recruitai.local',
     '${seedPasswordHash}', 'PLATFORM_ADMIN', true, '2026-01-01T00:00:00Z', 0, '2026-01',
     '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO companies (id, name, description, industry, website, city, country,
                       verification_status, verification_decided_by, verification_decided_at,
                       created_at, updated_at, version)
VALUES ('30000000-0000-0000-0000-000000000001', 'Atlas Digital Labs',
        'Synthetic verified company used only for local RecruitAI demonstrations.',
        'Software', 'https://example.test/atlas', 'Casablanca', 'MA', 'VERIFIED',
        '10000000-0000-0000-0000-000000000004', '2026-01-02T00:00:00Z',
        '2026-01-01T00:00:00Z', '2026-01-02T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO company_memberships (id, user_id, company_id, membership_role, active,
                                 created_at, updated_at, version)
VALUES
    ('40000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002',
     '30000000-0000-0000-0000-000000000001', 'RECRUITER', true,
     '2026-01-02T00:00:00Z', '2026-01-02T00:00:00Z', 0),
    ('40000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000003',
     '30000000-0000-0000-0000-000000000001', 'COMPANY_ADMIN', true,
     '2026-01-02T00:00:00Z', '2026-01-02T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO skills (id, normalized_name, display_name)
VALUES
    ('50000000-0000-0000-0000-000000000001', 'spring boot', 'Spring Boot'),
    ('50000000-0000-0000-0000-000000000002', 'postgresql', 'PostgreSQL'),
    ('50000000-0000-0000-0000-000000000003', 'react', 'React'),
    ('50000000-0000-0000-0000-000000000004', 'docker', 'Docker'),
    ('50000000-0000-0000-0000-000000000005', 'python', 'Python')
ON CONFLICT (id) DO NOTHING;

INSERT INTO languages (id, normalized_name, display_name)
VALUES ('60000000-0000-0000-0000-000000000001', 'english', 'English')
ON CONFLICT (id) DO NOTHING;

INSERT INTO candidate_profiles (id, user_id, city, country, headline, summary,
                                total_experience_years, education_level, profile_visibility,
                                source_analysis_id, profile_revision, created_at, updated_at, version)
VALUES ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
        'Casablanca', 'MA', 'Backend engineer',
        'Synthetic candidate with Java, Spring Boot, PostgreSQL, React, and Docker experience.',
        5.00, 'BACHELOR', 'DISCOVERABLE', NULL, 1,
        '2026-01-03T00:00:00Z', '2026-01-03T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO candidate_skills (candidate_profile_id, skill_id, proficiency_level, years_of_experience, source)
VALUES
    ('20000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', 'ADVANCED', 4.00, 'AI_REVIEWED'),
    ('20000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000002', 'ADVANCED', 4.00, 'AI_REVIEWED'),
    ('20000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000003', 'INTERMEDIATE', 2.00, 'AI_REVIEWED'),
    ('20000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000004', 'ADVANCED', 3.00, 'AI_REVIEWED')
ON CONFLICT DO NOTHING;

INSERT INTO candidate_languages (candidate_profile_id, language_id, level)
VALUES ('20000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001', 'FLUENT')
ON CONFLICT DO NOTHING;

INSERT INTO experiences (id, candidate_profile_id, job_title, company_name, start_date,
                         end_date, current, description, position)
VALUES ('21000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001',
        'Backend Engineer', 'Synthetic Systems', '2021-01-01', NULL, true,
        'Built Java services and PostgreSQL-backed applications.', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO education (id, candidate_profile_id, degree, field_of_study, institution,
                       level, start_date, end_date, position)
VALUES ('22000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001',
        'Bachelor of Engineering', 'Computer Science', 'Example Technical University',
        'BACHELOR', '2017-09-01', '2020-06-01', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO candidate_preferred_titles (candidate_profile_id, normalized_title, display_title)
VALUES ('20000000-0000-0000-0000-000000000001', 'backend engineer', 'Backend Engineer')
ON CONFLICT DO NOTHING;

INSERT INTO candidate_preferred_locations (candidate_profile_id, country, city_key, city)
VALUES ('20000000-0000-0000-0000-000000000001', 'MA', 'casablanca', 'Casablanca')
ON CONFLICT DO NOTHING;

INSERT INTO candidate_preferred_work_modes (candidate_profile_id, work_mode)
VALUES ('20000000-0000-0000-0000-000000000001', 'HYBRID'),
       ('20000000-0000-0000-0000-000000000001', 'REMOTE')
ON CONFLICT DO NOTHING;

INSERT INTO candidate_preferred_contract_types (candidate_profile_id, contract_type)
VALUES ('20000000-0000-0000-0000-000000000001', 'FULL_TIME')
ON CONFLICT DO NOTHING;

INSERT INTO jobs (id, company_id, created_by_user_id, title, description, city, country,
                  work_mode, contract_type, minimum_experience_years, education_level, status,
                  application_deadline, published_at, content_revision, created_at, updated_at, version)
VALUES
    ('70000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000001',
     '10000000-0000-0000-0000-000000000003', 'Senior Spring Boot Engineer',
     'Build PostgreSQL-backed Spring Boot services and ship them with Docker.',
     'Casablanca', 'MA', 'HYBRID', 'FULL_TIME', 4.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31T23:59:59Z', '2026-01-04T00:00:00Z', 1,
     '2026-01-04T00:00:00Z', '2026-01-04T00:00:00Z', 0),
    ('70000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000001',
     '10000000-0000-0000-0000-000000000002', 'Full Stack Developer',
     'Develop React interfaces backed by Java services and PostgreSQL.',
     'Casablanca', 'MA', 'REMOTE', 'FULL_TIME', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31T23:59:59Z', '2026-01-05T00:00:00Z', 1,
     '2026-01-05T00:00:00Z', '2026-01-05T00:00:00Z', 0),
    ('70000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000001',
     '10000000-0000-0000-0000-000000000002', 'Python Data Analyst',
     'Analyze operational data using Python and PostgreSQL.',
     'Rabat', 'MA', 'ONSITE', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31T23:59:59Z', '2026-01-06T00:00:00Z', 1,
     '2026-01-06T00:00:00Z', '2026-01-06T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO job_skills (job_id, skill_id, required, weight)
VALUES
    ('70000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', true, 3),
    ('70000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000002', true, 2),
    ('70000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000004', false, 1),
    ('70000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000003', true, 3),
    ('70000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000001', false, 1),
    ('70000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000002', true, 2),
    ('70000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000005', true, 3),
    ('70000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000002', false, 1)
ON CONFLICT DO NOTHING;

INSERT INTO job_languages (job_id, language_id, minimum_level, required)
SELECT job_id, '60000000-0000-0000-0000-000000000001', 'ADVANCED', true
FROM (VALUES
    ('70000000-0000-0000-0000-000000000001'::uuid),
    ('70000000-0000-0000-0000-000000000002'::uuid),
    ('70000000-0000-0000-0000-000000000003'::uuid)
) seeded_jobs(job_id)
ON CONFLICT DO NOTHING;

INSERT INTO cv_documents (id, candidate_profile_id, original_filename, stored_filename,
                          storage_key, mime_type, size_bytes, primary_cv, uploaded_at, version)
VALUES ('80000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001',
        'synthetic-candidate-cv.pdf', 'seed-candidate-cv.pdf', 'seed-candidate-cv.pdf',
        'application/pdf', 1, true, '2026-01-03T00:00:00Z', 0)
ON CONFLICT (id) DO NOTHING;

INSERT INTO cv_analyses (id, cv_document_id, candidate_profile_id, attempt_number, status,
                         extracted_text, structured_result, provider, model, captured_profile_version,
                         imported_profile_version, retry_count, created_at, started_at, completed_at)
VALUES ('81000000-0000-0000-0000-000000000001', '80000000-0000-0000-0000-000000000001',
        '20000000-0000-0000-0000-000000000001', 1, 'COMPLETED',
        'Synthetic local seed CV. No real personal data.',
        '{"suggestedJobTitle":"Backend Engineer","professionalSummary":"Synthetic candidate profile for local demonstration.","experienceYears":5.00,"skills":["Spring Boot","PostgreSQL","React","Docker"],"education":[],"experiences":[],"certifications":[],"languages":[{"name":"English","level":"FLUENT"}]}'::jsonb,
        '${aiProvider}', '${aiEmbeddingModel}', 0, 1, 0,
        '2026-01-03T00:00:00Z', '2026-01-03T00:00:01Z', '2026-01-03T00:00:02Z')
ON CONFLICT (id) DO NOTHING;

UPDATE candidate_profiles
SET source_analysis_id = '81000000-0000-0000-0000-000000000001'
WHERE id = '20000000-0000-0000-0000-000000000001' AND source_analysis_id IS NULL;

INSERT INTO candidate_embeddings (id, candidate_profile_id, source_analysis_id, provider, model,
                                  model_revision, dimensions, input_hash, embedding, status,
                                  source_revision, retry_count, generated_at, matching_status,
                                  matching_updated_at, last_scoring_version, created_at, updated_at)
VALUES ('82000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001',
        '81000000-0000-0000-0000-000000000001', '${aiProvider}', '${aiEmbeddingModel}',
        '${aiModelRevision}', ${aiDimensions}, decode(repeat('01', 32), 'hex'),
        array_fill(1::real, ARRAY[${aiDimensions}])::vector, 'READY', 1, 0,
        '2026-01-03T00:00:03Z', 'READY', '2026-01-06T00:00:00Z', '${scoringVersion}',
        '2026-01-03T00:00:03Z', '2026-01-06T00:00:00Z')
ON CONFLICT (id) DO NOTHING;

INSERT INTO job_embeddings (id, job_id, provider, model, model_revision, dimensions, input_hash,
                            embedding, status, source_revision, retry_count, generated_at,
                            matching_status, matching_updated_at, last_scoring_version, created_at, updated_at)
SELECT embedding_id, job_id, '${aiProvider}', '${aiEmbeddingModel}', '${aiModelRevision}',
       ${aiDimensions}, input_hash, array_fill(1::real, ARRAY[${aiDimensions}])::vector,
       'READY', 1, 0, '2026-01-06T00:00:00Z', 'READY', '2026-01-06T00:00:00Z',
       '${scoringVersion}', '2026-01-06T00:00:00Z', '2026-01-06T00:00:00Z'
FROM (VALUES
    ('83000000-0000-0000-0000-000000000001'::uuid, '70000000-0000-0000-0000-000000000001'::uuid, decode(repeat('02', 32), 'hex')),
    ('83000000-0000-0000-0000-000000000002'::uuid, '70000000-0000-0000-0000-000000000002'::uuid, decode(repeat('03', 32), 'hex')),
    ('83000000-0000-0000-0000-000000000003'::uuid, '70000000-0000-0000-0000-000000000003'::uuid, decode(repeat('04', 32), 'hex'))
) seeded_embeddings(embedding_id, job_id, input_hash)
ON CONFLICT (id) DO NOTHING;

INSERT INTO match_results (id, candidate_profile_id, job_id, source_analysis_id,
                           profile_revision, job_revision, provider, model, model_revision,
                           dimensions, scoring_version, total_score,
                           skill_score, skill_applicable, skill_weight,
                           experience_score, experience_applicable, experience_weight,
                           education_score, education_applicable, education_weight,
                           location_score, location_applicable, location_weight,
                           language_score, language_applicable, language_weight,
                           semantic_score, semantic_applicable, semantic_weight,
                           component_evidence, explanation, calculated_at)
VALUES
    ('90000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001',
     '70000000-0000-0000-0000-000000000001', '81000000-0000-0000-0000-000000000001',
     1, 1, '${aiProvider}', '${aiEmbeddingModel}', '${aiModelRevision}', ${aiDimensions}, '${scoringVersion}', 96.75,
     95, true, 0.45, 100, true, 0.20, 100, true, 0.10, 100, true, 0.10,
     100, true, 0.05, 100, true, 0.10,
     '{"skill":{"evidence":"All required backend skills match."},"experience":{"evidence":"Experience exceeds the requirement."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Hybrid Casablanca preference matches."},"language":{"evidence":"English requirement is met."},"semantic":{"evidence":"Profile and job meaning are strongly aligned."}}'::jsonb,
     'Strong match: required backend skills, experience, education, location, and language align.',
     '2026-01-06T00:00:00Z'),
    ('90000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000001',
     '70000000-0000-0000-0000-000000000002', '81000000-0000-0000-0000-000000000001',
     1, 1, '${aiProvider}', '${aiEmbeddingModel}', '${aiModelRevision}', ${aiDimensions}, '${scoringVersion}', 78.00,
     60, true, 0.45, 80, true, 0.20, 100, true, 0.10, 100, true, 0.10,
     100, true, 0.05, 100, true, 0.10,
     '{"skill":{"evidence":"React and Spring Boot match; depth is mixed."},"experience":{"evidence":"Experience meets the minimum."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Remote preference matches."},"language":{"evidence":"English requirement is met."},"semantic":{"evidence":"The full-stack role is related to the profile."}}'::jsonb,
     'Partial match: relevant full-stack skills with a lower structured skill fit.',
     '2026-01-06T00:00:00Z'),
    ('90000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000001',
     '70000000-0000-0000-0000-000000000003', '81000000-0000-0000-0000-000000000001',
     1, 1, '${aiProvider}', '${aiEmbeddingModel}', '${aiModelRevision}', ${aiDimensions}, '${scoringVersion}', 49.00,
     20, true, 0.45, 50, true, 0.20, 100, true, 0.10, 50, true, 0.10,
     100, true, 0.05, 100, true, 0.10,
     '{"skill":{"evidence":"Python is missing; PostgreSQL is shared."},"experience":{"evidence":"Experience is only partly relevant."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Onsite Rabat does not match the preferred city."},"language":{"evidence":"English requirement is met."},"semantic":{"evidence":"The role has limited overlap with the backend profile."}}'::jsonb,
     'Low match: the required Python skill and preferred location do not align.',
     '2026-01-06T00:00:00Z')
ON CONFLICT (id) DO NOTHING;

INSERT INTO match_skill_details (id, match_result_id, skill_id, skill_name, match_type)
VALUES
    ('91000000-0000-0000-0000-000000000001', '90000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', 'Spring Boot', 'MATCHED'),
    ('91000000-0000-0000-0000-000000000002', '90000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000002', 'PostgreSQL', 'MATCHED'),
    ('91000000-0000-0000-0000-000000000003', '90000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000004', 'Docker', 'MATCHED'),
    ('91000000-0000-0000-0000-000000000004', '90000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000003', 'React', 'MATCHED'),
    ('91000000-0000-0000-0000-000000000005', '90000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000002', 'PostgreSQL', 'MATCHED'),
    ('91000000-0000-0000-0000-000000000006', '90000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000005', 'Python', 'MISSING_REQUIRED'),
    ('91000000-0000-0000-0000-000000000007', '90000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000002', 'PostgreSQL', 'MATCHED')
ON CONFLICT (id) DO NOTHING;
