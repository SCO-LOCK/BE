package com.scolock.BE_SCOLOCK.domain.project.service;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.CriteriaVersionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaVersionRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaVersionService;
import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectRequest;
import com.scolock.BE_SCOLOCK.domain.project.dto.CreateProjectResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectDetailResponse;
import com.scolock.BE_SCOLOCK.domain.project.dto.ProjectListResponse;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.project.repository.ProjectRepository;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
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
    private final UserRepository userRepository;
    private final CriteriaVersionRepository criteriaVersionRepository;
    private final CriteriaVersionService criteriaVersionService;

    public Project getProjectById(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.PROJECT_NOT_FOUND));
    }

    public Project getOwnedProject(Long projectId, Long userId) {
        Project project = getProjectById(projectId);
        if (!project.getOwner().getId().equals(userId)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        return project;
    }

    public ProjectDetailResponse getProjectDetail(Long projectId, Long userId) {
        Project project = getOwnedProject(projectId, userId);
        CriteriaVersion version = criteriaVersionService.getLatestCriteriaVersionByProjectId(projectId);
        if (version.getStatus() != CriteriaVersionStatus.CONFIRMED) {
            throw new GeneralException(ErrorStatus.CRITERIA_VERSION_NOT_CONFIRMED);
        }
        return new ProjectDetailResponse(project.getName(), project.getClientName());
    }

    @Transactional
    public CreateProjectResponse create(Long userId, CreateProjectRequest input) {
        boolean hasText = StringUtils.hasText(input.criteriaText());
        boolean hasFile = input.file() != null && !input.file().isEmpty();

        // 기존 제작 기준인 텍스트나 파일 중 하나라도 있어야함.
        if (!hasText && !hasFile) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_FOUND));

        Project project = projectRepository.save(Project.builder()
                .owner(owner)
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

        return new CreateProjectResponse(project.getId(), version.getId());
    }

    // 내 프로젝트 목록 조회 (현재 AI 제작 기준 분석이 완료된 프로젝트만 조회 가능합니다.)
    public List<ProjectListResponse> getMyProjects(Long userId) {
        return projectRepository
                .findAllByOwnerAndExtractionStatus(userId, AiRunStatus.COMPLETED)
                .stream()
                .map(project -> {
                    CriteriaVersion version = criteriaVersionRepository
                            .findFirstByProjectIdOrderByVersionNoDesc(project.getId())
                            .orElseThrow(() ->
                                    new GeneralException(ErrorStatus.CRITERIA_VERSION_NOT_FOUND));

                    return new ProjectListResponse(
                            project.getId(),
                            project.getName(),
                            project.getClientName(),
                            version.getStatus(),
                            project.getCreatedAt());
                })
                .toList();
    }
}
