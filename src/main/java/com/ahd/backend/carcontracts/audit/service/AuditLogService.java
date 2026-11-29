package com.ahd.backend.carcontracts.audit.service;

import com.ahd.backend.carcontracts.appuser.models.AppUser;
import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import com.ahd.backend.carcontracts.audit.dto.AuditLogResponseDTO;
import com.ahd.backend.carcontracts.audit.model.AuditLog;
import com.ahd.backend.carcontracts.audit.repository.AuditLogRepository;
import com.ahd.backend.carcontracts.company.enums.CompanyUserRole;
import com.ahd.backend.carcontracts.company.repository.CompanyUserRepository;
import com.ahd.backend.carcontracts.util.Helper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.data.domain.Sort.Direction.DESC;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository appUserRepository;
    private final Helper helper;
    private final CompanyUserRepository companyUserRepository;
    @Transactional(readOnly = true)
    public Page<AuditLogResponseDTO> getAllAuditLogsForCompany(Pageable pageable) {
        Long companyId = getCompanyId();
        var user = companyUserRepository.findByUserId( helper.getCurrentUserId());
        Page<AuditLog> logs = null ;
        if(user.getRole() == CompanyUserRole.OWNER){
            logs = auditLogRepository.findAllByCompanyId(companyId, PageRequest.of(pageable.getPageNumber(),
                    pageable.getPageSize(),
                    Sort.by(DESC, "timestamp", "id")));
        }else{
            logs = auditLogRepository.findAllByUserId(helper.getCurrentUserId(), PageRequest.of(pageable.getPageNumber(),
                    pageable.getPageSize(),
                    Sort.by(DESC, "timestamp", "id")));
        }


        // one query for all usernames on the page (was one query per row)
        java.util.Set<Long> userIds = logs.getContent().stream()
                .map(AuditLog::getUserId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        java.util.Map<Long, String> usernames = new java.util.HashMap<>();
        if (!userIds.isEmpty()) {
            appUserRepository.findAllById(userIds).forEach(u -> usernames.put(u.getId(), u.getUsername()));
        }
        return logs.map(log -> AuditLogResponseDTO.fromEntity(
                log, log.getUserId() == null ? null : usernames.get(log.getUserId())));
    }

    public Long getCompanyId() {
        return helper.getCurrentCompanyId();
    }
}
