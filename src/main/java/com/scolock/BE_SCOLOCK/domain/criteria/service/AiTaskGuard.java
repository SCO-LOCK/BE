package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.analysis.repository.AnalysisRunRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaExtractionRunRepository;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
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

    public void lockOwner(Long userId) {
        userRepository.findLockedById(userId)
                .filter(User::isVerified)
                .orElseThrow(() -> new GeneralException(ErrorStatus.UNAUTHORIZED));
    }

    public void requireIdle(Long userId) {
        if (criteriaExtractionRunRepository.existsByCriteriaVersionProjectOwnerIdAndStatusIn(userId, ACTIVE)
                || analysisRunRepository.existsByClientRequestProjectOwnerIdAndStatusIn(userId, ACTIVE)) {
            throw new GeneralException(ErrorStatus.CONCURRENT_TASK);
        }
    }
}
