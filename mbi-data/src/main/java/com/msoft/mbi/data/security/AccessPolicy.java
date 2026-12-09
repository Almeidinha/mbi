package com.msoft.mbi.data.security;

import com.msoft.mbi.data.repositories.*;
import com.msoft.mbi.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Company ownership is always required, including for company administrators. */
@Component
@org.springframework.transaction.annotation.Transactional(readOnly = true)
@RequiredArgsConstructor
public class AccessPolicy {
    private final BIUserRepository users;
    private final BIIndRepository indicators;
    private final BITenantRepository connections;
    private final BIUserGroupRepository groups;
    private final BIUserIndRepository userGrants;
    private final BIUserGroupIndRepository groupGrants;

    public BIUserEntity currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw denied();
        }
        BIUserEntity user = users.findByEmail(authentication.getName()).orElseThrow(AccessPolicy::denied);
        if (!Boolean.TRUE.equals(user.getIsActive()) || user.getBiCompany() == null) {
            throw denied();
        }
        return user;
    }

    public int companyId() {
        return currentUser().getBiCompany().getId();
    }

    public boolean isAdmin() {
        return isAdmin(currentUser());
    }

    private boolean isAdmin(BIUserEntity user) {
        return user.getBiUserGroupByUserGroup() != null
                && user.getBiUserGroupByUserGroup().getRoleCode() != null
                && Arrays.stream(user.getBiUserGroupByUserGroup().getRoleCode().split(","))
                .map(String::trim).anyMatch("ADMIN"::equals);
    }

    public void requireAdmin() {
        if (!isAdmin()) throw denied();
    }

    public void requireCompany(Integer companyId) {
        if (!Objects.equals(companyId, companyId())) throw denied();
    }

    public BIUserEntity requireUser(Integer id) {
        if (id == null) throw denied();
        BIUserEntity user = users.findById(id.longValue()).orElseThrow(AccessPolicy::denied);
        requireCompany(user.getBiCompany().getId());
        return user;
    }

    public BIUserGroupEntity requireGroup(Integer id) {
        if (id == null) throw denied();
        BIUserGroupEntity group = groups.findById(id.longValue()).orElseThrow(AccessPolicy::denied);
        int company = companyId();
        if (group.getBiCompanies() == null || group.getBiCompanies().stream()
                .noneMatch(candidate -> Objects.equals(candidate.getId(), company))) throw denied();
        return group;
    }

    public BIUserGroupEntity requireEditableGroup(Integer id) {
        requireAdmin();
        BIUserGroupEntity group = requireGroup(id);
        // A company's admin must not change roles for other companies sharing a group.
        if (group.getBiCompanies().size() != 1) throw denied();
        return group;
    }

    public BITenantEntity requireConnection(UUID id) {
        if (id == null) throw denied();
        BITenantEntity connection = connections.findById(id).orElseThrow(AccessPolicy::denied);
        requireCompany(connection.getCompanyId());
        return connection;
    }

    public BIIndEntity requireIndicator(Integer id, boolean write) {
        if (id == null) throw denied();
        BIIndEntity indicator = indicators.findById(id).orElseThrow(AccessPolicy::denied);
        BIUserEntity user = currentUser();
        if (!Objects.equals(indicator.getCompanyIdByCompany().getId(), user.getBiCompany().getId())) throw denied();
        if (isAdmin(user)) return indicator;
        Integer groupId = user.getBiUserGroupByUserGroup().getId();
        boolean granted = write
                ? userGrants.existsByUserIdAndIndicatorIdAndCanChangeTrue(user.getId(), id)
                    || groupGrants.existsByUserGroupIdAndIndicatorIdAndCanEditTrue(groupId, id)
                : userGrants.existsByUserIdAndIndicatorId(user.getId(), id)
                    || groupGrants.existsByUserGroupIdAndIndicatorId(groupId, id);
        if (!granted) throw denied();
        return indicator;
    }

    public List<BIIndEntity> visibleIndicators() {
        BIUserEntity user = currentUser();
        return indicators.findVisible(user.getBiCompany().getId(), user.getId(),
                user.getBiUserGroupByUserGroup().getId(), isAdmin(user));
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Access denied");
    }
}
