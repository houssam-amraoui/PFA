-- Synthetic local demonstration data. Loaded only with the explicit local-seed profile.
-- The shared password for these accounts is documented and is not a production secret.

INSERT IGNORE INTO users (id, first_name, last_name, email, password_hash, role, enabled,
                   email_verified_at, security_version, terms_version, terms_accepted_at,
                   created_at, updated_at, version)
VALUES
    ('00000000-0000-0000-0000-000000000001', 'Casey', 'Candidate', 'candidate@recruitai.local',
     '${seedPasswordHash}', 'CANDIDATE', true, '2026-01-01 00:00:00', 0, '2026-01',
     '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000002', 'Riley', 'Recruiter', 'recruiter@recruitai.local',
     '${seedPasswordHash}', 'RECRUITER', true, '2026-01-01 00:00:00', 0, '2026-01',
     '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000003', 'Avery', 'Administrator', 'company-admin@recruitai.local',
     '${seedPasswordHash}', 'COMPANY_ADMIN', true, '2026-01-01 00:00:00', 0, '2026-01',
     '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000004', 'Parker', 'Platform', 'platform-admin@recruitai.local',
     '${seedPasswordHash}', 'PLATFORM_ADMIN', true, '2026-01-01 00:00:00', 0, '2026-01',
     '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 0);

INSERT IGNORE INTO companies (id, name, description, industry, website, city, country,
                       verification_status, verification_decided_by, verification_decided_at,
                       created_at, updated_at, version)
VALUES ('00000000-0000-0000-0000-000000000001', 'Atlas Digital Labs',
        'Synthetic verified company used only for local RecruitAI demonstrations.',
        'Software', 'https://example.test/atlas', 'Casablanca', 'MA', 'VERIFIED',
        '00000000-0000-0000-0000-000000000004', '2026-01-02 00:00:00',
        '2026-01-01 00:00:00', '2026-01-02 00:00:00', 0);

INSERT IGNORE INTO company_memberships (id, user_id, company_id, membership_role, active,
                                 created_at, updated_at, version)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002',
     '00000000-0000-0000-0000-000000000001', 'RECRUITER', true,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000003',
     '00000000-0000-0000-0000-000000000001', 'COMPANY_ADMIN', true,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00', 0);

INSERT IGNORE INTO skills (id, normalized_name, display_name)
VALUES
    ('00000000-0000-0000-0000-000000000001', 'spring boot', 'Spring Boot'),
    ('00000000-0000-0000-0000-000000000002', 'mysql', 'MySQL'),
    ('00000000-0000-0000-0000-000000000003', 'react', 'React'),
    ('00000000-0000-0000-0000-000000000004', 'docker', 'Docker'),
    ('00000000-0000-0000-0000-000000000005', 'python', 'Python'),
    ('00000000-0000-0000-0000-000000000006', 'java', 'Java'),
    ('00000000-0000-0000-0000-000000000007', 'typescript', 'TypeScript'),
    ('00000000-0000-0000-0000-000000000008', 'node.js', 'Node.js'),
    ('00000000-0000-0000-0000-000000000009', 'angular', 'Angular'),
    ('00000000-0000-0000-0000-000000000010', 'vue.js', 'Vue.js'),
    ('00000000-0000-0000-0000-000000000011', 'c#', 'C#'),
    ('00000000-0000-0000-0000-000000000012', '.net', '.NET'),
    ('00000000-0000-0000-0000-000000000013', 'php', 'PHP'),
    ('00000000-0000-0000-0000-000000000014', 'laravel', 'Laravel'),
    ('00000000-0000-0000-0000-000000000015', 'flutter', 'Flutter'),
    ('00000000-0000-0000-0000-000000000016', 'kotlin', 'Kotlin'),
    ('00000000-0000-0000-0000-000000000017', 'swift', 'Swift'),
    ('00000000-0000-0000-0000-000000000018', 'aws', 'AWS'),
    ('00000000-0000-0000-0000-000000000019', 'kubernetes', 'Kubernetes'),
    ('00000000-0000-0000-0000-000000000020', 'terraform', 'Terraform'),
    ('00000000-0000-0000-0000-000000000021', 'go', 'Go'),
    ('00000000-0000-0000-0000-000000000022', 'rust', 'Rust'),
    ('00000000-0000-0000-0000-000000000023', 'django', 'Django'),
    ('00000000-0000-0000-0000-000000000024', 'fastapi', 'FastAPI'),
    ('00000000-0000-0000-0000-000000000025', 'mongodb', 'MongoDB'),
    ('00000000-0000-0000-0000-000000000026', 'redis', 'Redis'),
    ('00000000-0000-0000-0000-000000000027', 'graphql', 'GraphQL'),
    ('00000000-0000-0000-0000-000000000028', 'react native', 'React Native'),
    ('00000000-0000-0000-0000-000000000029', 'jenkins', 'Jenkins'),
    ('00000000-0000-0000-0000-000000000030', 'linux', 'Linux');

INSERT IGNORE INTO languages (id, normalized_name, display_name)
VALUES ('00000000-0000-0000-0000-000000000001', 'english', 'English');

INSERT IGNORE INTO candidate_profiles (id, user_id, city, country, headline, summary,
                                total_experience_years, education_level, profile_visibility,
                                source_analysis_id, profile_revision, created_at, updated_at, version)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
        'Casablanca', 'MA', 'Backend engineer',
        'Synthetic candidate with Java, Spring Boot, MySQL, React, and Docker experience.',
        5.00, 'BACHELOR', 'DISCOVERABLE', NULL, 1,
        '2026-01-03 00:00:00', '2026-01-03 00:00:00', 0);

