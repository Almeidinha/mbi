package com.msoft.mbi.data.api.mapper.indicators.entities;

import com.msoft.mbi.data.api.dtos.filters.OperatorDTO;
import com.msoft.mbi.data.api.dtos.indicators.AlertPropertyDTO;
import com.msoft.mbi.data.api.dtos.indicators.ColorAlertDTO;
import com.msoft.mbi.data.api.dtos.indicators.FieldDTO;
import com.msoft.mbi.model.BIIndAlertColorEntity;

/**
 * Maps color-alert rows to the API DTO. Kept in one place so the table DTO
 * mapper and the alert CRUD service stay consistent.
 */
public final class ColorAlertEntityConverter {

    private ColorAlertEntityConverter() {
    }

    public static ColorAlertDTO toDTO(BIIndAlertColorEntity entity) {
        if (entity == null) {
            return null;
        }
        ColorAlertDTO dto = new ColorAlertDTO();
        dto.setSequence(entity.getAlertSequence());
        dto.setName(entity.getAlertName());

        FieldDTO firstField = new FieldDTO();
        firstField.setFieldId(entity.getFirstFieldId());
        dto.setFirstField(firstField);
        dto.setFirstFieldFunction(entity.getFirstFieldFunction());
        dto.setOperator(new OperatorDTO(entity.getOperator(), null));
        dto.setFirstValue(entity.getFirstValueReference());
        dto.setSecondValue(entity.getSecondValueReference());
        dto.setValueType(entity.getValueType());

        boolean compareToAnotherField = entity.getSecondFiled() != null && entity.getSecondFiled() != 0;
        if (compareToAnotherField) {
            FieldDTO secondField = new FieldDTO();
            secondField.setFieldId(entity.getSecondFiled());
            dto.setSecondField(secondField);
        }
        dto.setSecondFieldFunction(entity.getSecondFiledFunction());
        dto.setAction(entity.getAction());
        dto.setCompareToAnotherField(compareToAnotherField);

        AlertPropertyDTO alertProperty = new AlertPropertyDTO();
        alertProperty.setFontName(entity.getFontName());
        alertProperty.setFontSize(entity.getFontSize() == null ? 0 : entity.getFontSize());
        alertProperty.setFontStyle(entity.getFontStyle());
        alertProperty.setFontColor(entity.getFontColor());
        alertProperty.setCellBackgroundColor(entity.getBackgroundColor());
        dto.setAlertProperty(alertProperty);

        return dto;
    }
}
