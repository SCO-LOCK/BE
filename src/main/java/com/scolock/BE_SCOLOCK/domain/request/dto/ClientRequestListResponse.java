package com.scolock.BE_SCOLOCK.domain.request.dto;

import java.util.List;

public record ClientRequestListResponse(
        List<ClientRequestSummary> requests
) {
}