INSERT IGNORE INTO candidate_skills (candidate_profile_id, skill_id, proficiency_level, years_of_experience, source)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'ADVANCED', 4.00, 'AI_REVIEWED'),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', 'ADVANCED', 4.00, 'AI_REVIEWED'),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000003', 'INTERMEDIATE', 2.00, 'AI_REVIEWED'),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000004', 'ADVANCED', 3.00, 'AI_REVIEWED');

INSERT IGNORE INTO candidate_languages (candidate_profile_id, language_id, level)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'FLUENT');

INSERT IGNORE INTO experiences (id, candidate_profile_id, job_title, company_name, start_date,
                         end_date, current, description, position)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
        'Backend Engineer', 'Synthetic Systems', '2021-01-01', NULL, true,
        'Built Java services and MySQL-backed applications.', 0);

INSERT IGNORE INTO education (id, candidate_profile_id, degree, field_of_study, institution,
                       level, start_date, end_date, position)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
        'Bachelor of Engineering', 'Computer Science', 'Example Technical University',
        'BACHELOR', '2017-09-01', '2020-06-01', 0);

INSERT IGNORE INTO candidate_preferred_titles (candidate_profile_id, normalized_title, display_title)
VALUES ('00000000-0000-0000-0000-000000000001', 'backend engineer', 'Backend Engineer');

INSERT IGNORE INTO candidate_preferred_locations (candidate_profile_id, country, city_key, city)
VALUES ('00000000-0000-0000-0000-000000000001', 'MA', 'casablanca', 'Casablanca');

INSERT IGNORE INTO candidate_preferred_work_modes (candidate_profile_id, work_mode)
VALUES ('00000000-0000-0000-0000-000000000001', 'HYBRID'),
       ('00000000-0000-0000-0000-000000000001', 'REMOTE');

INSERT IGNORE INTO candidate_preferred_contract_types (candidate_profile_id, contract_type)
VALUES ('00000000-0000-0000-0000-000000000001', 'FULL_TIME');

