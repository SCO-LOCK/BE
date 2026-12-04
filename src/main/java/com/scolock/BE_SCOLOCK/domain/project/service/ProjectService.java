package com.scolock.BE_SCOLOCK.domain.project.service;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaVersionRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaFileService;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaFileValidator;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaFileValidator.ValidatedFile;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaVersionService;
import com.scolock.BE_SCOLOCK.domain.guest.entity.GuestUser;
import com.scolock.BE_SCOLOCK.domain.guest.repository.GuestUserRepository;
import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectRequest;
import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectDetailResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectList;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.project.repository.ProjectRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final GuestUserRepository guestUserRepository;
    private final CriteriaVersionRepository criteriaVersionRepository;
    private final CriteriaFileValidator criteriaFileValidator;
    private final CriteriaFileService criteriaFileService;
    private final CriteriaVersionService criteriaVersionService;

    public Project getProjectById(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.PROJECT_NOT_FOUND));
    }

    public Project getOwnedProject(Long projectId, Long guestUserId) {
        Project project = getProjectById(projectId);
        GuestUser guestOwner = project.getGuestOwner();
        if (guestOwner == null || !guestOwner.getId().equals(guestUserId)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        return project;
    }

    public ProjectDetailResponse getProjectDetail(Long projectId, Long guestUserId) {
        Project project = getOwnedProject(projectId, guestUserId);
        CriteriaVersion version = criteriaVersionService.getLatestCriteriaVersionByProjectId(projectId);
        if (version.getStatus() != CriteriaVersionStatus.CONFIRMED) {
            throw new GeneralException(ErrorStatus.CRITERIA_VERSION_NOT_CONFIRMED);
        }
        return ProjectDetailResponse.from(project);
    }

    @Transactional
    public CreateProjectResponse create(Long guestUserId, CreateProjectRequest input) {
        boolean hasText = StringUtils.hasText(input.criteriaText());
        boolean hasFile = input.file() != null && !input.file().isEmpty();

        // 기존 제작 기준인 텍스트나 파일 중 하나라도 있어야함.
        if (!hasText && !hasFile) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }

        GuestUser guestOwner = guestUserRepository.findById(guestUserId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.UNAUTHORIZED));

        List<ValidatedFile> files = criteriaFileValidator.validate(input.file());

        Project project = projectRepository.save(Project.builder()
                .guestOwner(guestOwner)
                .name(input.name().strip())
                .clientName(input.clientName() == null ? null : input.clientName().strip())
                .build());

        CriteriaVersion version = criteriaVersionRepository.save(
                CriteriaVersion.builder()
                        .project(project)
                        .versionNo(1) // 기본적으로 1
                        .sourceText(input.criteriaText()) // 텍스트로 작성된 제작 기준을 사용.
                        .build()
        );

        if (!files.isEmpty()) {
            criteriaFileService.store(version, files);
        }

        return new CreateProjectResponse(project.getId(), version.getId());
    }

    // 내 프로젝트 목록 조회 (현재 AI 제작 기준 분석이 완료된 프로젝트만 조회 가능합니다.)
    public List<ProjectList> getMyProjects(Long guestUserId) {
        return projectRepository
                .findLatestCriteriaVersionsByOwnerAndExtractionStatus(guestUserId, AiRunStatus.COMPLETED)
                .stream()
                .map(version -> ProjectList.from(version.getProject(), version.getStatus()))
                .toList();
    }
}
