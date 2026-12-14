package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.repositories.BIUserGroupInterfaceRepository;
import com.msoft.mbi.data.repositories.BIUserInterfaceRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.PermissionService;
import com.msoft.mbi.model.BIUserGroupInterfaceEntity;
import com.msoft.mbi.model.BIUserGroupInterfacePK;
import com.msoft.mbi.model.BIUserInterfaceEntity;
import com.msoft.mbi.model.BIUserInterfacePK;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PermissionServiceImpl implements PermissionService {

    private final BIUserInterfaceRepository userInterfaceRepository;
    private final BIUserGroupInterfaceRepository groupInterfaceRepository;
    private final AccessPolicy access;

    @Override
    public void updateUserInterfacePermission(int userId, int interfaceId, int permissionLevel) {
        access.requireAdmin();

        BIUserInterfacePK pk = new BIUserInterfacePK();
        pk.setUserId(userId);
        pk.setInterfaceId(interfaceId);

        BIUserInterfaceEntity entity = userInterfaceRepository.findById(pk).orElseGet(() -> {
            BIUserInterfaceEntity created = new BIUserInterfaceEntity();
            created.setUserId(userId);
            created.setInterfaceId(interfaceId);
            return created;
        });
        entity.setPermissionLevel(permissionLevel);
        userInterfaceRepository.save(entity);
    }

    @Override
    public void updateGroupInterfacePermission(int userGroupId, int interfaceId, int permissionLevel) {
        access.requireAdmin();

        BIUserGroupInterfacePK pk = new BIUserGroupInterfacePK();
        pk.setUserGroupId(userGroupId);
        pk.setInterfaceId(interfaceId);

        BIUserGroupInterfaceEntity entity = groupInterfaceRepository.findById(pk).orElseGet(() -> {
            BIUserGroupInterfaceEntity created = new BIUserGroupInterfaceEntity();
            created.setUserGroupId(userGroupId);
            created.setInterfaceId(interfaceId);
            return created;
        });
        entity.setPermissionLevel(permissionLevel);
        groupInterfaceRepository.save(entity);
    }
}