INSERT IGNORE INTO jobs (id, company_id, created_by_user_id, title, description, city, country,
                  work_mode, contract_type, minimum_experience_years, education_level, status,
                  application_deadline, published_at, content_revision, created_at, updated_at, version)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Senior Spring Boot Engineer',
     'Build MySQL-backed Spring Boot services and ship them with Docker.',
     'Casablanca', 'MA', 'HYBRID', 'FULL_TIME', 4.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-04 00:00:00', 1,
     '2026-01-04 00:00:00', '2026-01-04 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Full Stack Developer',
     'Develop React interfaces backed by Java services and MySQL.',
     'Casablanca', 'MA', 'REMOTE', 'FULL_TIME', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-05 00:00:00', 1,
     '2026-01-05 00:00:00', '2026-01-05 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Python Data Analyst',
     'Analyze operational data using Python and MySQL.',
     'Rabat', 'MA', 'ONSITE', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-06 00:00:00', 1,
     '2026-01-06 00:00:00', '2026-01-06 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'React TypeScript Frontend Developer',
     'Build accessible, responsive product interfaces with React, TypeScript, and GraphQL.',
     'Casablanca', 'MA', 'HYBRID', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-07 00:00:00', 1,
     '2026-01-07 00:00:00', '2026-01-07 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Node.js API Developer',
     'Design TypeScript APIs with Node.js, MySQL, Redis, and Docker.',
     NULL, NULL, 'REMOTE', 'FULL_TIME', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-08 00:00:00', 1,
     '2026-01-08 00:00:00', '2026-01-08 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Angular .NET Full Stack Engineer',
     'Deliver enterprise applications using Angular, C#, .NET, and MySQL.',
     'Rabat', 'MA', 'HYBRID', 'FULL_TIME', 4.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-09 00:00:00', 1,
     '2026-01-09 00:00:00', '2026-01-09 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Vue.js Frontend Engineer',
     'Create modern web experiences with Vue.js, TypeScript, and GraphQL.',
     'Marrakech', 'MA', 'REMOTE', 'CONTRACT', 2.00, 'ASSOCIATE', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-10 00:00:00', 1,
     '2026-01-10 00:00:00', '2026-01-10 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Laravel PHP Developer',
     'Develop maintainable business platforms with PHP, Laravel, MySQL, and Redis.',
     'Casablanca', 'MA', 'ONSITE', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-11 00:00:00', 1,
     '2026-01-11 00:00:00', '2026-01-11 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Flutter Mobile Developer',
     'Build cross-platform mobile applications with Flutter and integrate REST APIs.',
     NULL, NULL, 'REMOTE', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-12 00:00:00', 1,
     '2026-01-12 00:00:00', '2026-01-12 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000010', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Android Kotlin Developer',
     'Create native Android products with Kotlin and reliable backend integrations.',
     'Casablanca', 'MA', 'HYBRID', 'FULL_TIME', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-13 00:00:00', 1,
     '2026-01-13 00:00:00', '2026-01-13 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'iOS Swift Developer',
     'Develop polished native iOS applications using Swift and API-driven architecture.',
     'Rabat', 'MA', 'HYBRID', 'CONTRACT', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-14 00:00:00', 1,
     '2026-01-14 00:00:00', '2026-01-14 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'DevOps Cloud Engineer',
     'Automate AWS infrastructure with Terraform, Kubernetes, Docker, and Jenkins.',
     NULL, NULL, 'REMOTE', 'FULL_TIME', 4.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-15 00:00:00', 1,
     '2026-01-15 00:00:00', '2026-01-15 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Go Microservices Engineer',
     'Build efficient Go services backed by MySQL, Redis, Docker, and Kubernetes.',
     'Tangier', 'MA', 'HYBRID', 'FULL_TIME', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-16 00:00:00', 1,
     '2026-01-16 00:00:00', '2026-01-16 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Rust Systems Developer',
     'Implement safe, high-performance services in Rust on Linux with MySQL.',
     NULL, NULL, 'REMOTE', 'CONTRACT', 4.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-17 00:00:00', 1,
     '2026-01-17 00:00:00', '2026-01-17 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Django Backend Developer',
     'Build secure Python web applications with Django, MySQL, and Docker.',
     'Fes', 'MA', 'HYBRID', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-18 00:00:00', 1,
     '2026-01-18 00:00:00', '2026-01-18 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'FastAPI Machine Learning API Engineer',
     'Productionize Python models behind FastAPI services using Docker and MySQL.',
     NULL, NULL, 'REMOTE', 'FULL_TIME', 3.00, 'MASTER', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-19 00:00:00', 1,
     '2026-01-19 00:00:00', '2026-01-19 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000017', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'React Native Mobile Engineer',
     'Ship cross-platform mobile features with React Native, TypeScript, and GraphQL.',
     'Casablanca', 'MA', 'HYBRID', 'FULL_TIME', 2.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-20 00:00:00', 1,
     '2026-01-20 00:00:00', '2026-01-20 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000018', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'Junior Java Developer',
     'Join a delivery team building Java and Spring Boot services with MySQL.',
     'Casablanca', 'MA', 'ONSITE', 'FULL_TIME', 0.00, 'ASSOCIATE', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-21 00:00:00', 1,
     '2026-01-21 00:00:00', '2026-01-21 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000019', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', 'Cloud Platform Intern',
     'Learn AWS, Linux, Docker, and infrastructure automation alongside platform engineers.',
     'Rabat', 'MA', 'HYBRID', 'INTERNSHIP', 0.00, 'NONE', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-22 00:00:00', 1,
     '2026-01-22 00:00:00', '2026-01-22 00:00:00', 0),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', 'MongoDB Node.js Developer',
     'Develop event-driven Node.js applications with TypeScript, MongoDB, and Redis.',
     NULL, NULL, 'REMOTE', 'CONTRACT', 3.00, 'BACHELOR', 'PUBLISHED',
     '2099-12-31 23:59:59', '2026-01-23 00:00:00', 1,
     '2026-01-23 00:00:00', '2026-01-23 00:00:00', 0);

