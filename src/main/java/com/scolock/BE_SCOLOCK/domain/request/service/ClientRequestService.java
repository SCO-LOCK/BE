package com.scolock.BE_SCOLOCK.domain.request.service;

import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository;
import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository.RunStatus;
import com.scolock.BE_SCOLOCK.domain.project.entity.Project;
import com.scolock.BE_SCOLOCK.domain.project.service.ProjectService;
import com.scolock.BE_SCOLOCK.domain.request.dto.ClientRequestListResponse;
import com.scolock.BE_SCOLOCK.domain.request.dto.ClientRequestResponse;
import com.scolock.BE_SCOLOCK.domain.request.dto.ClientRequestSummary;
import com.scolock.BE_SCOLOCK.domain.request.dto.CreateClientRequestRequest;
import com.scolock.BE_SCOLOCK.domain.request.entity.ClientRequest;
import com.scolock.BE_SCOLOCK.domain.request.repository.ClientRequestRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClientRequestService {

    private final ProjectService projectService;
    private final ClientRequestRepository clientRequestRepository;
    private final AnalysisRunRepository analysisRunRepository;

    public ClientRequest getClientRequestByIdAndProjectId(Long requestId, Long projectId) {
        return clientRequestRepository.findByIdAndProjectId(requestId, projectId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.CLIENT_REQUEST_NOT_FOUND));
    }

    @Transactional
    public ClientRequestResponse create(Long projectId, Long guestUserId, CreateClientRequestRequest input) {
        Project project = projectService.getOwnedProject(projectId, guestUserId);

        ClientRequest request = ClientRequest.builder()
                .project(project)
                .requestText(input.requestText())
                .build();
        return ClientRequestResponse.from(clientRequestRepository.save(request));
    }

    public ClientRequestListResponse list(Long projectId, Long guestUserId) {
        projectService.getOwnedProject(projectId, guestUserId);
        List<ClientRequest> requests = clientRequestRepository.findByProjectIdOrderByCreatedAtDescIdDesc(projectId);
        List<RunStatus> runs = analysisRunRepository.findByClientRequestProjectIdOrderByCreatedAtDescIdDesc(projectId);
        Map<Long, RunStatus> latestByRequest = new HashMap<>();
        for (RunStatus run : runs) {
            latestByRequest.putIfAbsent(run.clientRequestId(), run);
        }

        return new ClientRequestListResponse(requests.stream()
                .map(request -> ClientRequestSummary.from(request, latestByRequest.get(request.getId())))
                .toList()
        );
    }

}
