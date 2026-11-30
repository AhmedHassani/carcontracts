package com.ahd.backend.carcontracts.authorization.dto;

import com.ahd.backend.carcontracts.util.base.BaseCriteria;
import lombok.Builder;

import java.time.LocalDate;

@Builder
public record AuthorizationSearchCriteria(
        /* BaseCriteria fields */
        String keyword,
        String sortBy,
        String sortDirection,
        /* -specific filters */
        Long authorizationNumber,
        String companyAgent,
        LocalDate authorizationDateStart,
        LocalDate authorizationDateEnd,
        Long companyId,
        /* exact id: the print page loads one authorization with ?id= (it was ignored and printed the first one) */
        Long id
) implements BaseCriteria { }
