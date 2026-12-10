package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.mapper.BITenantMapper;
import com.msoft.mbi.data.services.BITenantService;
import com.msoft.mbi.model.BITenantEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/connection")
@RequiredArgsConstructor
public class ConnectionController {

    private final BITenantService biTenantService;
    private final BITenantMapper tenantMapper;

    @GetMapping("/list")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<PageResult<BITenantDTO>> getConnections(Pageable pageable) {
        return ResponseEntity.ok(biTenantService.findAll(pageable));
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<BITenantDTO> getConnection(@PathVariable("id") String id) {
        BITenantEntity entity = biTenantService.findById(UUID.fromString(id));
        if (entity != null) {
            return ResponseEntity.ok(tenantMapper.biEntityToDTO(entity));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<BITenantDTO> create(@RequestBody BITenantDTO biTenant){
        return ResponseEntity.ok(biTenantService.save(biTenant));
    }

    @PutMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<BITenantDTO> update(@PathVariable String id, @RequestBody BITenantDTO biTenant){
        BITenantDTO update = biTenantService.update(UUID.fromString(id), biTenant);
        if (update != null) {
            return ResponseEntity.ok(update);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

    }

    @PatchMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<BITenantDTO> patch(@PathVariable String id, @RequestBody BITenantDTO biTenant){
        BITenantDTO patch = biTenantService.patch(UUID.fromString(id), biTenant);
        if (patch != null) {
            return ResponseEntity.ok(patch);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    public void  delete(@PathVariable String id) {
        biTenantService.deleteById(UUID.fromString(id));
    }
}
