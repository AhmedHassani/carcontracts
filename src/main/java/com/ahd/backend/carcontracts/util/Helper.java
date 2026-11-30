package com.ahd.backend.carcontracts.util;


import com.ahd.backend.carcontracts.appuser.models.AppUser;
import com.ahd.backend.carcontracts.appuser.models.Role;
import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import com.ahd.backend.carcontracts.company.model.CompanyUser;
import com.ahd.backend.carcontracts.company.repository.CompanyRepository;
import com.ahd.backend.carcontracts.company.repository.CompanyUserRepository;
import com.ahd.backend.carcontracts.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Current user / company lookups. Services call these many times per request (each call used to
 * run 1–4 queries), so results are memoized for the lifetime of the current HTTP request only.
 * Outside a request (scheduled jobs, async threads) nothing is cached.
 */
@RequiredArgsConstructor
@Component
public class Helper {

    private static final String USER_KEY = Helper.class.getName() + ".user:";
    private static final String COMPANY_KEY = Helper.class.getName() + ".companyId:";

    private final UserRepository appUserRepository;
    private final CompanyUserRepository companyUserRepository;
    private final CompanyRepository companyRepository;

    public AppUser getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        RequestAttributes ra = RequestContextHolder.getRequestAttributes();
        if (ra != null && ra.getAttribute(USER_KEY + username, RequestAttributes.SCOPE_REQUEST) instanceof AppUser cached) {
            return cached;
        }
        AppUser user = appUserRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        if (ra != null) ra.setAttribute(USER_KEY + username, user, RequestAttributes.SCOPE_REQUEST);
        return user;
    }

    public long getCurrentCompanyId(){
        AppUser currentUser = this.getCurrentUser();
        RequestAttributes ra = RequestContextHolder.getRequestAttributes();
        String key = COMPANY_KEY + currentUser.getUsername();
        if (ra != null && ra.getAttribute(key, RequestAttributes.SCOPE_REQUEST) instanceof Long cached) {
            return cached;
        }
        long companyId = resolveCompanyId(currentUser);
        if (ra != null) ra.setAttribute(key, companyId, RequestAttributes.SCOPE_REQUEST);
        return companyId;
    }

    private long resolveCompanyId(AppUser currentUser) {
        LocalDate today = LocalDate.now();
        List<String> roleNames = currentUser.getRoles() == null ? List.of()
                : currentUser.getRoles().stream().map(Role::getName).toList();
        if(!roleNames.stream().anyMatch("ROLE_SUPER_ADMIN"::equals)){
            CompanyUser companyUser = companyUserRepository.findByUserId(currentUser.getId());
            boolean isCompanyActive = companyRepository.findByIdAndDeletedFalseAndExpirationDateGreaterThanEqual(companyUser.getCompany().getId(), today)
                    .filter(c -> c.getStatus() != com.ahd.backend.carcontracts.company.enums.CompanyStatus.SUSPENDED)
                    .isPresent();
            if ( !isCompanyActive) {
                throw new ResponseStatusException(BAD_REQUEST, "Company expire or deleted");
            }
            return companyUser.getCompany().getId();

        }
        return 0 ;
    }

    public long getCurrentUserId(){
        return this.getCurrentUser().getId();
    }
}
