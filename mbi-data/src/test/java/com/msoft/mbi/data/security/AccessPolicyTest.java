package com.msoft.mbi.data.security;

import com.msoft.mbi.data.repositories.*;
import com.msoft.mbi.model.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessPolicyTest {
    @Mock BIUserRepository users;
    @Mock BIIndRepository indicators;
    @Mock BITenantRepository connections;
    @Mock BIUserGroupRepository groups;
    @Mock BIUserIndRepository userGrants;
    @Mock BIUserGroupIndRepository groupGrants;
    AccessPolicy access;
    BIUserEntity user;
    BIIndEntity indicator;

    @BeforeEach void setup() {
        access = new AccessPolicy(users, indicators, connections, groups, userGrants, groupGrants);
        user = new BIUserEntity();
        user.setId(10); user.setEmail("user@test.invalid"); user.setIsActive(true);
        user.setBiCompany(BICompanyEntity.builder().id(1).build());
        user.setBiUserGroupByUserGroup(BIUserGroupEntity.builder().id(2).roleCode("USER").build());
        indicator = BIIndEntity.builder().id(20).companyIdByCompany(BICompanyEntity.builder().id(1).build()).build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user.getEmail(), null, List.of()));
        lenient().when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }
    @Test void rejectsUnauthenticatedAndDisabledUsers() {
        SecurityContextHolder.clearContext();
        assertThrows(AccessDeniedException.class, access::currentUser);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user.getEmail(), null, List.of()));
        user.setIsActive(false);
        assertThrows(AccessDeniedException.class, access::currentUser);
    }
    @Test void companyAdminCannotReadAnotherCompanyIndicator() {
        user.getBiUserGroupByUserGroup().setRoleCode("ADMIN");
        indicator.getCompanyIdByCompany().setId(99);
        when(indicators.findById(20)).thenReturn(Optional.of(indicator));
        assertThrows(AccessDeniedException.class, () -> access.requireIndicator(20, false));
        verifyNoInteractions(userGrants, groupGrants);
    }
    @Test void readGrantDoesNotGrantWrite() {
        when(indicators.findById(20)).thenReturn(Optional.of(indicator));
        when(userGrants.existsByUserIdAndIndicatorId(10, 20)).thenReturn(true);
        assertSame(indicator, access.requireIndicator(20, false));
        assertThrows(AccessDeniedException.class, () -> access.requireIndicator(20, true));
    }
    @Test void groupWriteGrantPermitsWritingWithinCompany() {
        when(indicators.findById(20)).thenReturn(Optional.of(indicator));
        when(groupGrants.existsByUserGroupIdAndIndicatorIdAndCanEditTrue(2, 20)).thenReturn(true);
        assertSame(indicator, access.requireIndicator(20, true));
    }
    @Test void unassignedIndicatorIsDenied() {
        when(indicators.findById(20)).thenReturn(Optional.of(indicator));
        assertThrows(AccessDeniedException.class, () -> access.requireIndicator(20, false));
    }
    @Test void connectionMustBelongToCurrentCompanyEvenForAdmin() {
        user.getBiUserGroupByUserGroup().setRoleCode("ADMIN");
        BITenantEntity connection = new BITenantEntity(); connection.setCompanyId(99);
        UUID id = UUID.randomUUID();
        when(connections.findById(id)).thenReturn(Optional.of(connection));
        assertThrows(AccessDeniedException.class, () -> access.requireConnection(id));
    }
    @Test void sharedGroupCannotBeEditedByOneCompanyAdministrator() {
        user.getBiUserGroupByUserGroup().setRoleCode("ADMIN");
        BIUserGroupEntity group = BIUserGroupEntity.builder().biCompanies(List.of(user.getBiCompany(), BICompanyEntity.builder().id(99).build())).build();
        when(groups.findById(2L)).thenReturn(Optional.of(group));
        assertThrows(AccessDeniedException.class, () -> access.requireEditableGroup(2));
    }
}