INSERT IGNORE INTO job_skills (job_id, skill_id, required, weight)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', true, 3),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', true, 2),
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000004', false, 1),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000003', true, 3),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', false, 1),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000002', true, 2),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000005', true, 3),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000002', false, 1),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000003', true, 3),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000007', true, 3),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000027', false, 1),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000008', true, 3),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000007', true, 2),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000002', true, 2),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000026', false, 1),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000009', true, 3),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000011', true, 2),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000012', true, 3),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000002', false, 1),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000010', true, 3),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000007', true, 2),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000027', false, 1),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000013', true, 3),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000014', true, 3),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000002', true, 1),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000026', false, 1),
    ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000015', true, 3),
    ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000007', false, 1),
    ('00000000-0000-0000-0000-000000000010', '00000000-0000-0000-0000-000000000016', true, 3),
    ('00000000-0000-0000-0000-000000000010', '00000000-0000-0000-0000-000000000006', false, 1),
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000017', true, 3),
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000027', false, 1),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000018', true, 3),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000019', true, 3),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000020', true, 2),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000004', true, 2),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000029', false, 1),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000021', true, 3),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000002', true, 2),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000026', false, 1),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000019', false, 1),
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000022', true, 3),
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000030', true, 2),
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000002', false, 1),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000005', true, 2),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000023', true, 3),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000002', true, 2),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000004', false, 1),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000005', true, 3),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000024', true, 3),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000004', true, 1),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000002', false, 1),
    ('00000000-0000-0000-0000-000000000017', '00000000-0000-0000-0000-000000000028', true, 3),
    ('00000000-0000-0000-0000-000000000017', '00000000-0000-0000-0000-000000000007', true, 2),
    ('00000000-0000-0000-0000-000000000017', '00000000-0000-0000-0000-000000000027', false, 1),
    ('00000000-0000-0000-0000-000000000018', '00000000-0000-0000-0000-000000000006', true, 3),
    ('00000000-0000-0000-0000-000000000018', '00000000-0000-0000-0000-000000000001', true, 2),
    ('00000000-0000-0000-0000-000000000018', '00000000-0000-0000-0000-000000000002', false, 1),
    ('00000000-0000-0000-0000-000000000019', '00000000-0000-0000-0000-000000000018', true, 2),
    ('00000000-0000-0000-0000-000000000019', '00000000-0000-0000-0000-000000000030', true, 2),
    ('00000000-0000-0000-0000-000000000019', '00000000-0000-0000-0000-000000000004', false, 1),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000008', true, 3),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000007', true, 2),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000025', true, 2),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000026', false, 1);

INSERT IGNORE INTO job_languages (job_id, language_id, minimum_level, required)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000008', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000009', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000010', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000011', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000013', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000014', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000015', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000016', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000017', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000018', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000019', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true),
    ('00000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000001', 'ADVANCED', true);

INSERT IGNORE INTO cv_documents (id, candidate_profile_id, original_filename, stored_filename,
                          storage_key, mime_type, size_bytes, primary_cv, uploaded_at, version)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
        'synthetic-candidate-cv.pdf', 'seed-candidate-cv.pdf', 'seed-candidate-cv.pdf',
        'application/pdf', 1, true, '2026-01-03 00:00:00', 0);

