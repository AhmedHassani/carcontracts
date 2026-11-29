package com.ahd.backend.carcontracts.appuser.services;

import com.ahd.backend.carcontracts.appuser.models.AppUser;
import com.ahd.backend.carcontracts.appuser.models.Role;
import com.ahd.backend.carcontracts.appuser.models.RoleType;
import com.ahd.backend.carcontracts.appuser.repository.RoleRepository;
import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import com.ahd.backend.carcontracts.company.enums.CompanyUserRole;
import com.ahd.backend.carcontracts.company.model.Company;
import com.ahd.backend.carcontracts.company.model.CompanyUser;
import com.ahd.backend.carcontracts.company.repository.CompanyUserRepository;
import com.ahd.backend.carcontracts.exception.ResourceNotFoundException;
import com.ahd.backend.carcontracts.r2.R2FileStorageService;
import com.ahd.backend.carcontracts.util.Helper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Company accounts must not be able to grant system roles or touch users of other companies. */
class UserRoleSecurityTest {

    private static final long MY_COMPANY = 5L;
    private static final long EMPLOYEE_ID = 10L;

    UserRepository userRepo = mock(UserRepository.class);
    RoleRepository roleRepo = mock(RoleRepository.class);
    CompanyUserRepository companyUserRepo = mock(CompanyUserRepository.class);
    Helper helper = mock(Helper.class);
    UserService service;

    AppUser employee;
    Company myCompany;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepo, mock(PasswordEncoder.class), mock(R2FileStorageService.class),
                roleRepo, companyUserRepo, helper);
        myCompany = new Company();
        myCompany.setId(MY_COMPANY);
        employee = AppUser.builder().id(EMPLOYEE_ID).username("emp").roles(new HashSet<>()).build();

        when(helper.getCurrentCompanyId()).thenReturn(MY_COMPANY);
        when(userRepo.findById(EMPLOYEE_ID)).thenReturn(Optional.of(employee));
        when(companyUserRepo.findByCompanyIdAndUserId(MY_COMPANY, EMPLOYEE_ID)).thenReturn(Optional.of(
                CompanyUser.builder().company(myCompany).user(employee).role(CompanyUserRole.EMPLOYEE).build()));
    }

    private Role role(long id, String name, RoleType type, Company company) {
        Role r = Role.builder().id(id).name(name).roleType(type).company(company)
                .users(new HashSet<>()).permissions(new HashSet<>()).build();
        when(roleRepo.findById(id)).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    void cannotGrantSuperAdmin() {
        role(1L, "ROLE_SUPER_ADMIN", RoleType.SYSTEM, null);
        assertThrows(ResourceNotFoundException.class, () -> service.mapUserToRole(EMPLOYEE_ID, 1L));
        assertThrows(ResourceNotFoundException.class, () -> service.replaceUserRoles(EMPLOYEE_ID, 1L));
        verify(userRepo, never()).save(any());
    }

    @Test
    void cannotGrantRoleOfAnotherCompany() {
        Company other = new Company();
        other.setId(99L);
        role(2L, "ROLE_COMPANY_99_X", RoleType.COMPANY_SPECIFIC, other);
        assertThrows(ResourceNotFoundException.class, () -> service.mapUserToRole(EMPLOYEE_ID, 2L));
        verify(userRepo, never()).save(any());
    }

    @Test
    void cannotTouchUserOfAnotherCompany() {
        AppUser stranger = AppUser.builder().id(77L).roles(new HashSet<>()).build();
        when(userRepo.findById(77L)).thenReturn(Optional.of(stranger));
        when(companyUserRepo.findByCompanyIdAndUserId(MY_COMPANY, 77L)).thenReturn(Optional.empty());
        role(3L, "ROLE_COMPANY_5_SALES", RoleType.COMPANY_SPECIFIC, myCompany);

        assertThrows(ResourceNotFoundException.class, () -> service.mapUserToRole(77L, 3L));
        assertThrows(ResourceNotFoundException.class, () -> service.removeRoleFromUser(77L));
        verify(userRepo, never()).save(any());
    }

    @Test
    void cannotChangeOwnerRoles() {
        when(companyUserRepo.findByCompanyIdAndUserId(MY_COMPANY, EMPLOYEE_ID)).thenReturn(Optional.of(
                CompanyUser.builder().company(myCompany).user(employee).role(CompanyUserRole.OWNER).build()));
        assertThrows(ResponseStatusException.class, () -> service.removeRoleFromUser(EMPLOYEE_ID));
        verify(userRepo, never()).save(any());
    }

    @Test
    void canAssignOwnCompanyRoleToOwnEmployee() {
        Role sales = role(4L, "ROLE_COMPANY_5_SALES", RoleType.COMPANY_SPECIFIC, myCompany);
        service.mapUserToRole(EMPLOYEE_ID, 4L);
        assertTrue(employee.getRoles().contains(sales));

        Role legacy = role(5L, "ROLE_COMPANY_5_OLD", null, myCompany); // older roles may have no type
        service.replaceUserRoles(EMPLOYEE_ID, 5L);
        assertEquals(1, employee.getRoles().size());
        assertTrue(employee.getRoles().contains(legacy));
        verify(userRepo, times(2)).save(employee);
    }

    @Test
    void superAdminIsNotRestricted() {
        when(helper.getCurrentCompanyId()).thenReturn(0L);
        Role admin = role(6L, "ROLE_SUPER_ADMIN", RoleType.SYSTEM, null);
        service.mapUserToRole(EMPLOYEE_ID, 6L);
        assertTrue(employee.getRoles().contains(admin));
    }
}
