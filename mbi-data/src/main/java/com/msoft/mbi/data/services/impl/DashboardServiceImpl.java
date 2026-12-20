package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.dashboard.DashboardDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardItemDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO;
import com.msoft.mbi.data.repositories.BIIndRepository;
import com.msoft.mbi.data.repositories.BIPanelIndicatorRepository;
import com.msoft.mbi.data.repositories.BIPanelRepository;
import com.msoft.mbi.data.repositories.BIUserGroupPanelRepository;
import com.msoft.mbi.data.repositories.BIUserGroupRepository;
import com.msoft.mbi.data.repositories.BIUserPanelRepository;
import com.msoft.mbi.data.repositories.BIUserRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.DashboardService;
import com.msoft.mbi.model.BIPanelEntity;
import com.msoft.mbi.model.BIPanelIndicatorEntity;
import com.msoft.mbi.model.BIUserEntity;
import com.msoft.mbi.model.BIUserGroupEntity;
import com.msoft.mbi.model.BIUserGroupPanelEntity;
import com.msoft.mbi.model.BIUserPanelEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final BIPanelRepository panels;
    private final BIPanelIndicatorRepository panelIndicators;
    private final BIIndRepository indicators;
    private final BIUserPanelRepository userPanels;
    private final BIUserGroupPanelRepository groupPanels;
    private final BIUserRepository users;
    private final BIUserGroupRepository groups;
    private final AccessPolicy access;

    @Override
    @Transactional(readOnly = true)
    public List<DashboardDTO> findAll() {
        if (access.isAdmin()) {
            return panels.findAll().stream().map(this::toDTO).toList();
        }
        Set<Integer> visible = new HashSet<>();
        userPanels.findByUserId(access.currentUser().getId())
                .forEach(grant -> visible.add(grant.getPanelId()));
        Integer groupId = currentGroupId();
        if (groupId != null) {
            groupPanels.findByUserGroupId(groupId).forEach(grant -> visible.add(grant.getPanelId()));
        }
        return panels.findAllById(visible).stream().map(this::toDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardDTO findById(int id) {
        BIPanelEntity panel = find(id);
        requireView(id);
        return toDTO(panel);
    }

    @Override
    @Transactional
    public DashboardDTO create(DashboardDTO dto) {
        access.requireAdmin();
        BIPanelEntity entity = new BIPanelEntity();
        entity.setName(validateName(dto == null ? null : dto.getName()));
        return toDTO(panels.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public DashboardDTO update(int id, DashboardDTO dto) {
        BIPanelEntity entity = find(id);
        requireEdit(id);
        entity.setName(validateName(dto == null ? null : dto.getName()));
        return toDTO(panels.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public DashboardDTO saveItems(int id, List<DashboardItemDTO> items) {
        BIPanelEntity panel = find(id);
        requireEdit(id);

        List<BIPanelIndicatorEntity> existing = panelIndicators.findByPanelIdOrderByTopCoordsAscLeftCoordsAsc(id);
        panelIndicators.deleteAll(existing);
        panelIndicators.flush();

        for (DashboardItemDTO item : items == null ? List.<DashboardItemDTO>of() : items) {
            if (item == null) continue;
            if (indicators.findById(item.getIndicatorId()).isEmpty()) {
                throw new jakarta.persistence.EntityNotFoundException("Analysis not found: " + item.getIndicatorId());
            }
            BIPanelIndicatorEntity entity = new BIPanelIndicatorEntity();
            entity.setPanelId(id);
            entity.setIndicatorId(item.getIndicatorId());
            entity.setGraphId(Math.max(0, item.getGraphId()));
            entity.setLeftCoords(clamp(item.getLeftCoords(), 0, 20_000));
            entity.setTopCoords(clamp(item.getTopCoords(), 0, 100_000));
            entity.setWindowWidth(clamp(item.getWindowWidth(), 1, 20_000));
            entity.setWindowHeight(clamp(item.getWindowHeight(), 1, 20_000));
            entity.setOpen(true);
            entity.setIsMaximized("N");
            panelIndicators.save(entity);
        }
        panelIndicators.flush();

        return toDTO(panel);
    }

    @Override
    @Transactional
    public void delete(int id) {
        access.requireAdmin();
        BIPanelEntity panel = find(id);
        panelIndicators.deleteAll(panelIndicators.findByPanelIdOrderByTopCoordsAscLeftCoordsAsc(id));
        panelIndicators.flush();
        userPanels.deleteAll(userPanels.findByPanelId(id));
        groupPanels.deleteAll(groupPanels.findByPanelId(id));
        userPanels.flush();
        groupPanels.flush();
        panels.delete(panel);
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardPermissionsDTO getPermissions(int id) {
        access.requireAdmin();
        find(id);
        List<DashboardPermissionDTO> userGrants = userPanels.findByPanelId(id).stream()
                .map(grant -> users.findById(grant.getUserId())
                        .map(user -> new DashboardPermissionDTO(user.getId(), displayName(user), false))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        List<DashboardPermissionDTO> groupGrants = groupPanels.findByPanelId(id).stream()
                .map(grant -> groups.findById(grant.getUserGroupId())
                        .map(group -> new DashboardPermissionDTO(group.getId(), group.getName(), grant.isCanEdit()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        return new DashboardPermissionsDTO(userGrants, groupGrants);
    }

    @Override
    @Transactional
    public DashboardPermissionsDTO savePermissions(int id, DashboardPermissionsDTO permissions) {
        access.requireAdmin();
        find(id);

        userPanels.deleteAll(userPanels.findByPanelId(id));
        groupPanels.deleteAll(groupPanels.findByPanelId(id));

        java.sql.Date today = new java.sql.Date(System.currentTimeMillis());
        java.sql.Time now = new java.sql.Time(System.currentTimeMillis());

        for (DashboardPermissionDTO permission : Optional.ofNullable(permissions.getUsers()).orElse(List.of())) {
            BIUserEntity user = access.requireUser(permission.id());
            BIUserPanelEntity grant = new BIUserPanelEntity();
            grant.setPanelId(id);
            grant.setUserId(user.getId());
            grant.setLastAccessDate(today);
            grant.setLastAccessHour(now);
            userPanels.save(grant);
        }
        for (DashboardPermissionDTO permission : Optional.ofNullable(permissions.getGroups()).orElse(List.of())) {
            BIUserGroupEntity group = access.requireGroup(permission.id());
            BIUserGroupPanelEntity grant = new BIUserGroupPanelEntity();
            grant.setPanelId(id);
            grant.setUserGroupId(group.getId());
            grant.setCanEdit(permission.canEdit());
            groupPanels.save(grant);
        }

        return getPermissions(id);
    }

    private BIPanelEntity find(int id) {
        return panels.findById(id)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Dashboard not found: " + id));
    }

    private Integer currentGroupId() {
        BIUserEntity user = access.currentUser();
        return user.getBiUserGroupByUserGroup() == null ? null : user.getBiUserGroupByUserGroup().getId();
    }

    private boolean canView(int panelId) {
        if (access.isAdmin()) return true;
        if (userPanels.existsByPanelIdAndUserId(panelId, access.currentUser().getId())) return true;
        Integer groupId = currentGroupId();
        return groupId != null && groupPanels.findByPanelIdAndUserGroupId(panelId, groupId).isPresent();
    }

    private boolean canEdit(int panelId) {
        if (access.isAdmin()) return true;
        Integer groupId = currentGroupId();
        return groupId != null && groupPanels.findByPanelIdAndUserGroupId(panelId, groupId)
                .map(BIUserGroupPanelEntity::isCanEdit)
                .orElse(false);
    }

    private void requireView(int panelId) {
        if (!canView(panelId)) throw new AccessDeniedException("Access denied");
    }

    private void requireEdit(int panelId) {
        if (!canEdit(panelId)) throw new AccessDeniedException("Access denied");
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The dashboard name is required");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 40) {
            throw new IllegalArgumentException("The dashboard name must have at most 40 characters");
        }
        return trimmed;
    }

    private static String displayName(BIUserEntity user) {
        String name = Stream.of(user.getFirstName(), user.getLastName())
                .filter(Objects::nonNull)
                .filter(part -> !part.isBlank())
                .reduce((first, second) -> first + " " + second)
                .orElse("");
        return name.isBlank() ? user.getEmail() : name;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private DashboardDTO toDTO(BIPanelEntity panel) {
        List<DashboardItemDTO> items = panelIndicators
                .findByPanelIdOrderByTopCoordsAscLeftCoordsAsc(panel.getId()).stream()
                .map(entity -> new DashboardItemDTO(
                        entity.getIndicatorId(),
                        entity.getGraphId(),
                        entity.getLeftCoords(),
                        entity.getTopCoords(),
                        entity.getWindowWidth(),
                        entity.getWindowHeight()))
                .toList();
        return new DashboardDTO(panel.getId(), panel.getName(), items);
    }
}
