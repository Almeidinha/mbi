package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.indicators.FieldListDTO;
import com.msoft.mbi.data.api.dtos.indicators.entities.BIAnalysisFieldDTO;
import com.msoft.mbi.data.api.dtos.indicators.entities.BIAnalysisFieldPatchDTO;
import com.msoft.mbi.data.api.mapper.indicators.entities.BIAnalysisFieldMapper;
import com.msoft.mbi.data.repositories.BIAnalysisFieldRepository;
import com.msoft.mbi.data.services.BIAnalysisFieldService;
import com.msoft.mbi.model.BIAnalysisFieldEntity;

import java.util.*;

import com.msoft.mbi.model.BiAnalysisFieldId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@org.springframework.transaction.annotation.Transactional
@RequiredArgsConstructor
public class BIAnalysisFieldServiceImpl implements BIAnalysisFieldService {

    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final  BIAnalysisFieldRepository analysisFieldRepository;
    private final BIAnalysisFieldMapper analysisFieldMapper;
    private final com.msoft.mbi.data.services.AnalysisFieldIdentifiers identifiers;
    private final com.msoft.mbi.data.services.IndicatorRevision revisions;

    @Override
    public List<BIAnalysisFieldEntity> findAll() {
        return Collections.emptyList();
    }

    @Override
    public BIAnalysisFieldEntity findById(BiAnalysisFieldId id) {
        access.requireIndicator(id.getIndicatorId(), false);
        return this.analysisFieldRepository.findById(id)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Analysis field not found: " + id));
    }

    @Override
    public BIAnalysisFieldDTO findDtoById(BiAnalysisFieldId id) {
        BIAnalysisFieldEntity biUserIndEntity = this.findById(id);

        return this.analysisFieldMapper.biEntityToDTO(biUserIndEntity);
    }

    @Override
    public List<FieldListDTO> findListDtoByIndicatorId(Integer indicatorId) {
        access.requireIndicator(indicatorId, false);
        return this.analysisFieldMapper.entityListToListDTO(
                this.analysisFieldRepository.findById_IndicatorIdOrderByVisualizationSequenceAsc(indicatorId));
    }


    @Override
    public BIAnalysisFieldEntity save(BIAnalysisFieldEntity biAnalysisField) {
        access.requireAdmin();
        if (biAnalysisField.getId() == null || biAnalysisField.getId().getIndicatorId() == null) throw new IllegalArgumentException("Indicator id is required");
        access.requireIndicator(biAnalysisField.getId().getIndicatorId(), true);
        Integer fieldId = biAnalysisField.getId().getFieldId();
        BIAnalysisFieldEntity existing = fieldId == null || fieldId == 0 ? null : analysisFieldRepository.findById(biAnalysisField.getId()).orElse(null);
        if (existing != null) {
            com.msoft.mbi.data.security.Versions.requireCurrent(biAnalysisField.getVersion(), existing.getVersion());
            biAnalysisField.setVersion(existing.getVersion());
        }
        if (existing == null && biAnalysisField.getVersion() != null) throw new IllegalArgumentException("New resources must not specify a version");
        var parent = revisions.touch(biAnalysisField.getId().getIndicatorId());
        if (existing == null) identifiers.assignMissing(parent, biAnalysisField);
        biAnalysisField.setIndicator(parent);
        return this.analysisFieldRepository.saveAndFlush(biAnalysisField);
    }

    @Override
    public BIAnalysisFieldDTO saveDto(BIAnalysisFieldDTO dto) {
        BIAnalysisFieldEntity field = this.save(this.analysisFieldMapper.dtoToEntity(dto));
        return this.analysisFieldMapper.biEntityToDTO(field);
    }

