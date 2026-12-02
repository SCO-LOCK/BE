package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaExtractionRunRepository;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.enums.AiRunStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class AiTaskGuard {
    private static final List<AiRunStatus> ACTIVE = List.of(AiRunStatus.PENDING, AiRunStatus.PROCESSING);
    private final UserRepository userRepository;
    private final CriteriaExtractionRunRepository criteriaExtractionRunRepository;
    private final AnalysisRunRepository analysisRunRepository;

    public void lockOwner(Long ownerId) {
        userRepository.findLockedById(ownerId);
    }

    public void requireIdle(Long ownerId) {
        if (criteriaExtractionRunRepository.existsByCriteriaVersionProjectOwnerIdAndStatusIn(ownerId, ACTIVE)
                || analysisRunRepository.existsByClientRequestProjectOwnerIdAndStatusIn(ownerId, ACTIVE)) {
            throw new GeneralException(ErrorStatus.CONCURRENT_TASK);
        }
    }
}
