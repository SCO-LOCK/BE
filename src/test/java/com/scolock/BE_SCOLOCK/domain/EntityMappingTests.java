package com.scolock.BE_SCOLOCK.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisItem;
import com.scolock.BE_SCOLOCK.domain.analysis.entity.RequestAnalysisRun;
import com.scolock.BE_SCOLOCK.domain.analysis.enums.RequestAnalysisClassification;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaExtractionRun;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaFile;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaItem;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.ExtractionStatus;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.enums.SocialProvider;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EntityMappingTests {

    @Autowired
    private EntityManager entityManager;

    @Test
    void persistsAllEntitiesWithRelationshipsDefaultsAuditingAndJson() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion version = persist(CriteriaVersion.builder()
                .project(project).versionNo(1).sourceText("제작 기준").build());
        CriteriaFile file = persist(CriteriaFile.builder().criteriaVersion(version)
                .storageKey("criteria/spec.pdf").originalFilename("spec.pdf")
                .mimeType("application/pdf").fileSizeBytes(1024L).build());
        ClientRequest request = persist(ClientRequest.builder()
                .project(project).requestText("수정 요청").build());
        String json = "{\"summary\":\"검토 필요\",\"count\":1}";
        RequestAnalysisRun run = persist(RequestAnalysisRun.builder().clientRequest(request)
                .criteriaVersion(version).resultJson(json).build());
        RequestAnalysisItem item = persist(RequestAnalysisItem.builder().analysisRun(run).itemOrder(1)
                .title("제작 정보 확인")
                .suggestedQuestion("어떤 정보가 필요한가요?").classification(RequestAnalysisClassification.MISSING_INFO)
                .reason("제작 반영에 필요한 정보 확인 필요").build());
        entityManager.flush();
        entityManager.clear();

        RequestAnalysisItem loaded = entityManager.find(RequestAnalysisItem.class, item.getId());
        RequestAnalysisRun loadedRun = loaded.getAnalysisRun();
        assertThat(loaded.getRequestExcerpt()).isNull();
        assertThat(loaded.getTitle()).isEqualTo("제작 정보 확인");
        assertThat(loaded.getClassification()).isEqualTo(RequestAnalysisClassification.MISSING_INFO);
        var mapper = JsonMapper.builder().build();
        assertThat(mapper.readTree(loadedRun.getResultJson())).isEqualTo(mapper.readTree(json));
        assertThat(loadedRun.getStatus()).isEqualTo(AiRunStatus.PENDING);
        assertThat(loadedRun.getClientRequest().getProject().getOwner().getId()).isEqualTo(owner.getId());
        CriteriaVersion loadedVersion = loadedRun.getCriteriaVersion();
        assertThat(loadedVersion.getId()).isEqualTo(version.getId());
        assertThat(loadedVersion.getSourceText()).isEqualTo("제작 기준");
        assertThat(loadedVersion.getStatus()).isEqualTo(CriteriaVersionStatus.DRAFT);
        assertThat(loadedVersion.getConfirmedAt()).isNull();
        assertThat(entityManager.find(CriteriaFile.class, file.getId()).getTextExtractionStatus())
                .isEqualTo(ExtractionStatus.PENDING);
        assertThat(owner.getCreatedAt()).isNotNull();
        assertThat(owner.getUpdatedAt()).isNotNull();
        assertThat(project.getCreatedAt()).isNotNull();
        assertThat(project.getUpdatedAt()).isNotNull();
        assertThat(version.getCreatedAt()).isNotNull();
        assertThat(version.getUpdatedAt()).isNotNull();
        assertThat(file.getCreatedAt()).isNotNull();
        assertThat(file.getUpdatedAt()).isNotNull();
        assertThat(request.getCreatedAt()).isNotNull();
        assertThat(request.getUpdatedAt()).isNotNull();
        assertThat(run.getCreatedAt()).isNotNull();
        assertThat(run.getUpdatedAt()).isNotNull();
    }

    @Test
    void mapsMultipleExtractionRunsForOneCriteriaVersion() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion version = persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        entityManager.flush();
        entityManager.createNativeQuery("""
                insert into criteria_extraction_runs (criteria_version_id, prompt_version, created_at, updated_at)
                values (:versionId, 'v1', current_timestamp, current_timestamp),
                       (:versionId, 'v2', current_timestamp, current_timestamp)
                """).setParameter("versionId", version.getId()).executeUpdate();

        var runs = entityManager.createQuery("""
                select r from CriteriaExtractionRun r where r.criteriaVersion.id = :versionId
                """, CriteriaExtractionRun.class).setParameter("versionId", version.getId()).getResultList();
        assertThat(runs).extracting(CriteriaExtractionRun::getPromptVersion).containsExactlyInAnyOrder("v1", "v2");
        assertThat(runs).extracting(CriteriaExtractionRun::getStatus).containsOnly(AiRunStatus.PENDING);
    }

    @Test
    void enforcesCriteriaItemOrderPerVersion() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion first = persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        CriteriaVersion second = persist(CriteriaVersion.builder().project(project).versionNo(2).build());
        String insert = """
                insert into criteria_items (criteria_version_id, item_order, title, content, created_at, updated_at)
                values (:versionId, 1, '화면 비율', '9:16 세로형', current_timestamp, current_timestamp)
                """;
        entityManager.createNativeQuery(insert).setParameter("versionId", first.getId()).executeUpdate();
        entityManager.createNativeQuery(insert).setParameter("versionId", second.getId()).executeUpdate();

        CriteriaItem item = entityManager.createQuery(
                        "select i from CriteriaItem i where i.criteriaVersion.id = :versionId", CriteriaItem.class)
                .setParameter("versionId", first.getId()).getSingleResult();
        assertThat(item.getItemOrder()).isEqualTo(1);
        assertThat(item.getTitle()).isEqualTo("화면 비율");
        assertThat(item.getContent()).isEqualTo("9:16 세로형");
        assertThatThrownBy(() -> entityManager.createNativeQuery(insert)
                .setParameter("versionId", first.getId()).executeUpdate()).isInstanceOf(PersistenceException.class);
    }

    @Test
    void rejectsInvalidAiRunStatusWrittenWithSql() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion version = persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        ClientRequest request = persist(ClientRequest.builder().project(project).requestText("요청").build());
        RequestAnalysisRun run = persist(
                RequestAnalysisRun.builder().clientRequest(request).criteriaVersion(version).build());
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> entityManager.createNativeQuery(
                        "update request_analysis_runs set status = :status where id = :id")
                .setParameter("status", "COMPLETEDD")
                .setParameter("id", run.getId())
                .executeUpdate()).isInstanceOf(PersistenceException.class);
    }

    @Test
    void includesUserInPersistence() {
        assertThat(entityManager.getMetamodel().getEntities())
                .anyMatch(entity -> entity.getName().equals("User"));
    }

    @Test
    void rejectsDuplicateVersionNumberWithinProject() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        assertThatThrownBy(() -> {
            persist(CriteriaVersion.builder().project(project).versionNo(1).build());
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void rejectsNullSuggestedQuestionInDatabase() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion version = persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        ClientRequest request = persist(ClientRequest.builder().project(project).requestText("요청").build());
        RequestAnalysisRun run = persist(
                RequestAnalysisRun.builder().clientRequest(request).criteriaVersion(version).build());
        RequestAnalysisItem item = persist(RequestAnalysisItem.builder().analysisRun(run).itemOrder(1)
                .title("색상 확인").classification(RequestAnalysisClassification.MISSING_INFO)
                .reason("색상 값 누락").suggestedQuestion("어떤 색상인가요?").build());
        entityManager.flush();

        assertThatThrownBy(() -> entityManager.createNativeQuery(
                        "update request_analysis_items set suggested_question = null where id = :id")
                .setParameter("id", item.getId()).executeUpdate())
                .isInstanceOf(PersistenceException.class)
                .hasRootCauseInstanceOf(java.sql.SQLIntegrityConstraintViolationException.class);
    }

    @Test
    void rejectsDuplicateItemOrderWithinAnalysis() {
        User owner = persistOwner();
        Project project = persist(Project.builder().owner(owner).name("프로젝트").build());
        CriteriaVersion version = persist(CriteriaVersion.builder().project(project).versionNo(1).build());
        ClientRequest request = persist(ClientRequest.builder().project(project).requestText("요청").build());
        RequestAnalysisRun run = persist(
                RequestAnalysisRun.builder().clientRequest(request).criteriaVersion(version).build());
        persist(RequestAnalysisItem.builder().analysisRun(run).itemOrder(1).requestExcerpt("요청")
                .title("요청 의미 확인").suggestedQuestion("어떤 의미인가요?")
                .classification(RequestAnalysisClassification.AMBIGUOUS).reason("요청 해석 확인 필요").build());
        assertThatThrownBy(() -> {
            persist(RequestAnalysisItem.builder().analysisRun(run).itemOrder(1).requestExcerpt("요청")
                    .title("제작 기준 변경 확인").suggestedQuestion("기준을 변경할까요?")
                    .classification(RequestAnalysisClassification.BASELINE_CHANGE).reason("기존 제작 기준 변경 가능성").build());
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void rejectsProjectWithoutOwnerInDatabase() {
        assertThatThrownBy(() -> entityManager.createNativeQuery("""
                insert into projects (owner_id, name, created_at, updated_at)
                values (null, '프로젝트', current_timestamp, current_timestamp)
                """).executeUpdate())
                .isInstanceOf(PersistenceException.class)
                .hasRootCauseInstanceOf(java.sql.SQLIntegrityConstraintViolationException.class);
    }

    @Test
    void preventsDeletingReferencedOwner() {
        User owner = persistOwner();
        persist(Project.builder().owner(owner).name("프로젝트").build());
        entityManager.flush();
        entityManager.clear();
        User referencedOwner = entityManager.find(User.class, owner.getId());
        assertThatThrownBy(() -> {
            entityManager.remove(referencedOwner);
            entityManager.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    private User persistOwner() {
        User user = User.builder().provider(SocialProvider.GOOGLE).providerId("project-owner").build();
        user.completeAgreement();
        return persist(user);
    }

    private <T> T persist(T entity) {
        entityManager.persist(entity);
        return entity;
    }
}