    /* TODO Handle filterSequence change
    * If the field changes to Metric,filter sequence must be set to 0
    * If it changes to Dimension, filter sequence must be set to The next sequence
    */
    @Override
    public BIAnalysisFieldEntity update(BiAnalysisFieldId id, BIAnalysisFieldEntity field) {
        access.requireIndicator(id.getIndicatorId(), true);
        return this.analysisFieldRepository.findById(id)
                .map(entity -> {
                    com.msoft.mbi.data.security.Versions.requireCurrent(field.getVersion(), entity.getVersion());
                    revisions.touch(id.getIndicatorId());
                    if (field.getTitle() != null) {
                        entity.setTitle(field.getTitle());
                    }
                    if (field.getFilterSequence() != null) {
                        entity.setFilterSequence(field.getFilterSequence());
                    }
                    if (field.getFieldType() != null) {
                        entity.setFieldType(field.getFieldType());
                    }
                    if (field.getDataType() != null) {
                        entity.setDataType(field.getDataType());
                    }
                    if (field.getDefaultField() != null) {
                        entity.setDefaultField(field.getDefaultField());
                    }
                    // Always apply so an explicit null clears the width ("auto").
                    entity.setColumnWidth(field.getColumnWidth());
                    if (field.getColumnAlignment() != null) {
                        entity.setColumnAlignment(field.getColumnAlignment());
                    }
                    if (field.getDateMask() != null) {
                        entity.setDateMask(field.getDateMask());
                    }
                    if (field.getDelegateOrder() != null) {
                        entity.setDelegateOrder(field.getDelegateOrder());
                    }
                    if (field.getFieldOrder() != null) {
                        entity.setFieldOrder(field.getFieldOrder());
                    }
                    if (field.getLocalApres() != null) {
                        entity.setLocalApres(field.getLocalApres());
                    }
                    if (field.getVisualizationSequence() != null) {
                        entity.setVisualizationSequence(field.getVisualizationSequence());
                    }
                    if (field.getDecimalPositions() != null) {
                        entity.setDecimalPositions(field.getDecimalPositions());
                    }
                    if (field.getVertical() != null) {
                        entity.setVertical(field.getVertical());
                    }
                    if (field.getAccumulatedLineField() != null) {
                        entity.setAccumulatedLineField(field.getAccumulatedLineField());
                    }
                    if (field.getHorizontal() != null) {
                        entity.setHorizontal(field.getHorizontal());
                    }
                    if (field.getAggregationType() != null) {
                        entity.setAggregationType(field.getAggregationType());
                    }

                    entity.setDrillDown(field.isDrillDown());
                    if (field.getDirection() != null) entity.setDirection(field.getDirection());
                    if (field.getFieldTotalization() != null) entity.setFieldTotalization(field.getFieldTotalization());
                    entity.setAccumulatedParticipation(field.isAccumulatedParticipation());
                    entity.setAccumulatedValue(field.isAccumulatedValue());
                    entity.setLineFieldTotalization(field.isLineFieldTotalization());
                    entity.setUsesMediaLine(field.isUsesMediaLine());
                    entity.setHorizontalParticipation(field.isHorizontalParticipation());
                    entity.setHorizontalParticipationAccumulated(field.isHorizontalParticipationAccumulated());
                    entity.setPartialTotalization(field.isPartialTotalization());
                    entity.setPartialMedia(field.isPartialMedia());
                    entity.setPartialExpression(field.isPartialExpression());
                    entity.setPartialTotalExpression(field.isPartialTotalExpression());

                    return this.analysisFieldRepository.saveAndFlush(entity);
                })
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Analysis field not found: " + id));
    }

    public BIAnalysisFieldDTO updateDto(BIAnalysisFieldDTO dto) {
        BIAnalysisFieldEntity field = this.update(
                BiAnalysisFieldId.builder().fieldId(dto.getId().getFieldId()).indicatorId(dto.getId().getIndicatorId()).build(),
                this.analysisFieldMapper.dtoToEntity(dto));
        return this.analysisFieldMapper.biEntityToDTO(field);
    }

