package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.indicators.AlertPropertyDTO;
import com.msoft.mbi.data.api.dtos.indicators.ColorAlertDTO;
import com.msoft.mbi.data.api.mapper.indicators.entities.ColorAlertEntityConverter;
import com.msoft.mbi.data.repositories.BIIndAlertColorRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.ColorAlertService;
import com.msoft.mbi.data.services.IndicatorRevision;
import com.msoft.mbi.model.BIIndAlertColorEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ColorAlertServiceImpl implements ColorAlertService {

    private static final String DEFAULT_FUNCTION = "semFuncao";
    private static final String DEFAULT_FONT_COLOR = "FFFFFF";
    private static final String DEFAULT_BACKGROUND_COLOR = "00FFFF";

    private final BIIndAlertColorRepository repository;
    private final AccessPolicy access;
    private final IndicatorRevision revisions;

    @Override
    public List<ColorAlertDTO> findByAnalysisId(int analysisId) {
        access.requireIndicator(analysisId, false);
        return repository.findByIndicatorIdOrderByAlertSequenceAsc(analysisId).stream()
                .map(ColorAlertEntityConverter::toDTO)
                .toList();
    }

    @Override
    @Transactional
    public ColorAlertDTO create(int analysisId, ColorAlertDTO dto) {
        access.requireIndicator(analysisId, true);
        Integer max = repository.maximumSequence(analysisId);
        BIIndAlertColorEntity entity = new BIIndAlertColorEntity();
        entity.setIndicatorId(analysisId);
        entity.setAlertSequence(max == null ? 1 : max + 1);
        applyDto(entity, dto);
        BIIndAlertColorEntity saved = repository.saveAndFlush(entity);
        // Alert conditions are baked into the rendered table.
        revisions.touch(analysisId);
        return ColorAlertEntityConverter.toDTO(saved);
    }

    @Override
    @Transactional
    public ColorAlertDTO update(int analysisId, int sequence, ColorAlertDTO dto) {
        access.requireIndicator(analysisId, true);
        BIIndAlertColorEntity entity = find(analysisId, sequence);
        applyDto(entity, dto);
        BIIndAlertColorEntity saved = repository.saveAndFlush(entity);
        revisions.touch(analysisId);
        return ColorAlertEntityConverter.toDTO(saved);
    }

    @Override
    @Transactional
    public void delete(int analysisId, int sequence) {
        access.requireIndicator(analysisId, true);
        repository.delete(find(analysisId, sequence));
        revisions.touch(analysisId);
    }

    private BIIndAlertColorEntity find(int analysisId, int sequence) {
        return repository.findByIndicatorIdAndAlertSequence(analysisId, sequence)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Color alert not found: indicator " + analysisId + ", sequence " + sequence));
    }

    private static void applyDto(BIIndAlertColorEntity entity, ColorAlertDTO dto) {
        if (dto == null || dto.getFirstField() == null || dto.getFirstField().getFieldId() == null) {
            throw new IllegalArgumentException("firstField is required");
        }
        entity.setFirstFieldId(dto.getFirstField().getFieldId());
        entity.setAlertName(normalizeName(dto.getName()));
        entity.setFirstFieldFunction(defaultIfBlank(dto.getFirstFieldFunction(), DEFAULT_FUNCTION));
        entity.setOperator(dto.getOperator() == null || dto.getOperator().getSymbol() == null
                ? "=" : dto.getOperator().getSymbol());
        entity.setValueType(defaultIfBlank(dto.getValueType(), "V"));
        entity.setFirstValueReference(dto.getFirstValue() == null ? "" : dto.getFirstValue());
        entity.setSecondValueReference(dto.getSecondValue());

        boolean compareToAnotherField = dto.getSecondField() != null && dto.getSecondField().getFieldId() != null;
        entity.setSecondFiled(compareToAnotherField ? dto.getSecondField().getFieldId() : null);
        entity.setSecondFiledFunction(compareToAnotherField
                ? defaultIfBlank(dto.getSecondFieldFunction(), DEFAULT_FUNCTION) : null);
        entity.setAction("linha".equalsIgnoreCase(dto.getAction()) ? "linha" : "celula");

        AlertPropertyDTO property = dto.getAlertProperty() == null ? new AlertPropertyDTO() : dto.getAlertProperty();
        entity.setFontName(defaultIfBlank(property.getFontName(), "Verdana"));
        entity.setFontSize(property.getFontSize() > 0 ? property.getFontSize() : 10);
        entity.setFontStyle(property.getFontStyle());
        entity.setFontColor(normalizeColor(property.getFontColor(), DEFAULT_FONT_COLOR));
        entity.setBackgroundColor(normalizeColor(property.getCellBackgroundColor(), DEFAULT_BACKGROUND_COLOR));
    }

    private static String defaultIfBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String trimmed = name.trim();
        return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
    }

    private static String normalizeColor(String color, String fallback) {
        String value = color == null ? "" : color.trim().replace("#", "").toUpperCase();
        if (value.isEmpty()) {
            return fallback;
        }
        // Accept #RRGGBB and #RRGGBBAA (color pickers may include alpha); the
        // column only stores RGB.
        if (!value.matches("[0-9A-F]{6}([0-9A-F]{2})?")) {
            throw new IllegalArgumentException("Invalid color (expected #RRGGBB): " + color);
        }
        return value.substring(0, 6);
    }
}
