package com.ahd.backend.carcontracts.util;

import com.ahd.backend.carcontracts.appuser.models.AppUser;
import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import com.ahd.backend.carcontracts.company.model.Company;
import com.ahd.backend.carcontracts.company.model.CompanyUser;
import com.ahd.backend.carcontracts.company.repository.CompanyRepository;
import com.ahd.backend.carcontracts.company.repository.CompanyUserRepository;
import com.ahd.backend.carcontracts.template.service.TemplateImageMigrationTestAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HelperRequestCacheTest {

    UserRepository users = mock(UserRepository.class);
    CompanyUserRepository companyUsers = mock(CompanyUserRepository.class);
    CompanyRepository companies = mock(CompanyRepository.class);
    Helper helper = new Helper(users, companyUsers, companies);

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("emp", null, List.of()));
        AppUser u = AppUser.builder().id(10L).username("emp").roles(new HashSet<>()).build();
        Company c = new Company();
        c.setId(5L);
        when(users.findByUsername("emp")).thenReturn(Optional.of(u));
        when(companyUsers.findByUserId(10L)).thenReturn(CompanyUser.builder().company(c).user(u).build());
        when(companies.findByIdAndDeletedFalseAndExpirationDateGreaterThanEqual(eq(5L), any())).thenReturn(Optional.of(c));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void queriesOncePerRequest() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        for (int i = 0; i < 5; i++) {
            assertEquals(5L, helper.getCurrentCompanyId());
            assertEquals(10L, helper.getCurrentUserId());
        }
        verify(users, times(1)).findByUsername("emp");
        verify(companyUsers, times(1)).findByUserId(10L);

        // a new request starts fresh
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        helper.getCurrentCompanyId();
        verify(users, times(2)).findByUsername("emp");
    }

    @Test
    void noCachingOutsideRequests() {
        helper.getCurrentCompanyId();
        helper.getCurrentCompanyId();
        verify(users, times(2)).findByUsername("emp");
    }

    @Test
    void recognisesBase64ImageDataUris() {
        assertTrue(TemplateImageMigrationTestAccess.isDataUri("data:image/png;base64,iVBORw0KGgo="));
        assertFalse(TemplateImageMigrationTestAccess.isDataUri("https://pub-x.r2.dev/a.png"));
        assertFalse(TemplateImageMigrationTestAccess.isDataUri(null));
    }
}
