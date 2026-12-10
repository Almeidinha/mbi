package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO;
import com.msoft.mbi.data.api.dtos.user.*;
import com.msoft.mbi.data.services.CatalogService;
import com.msoft.mbi.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService catalogs;

    @GetMapping("/indicator/page")
    public PageResult<BIIndInfoDTO> indicators(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return catalogs.indicators(page, size);
    }
    @GetMapping("/user/page")
    public PageResult<BIUserDTO> users(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return catalogs.users(page, size);
    }
    @GetMapping("/group/page")
    public PageResult<BIUserGroupDTO> groups(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return catalogs.groups(page, size);
    }
    @GetMapping("/area/page")
    public PageResult<BIAreaEntity> areas(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return catalogs.areas(page, size);
    }
    @GetMapping("/connection/page")
    public PageResult<BITenantEntity> connections(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return catalogs.connections(page, size);
    }
}