INSERT IGNORE INTO cv_analyses (id, cv_document_id, candidate_profile_id, attempt_number, status,
                         extracted_text, structured_result, provider, model, captured_profile_version,
                         imported_profile_version, retry_count, created_at, started_at, completed_at)
VALUES ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
        '00000000-0000-0000-0000-000000000001', 1, 'COMPLETED',
        'Synthetic local seed CV. No real personal data.',
        '{"suggestedJobTitle":"Backend Engineer","professionalSummary":"Synthetic candidate profile for local demonstration.","experienceYears":5.00,"skills":["Spring Boot","MySQL","React","Docker"],"education":[],"experiences":[],"certifications":[],"languages":[{"name":"English","level":"FLUENT"}]}',
        lower(replace('${aiProvider}', '_', '-')), '${aiChatModel}', 0, 1, 0,
        '2026-01-03 00:00:00', '2026-01-03 00:00:01', '2026-01-03 00:00:02');

UPDATE candidate_profiles
SET source_analysis_id = '00000000-0000-0000-0000-000000000001'
WHERE id = '00000000-0000-0000-0000-000000000001' AND source_analysis_id IS NULL;

INSERT IGNORE INTO match_results (id, candidate_profile_id, job_id, source_analysis_id,
                           profile_revision, job_revision, scoring_version, total_score,
                           skill_score, skill_applicable, skill_weight,
                           experience_score, experience_applicable, experience_weight,
                           education_score, education_applicable, education_weight,
                           location_score, location_applicable, location_weight,
                           language_score, language_applicable, language_weight,
                           component_evidence, explanation, calculated_at)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
     1, 1, '${scoringVersion}', 97.50,
     95, true, 0.50, 100, true, 0.22, 100, true, 0.11, 100, true, 0.11,
     100, true, 0.06,
     '{"skill":{"evidence":"All required backend skills match."},"experience":{"evidence":"Experience exceeds the requirement."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Hybrid Casablanca preference matches."},"language":{"evidence":"English requirement is met."}}',
     'Strong match: required backend skills, experience, education, location, and language align.',
     '2026-01-06 00:00:00'),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001',
     1, 1, '${scoringVersion}', 75.60,
     60, true, 0.50, 80, true, 0.22, 100, true, 0.11, 100, true, 0.11,
     100, true, 0.06,
     '{"skill":{"evidence":"React and Spring Boot match; depth is mixed."},"experience":{"evidence":"Experience meets the minimum."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Remote preference matches."},"language":{"evidence":"English requirement is met."}}',
     'Partial match: relevant full-stack skills with a lower structured skill fit.',
     '2026-01-06 00:00:00'),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001',
     '00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001',
     1, 1, '${scoringVersion}', 43.50,
     20, true, 0.50, 50, true, 0.22, 100, true, 0.11, 50, true, 0.11,
     100, true, 0.06,
     '{"skill":{"evidence":"Python is missing; MySQL is shared."},"experience":{"evidence":"Experience is only partly relevant."},"education":{"evidence":"Education requirement is met."},"location":{"evidence":"Onsite Rabat does not match the preferred city."},"language":{"evidence":"English requirement is met."}}',
     'Low match: the required Python skill and preferred location do not align.',
     '2026-01-06 00:00:00');

-- Repeatable migrations must also repair rows inserted by an earlier seed version.
-- Runtime provider identities are canonical lower-kebab-case values (for example, lm-studio),
-- while the configuration selector uses enum-style LM_STUDIO.
UPDATE cv_analyses
SET provider = lower(replace('${aiProvider}', '_', '-'))
WHERE id = '00000000-0000-0000-0000-000000000001';

INSERT IGNORE INTO match_skill_details (id, match_result_id, skill_id, skill_name, match_type)
VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'Spring Boot', 'MATCHED'),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002', 'MySQL', 'MATCHED'),
    ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000004', 'Docker', 'MATCHED'),
    ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000003', 'React', 'MATCHED'),
    ('00000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000002', 'MySQL', 'MATCHED'),
    ('00000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000005', 'Python', 'MISSING_REQUIRED'),
    ('00000000-0000-0000-0000-000000000007', '00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000002', 'MySQL', 'MATCHED');
