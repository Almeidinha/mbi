package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.HomeLayoutDTO;
import com.msoft.mbi.data.repositories.BIHomeLayoutRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.HomeLayoutService;
import com.msoft.mbi.model.BIHomeLayoutEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class HomeLayoutServiceImpl implements HomeLayoutService {

    private static final int MAX_LAYOUT_LENGTH = 200_000;

    private final BIHomeLayoutRepository repository;
    private final AccessPolicy access;

    @Override
    public HomeLayoutDTO getLayout() {
        Integer companyId = access.companyId();
        return repository.findByCompanyId(companyId)
                .map(entity -> new HomeLayoutDTO(entity.getLayoutJson()))
                .orElse(null);
    }

    @Override
    public void saveLayout(HomeLayoutDTO dto) {
        access.requireAdmin();
        if (dto == null || dto.layout() == null) {
            throw new IllegalArgumentException("Layout is required");
        }
        if (dto.layout().length() > MAX_LAYOUT_LENGTH) {
            throw new IllegalArgumentException("Layout is too large");
        }

        Integer companyId = access.companyId();
        BIHomeLayoutEntity entity = repository.findByCompanyId(companyId).orElseGet(() -> {
            BIHomeLayoutEntity created = new BIHomeLayoutEntity();
            created.setCompanyId(companyId);
            return created;
        });
        entity.setLayoutJson(dto.layout());
        repository.save(entity);
    }
}