    @Override
    public BIAnalysisFieldDTO patchDto(BIAnalysisFieldPatchDTO dto) {
        if (dto.getId() == null || dto.getId().getFieldId() == null || dto.getId().getIndicatorId() == null) {
            throw new IllegalArgumentException("Field id is required");
        }
        BiAnalysisFieldId id = BiAnalysisFieldId.builder()
                .fieldId(dto.getId().getFieldId())
                .indicatorId(dto.getId().getIndicatorId())
                .build();
        access.requireIndicator(id.getIndicatorId(), true);

        BIAnalysisFieldEntity entity = this.analysisFieldRepository.findById(id)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Analysis field not found: " + id));

        com.msoft.mbi.data.security.Versions.requireCurrent(dto.getVersion(), entity.getVersion());

        // Width and alignment are presentation-only: the table payload does
        // not carry them, so they must not invalidate the cached report.
        boolean tableAffected = false;

        if (dto.getTitle() != null && !dto.getTitle().equals(entity.getTitle())) {
            entity.setTitle(dto.getTitle());
            tableAffected = true;
        }
        if (dto.getName() != null && !dto.getName().equals(entity.getName())) {
            // The expression of calculated fields lives in the field name.
            entity.setName(dto.getName());
            tableAffected = true;
        }
        if (dto.getAggregationType() != null && !dto.getAggregationType().equals(entity.getAggregationType())) {
            entity.setAggregationType(dto.getAggregationType());
            tableAffected = true;
        }
        if (dto.getFieldType() != null && !dto.getFieldType().equals(entity.getFieldType())) {
            entity.setFieldType(dto.getFieldType());
            tableAffected = true;
        }
        if (dto.getDataType() != null && !dto.getDataType().equals(entity.getDataType())) {
            entity.setDataType(dto.getDataType());
            tableAffected = true;
        }
        if (dto.getDefaultField() != null && !dto.getDefaultField().equals(entity.getDefaultField())) {
            entity.setDefaultField(dto.getDefaultField());
            tableAffected = true;
        }
        // 0 means "auto": clear the width. Absent leaves it untouched.
        if (dto.getColumnWidth() != null) {
            entity.setColumnWidth(dto.getColumnWidth() == 0 ? null : dto.getColumnWidth());
        }

        if (dto.getColumnAlignment() != null) {
            entity.setColumnAlignment(dto.getColumnAlignment());
        }
        if (dto.getDateMask() != null && !dto.getDateMask().equals(entity.getDateMask())) {
            entity.setDateMask(dto.getDateMask());
            tableAffected = true;
        }
        if (dto.getDelegateOrder() != null) {
            // 0 means "clear" - field ids start at 1.
            Integer delegateOrder = dto.getDelegateOrder() == 0 ? null : dto.getDelegateOrder();
            if (!java.util.Objects.equals(delegateOrder, entity.getDelegateOrder())) {
                entity.setDelegateOrder(delegateOrder);
                tableAffected = true;
            }
        }
        if (dto.getFilterSequence() != null && !dto.getFilterSequence().equals(entity.getFilterSequence())) {
            entity.setFilterSequence(dto.getFilterSequence());
            tableAffected = true;
        }
        if (dto.getDrillDown() != null && !dto.getDrillDown().equals(entity.isDrillDown())) {
            entity.setDrillDown(dto.getDrillDown());
            tableAffected = true;
        }

        if (tableAffected) {
            revisions.touch(id.getIndicatorId());
        }

        BIAnalysisFieldEntity saved = this.analysisFieldRepository.saveAndFlush(entity);
        return this.analysisFieldMapper.biEntityToDTO(saved);
    }

    public List<BIAnalysisFieldDTO> updateDtoList(List<BIAnalysisFieldDTO> dtos) {
        List<BIAnalysisFieldDTO> savedDtos = new ArrayList<>();
        for (BIAnalysisFieldDTO dto : dtos) {
            savedDtos.add(this.updateDto(dto));
        }
        return savedDtos;
    }

    @Override
    public void delete(BIAnalysisFieldEntity entity) {
        access.requireAdmin();
        access.requireIndicator(entity.getId().getIndicatorId(), true);
        revisions.touch(entity.getId().getIndicatorId());
        this.analysisFieldRepository.delete(entity);
    }

    @Override
    public void deleteById(BiAnalysisFieldId fieldId) {
        access.requireAdmin();
        access.requireIndicator(fieldId.getIndicatorId(), true);
        revisions.touch(fieldId.getIndicatorId());
        this.analysisFieldRepository.deleteById(fieldId);
    }

    @Override
    public List<BIAnalysisFieldEntity> saveAll(Iterable<BIAnalysisFieldEntity> bIAnalysisFields) {
        access.requireAdmin();
        List<BIAnalysisFieldEntity> values = new ArrayList<>();
        bIAnalysisFields.forEach(values::add);
        List<BIAnalysisFieldEntity> saved = new ArrayList<>(Collections.nCopies(values.size(), null));
        // Reserve explicit IDs first so an earlier automatic field cannot take a later
        // explicit field's ID and then be silently overwritten by the upsert path.
        for (boolean automatic : new boolean[]{false, true}) {
            for (int index = 0; index < values.size(); index++) {
                BIAnalysisFieldEntity field = values.get(index);
                if (field == null || field.getId() == null) throw new IllegalArgumentException("Field id is required");
                Integer id = field.getId().getFieldId();
                if ((id == null || id == 0) == automatic) saved.set(index, save(field));
            }
        }
        return saved;
    }

    public void deleteAll(Iterable<BIAnalysisFieldEntity> bIAnalysisFields) {
        analysisFieldRepository.deleteAll(bIAnalysisFields);
    }
}
