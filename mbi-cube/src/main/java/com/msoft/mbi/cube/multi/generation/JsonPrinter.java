package com.msoft.mbi.cube.multi.generation;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.msoft.mbi.cube.multi.column.ColumnMetaData;
import com.msoft.mbi.cube.multi.dimension.DimensionMetaData;
import com.msoft.mbi.cube.multi.metadata.MetaDataField;
import com.msoft.mbi.cube.multi.metrics.MetricMetaData;
import com.msoft.mbi.cube.multi.metrics.calculated.MetricCalculatedFunctionMetaData;
import com.msoft.mbi.cube.multi.renderers.MaskRenderer;
import com.msoft.mbi.cube.multi.renderers.CellProperty;
import com.msoft.mbi.cube.multi.renderers.linkHTML.MaskLinkHTMLDynamicValueRenderer;
import lombok.Getter;
import lombok.Setter;


import java.text.NumberFormat;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the analysis table as JSON.
 * <p>
 * Styling is a frontend concern: this printer does not emit CSS classes or a
 * style map. It emits the formatted value plus structured metadata
 * (raw value, field id, field type, data type, semantic cell kind and the
 * matched color-alert sequence) so the React frontend can render and style
 * the table itself.
 */
@Getter
@Setter
public class JsonPrinter implements Printer {

    public static final String CELL_KIND_VALUE = "VALUE";
    public static final String CELL_KIND_TOTAL = "TOTAL";
    public static final String CELL_KIND_PARTIAL_TOTAL = "PARTIAL_TOTAL";
    public static final String CELL_KIND_SEQUENCE = "SEQUENCE";
    public static final String CELL_KIND_HEADER = "HEADER";

    private static final Pattern ALERT_CLASS_PATTERN = Pattern.compile("alrt(\\d+)");

    private final ObjectMapper mapper;
    private com.msoft.mbi.cube.limits.ReportBudget reportBudget = new com.msoft.mbi.cube.limits.ReportBudget(
            com.msoft.mbi.cube.limits.ReportBudget.Limits.defaults());

    public JsonPrinter(ObjectNode jsonNode, com.msoft.mbi.cube.limits.ReportBudget budget) {
        this(jsonNode);
        this.reportBudget = budget;
    }

    private final ArrayNode headers;

    private ArrayNode cells;
    private final ArrayNode rows;

    ObjectNode resultNode;

    private final HtmlEffectApplier htmlEffectApplier;

    public JsonPrinter() {
        this.mapper = new ObjectMapper();
        this.rows = mapper.createArrayNode();
        this.headers = mapper.createArrayNode();
        this.resultNode = mapper.createObjectNode();
        this.htmlEffectApplier = new HtmlEffectApplierApply();
    }

    public JsonPrinter(ObjectNode jsonNode) {
        this();
        this.resultNode = jsonNode;
    }

    @Override
    public void startPrinting() {

    }

    @Override
    public void endPrinting() {
        this.resultNode.set("headers", this.headers);
        this.resultNode.set("rows", this.rows);
    }

    @Override
    public String getNullValue() {
        return null;
    }

    @Override
    public String getEmptyValue() {
        return null;
    }

    @Override
    public void setDefaultBorderColor(String corBorda) {

    }

    @Override
    public void openLine() {
        this.cells = mapper.createArrayNode();
    }

    @Override
    public void closeLine() {
        if (!this.cells.isEmpty()) {
            this.rows.add(this.cells);
        }
    }

    // ---------------------------------------------------------------------
    // Style hooks: intentionally no-ops. Visual styling is done by the FE.
    // ---------------------------------------------------------------------

    @Override
    public void addStyle(CellProperty cellProperty, String name) {
        // no-op: styling is a frontend concern
    }

    @Override
    public void addColumnHeaderStyle(CellProperty cellProperty, String name) {
        // no-op: styling is a frontend concern
    }

    @Override
    public void addColumnSpecificPropertyStyle(CellProperty cellProperty, String name) {
        // no-op: styling is a frontend concern
    }

    @Override
    public void addLinkStyle(CellProperty cellProperty, String name) {
        // no-op: styling is a frontend concern
    }

    @Override
    public void printColumn(String cellProperty, String formattedValue) {
        this.addCell(cellProperty, formattedValue, null, null, null, 1, 1, false);
    }

    @Override
    public void printColumn(String cellProperty, String formattedValue, int colspan, int rowspan) {
        this.addCell(cellProperty, formattedValue, null, null, null, colspan, rowspan, true);
    }

    @Override
    public void printColumnHeader(String cellProperty, ColumnMetaData metaData) {
        ObjectNode jsonObject = this.mapper.createObjectNode();
        jsonObject.put("title", metaData.getTitle());
        jsonObject.set("properties", this.getHeaderColumnContent(metaData, 1, 1));

        reportBudget.outputCell(1, 1);
        reportBudget.outputText(metaData.getTitle());
        headers.add(jsonObject);
    }

    @Override
    public void printColumnHeader(String cellProperty, ColumnMetaData metaData, int colspan, int rowspan) {
        ObjectNode jsonObject = this.mapper.createObjectNode();
        jsonObject.put("title", metaData.getTitle());
        jsonObject.set("properties", this.getHeaderColumnContent(metaData, colspan, rowspan));
        reportBudget.outputCell(1, 1);
        reportBudget.outputText(jsonObject.path("title").asText());
        this.headers.add(jsonObject);
    }

    @Override
    public void printColumnHeader(String cellProperty, String title) {
        ObjectNode jsonObject = mapper.createObjectNode();
        jsonObject.put("title", title);
        ObjectNode properties = jsonObject.putObject("properties");
        properties.put("colspan", 1);
        properties.put("rowspan", 1);
        properties.put("html", title);
        reportBudget.outputCell(1, 1);
        reportBudget.outputText(jsonObject.path("title").asText());
        this.headers.add(jsonObject);
    }

    @Override
    public void printDimensionLineHeader(DimensionMetaData dimensionMetaData) {
        if (dimensionMetaData.hasSequenceFields()) {
            // Like the standard table: sequence is its own column, so it gets
            // its own header cell instead of widening the dimension header.
            this.printColumnHeader(CellProperty.CELL_PROPERTY_SEQUENCE_HEADER, "Seq");
        }
        this.printColumnHeader(CellProperty.CELL_PROPERTY_DIMENSION_HEADER, dimensionMetaData);
    }

    @Override
    public void printTotalPartialHeader(String cellProperty, String value, int colspan, int rowspan, DimensionMetaData dimensionMetaData) {
        this.addCell(cellProperty, value, null, dimensionMetaData, CELL_KIND_HEADER, colspan, rowspan, true);
    }

    @Override
    public void printColumnValue(String cellProperty, int colspan, int rowspan, Object value, ColumnMetaData metaData) {
        String printValue = this.applyDynamicHtmlEffect(metaData.getFormattedValue(value), (metaData.getFormattedValue(value)), metaData.getHTMLDynamicEffectRenderer());
        this.addCell(cellProperty, printValue, value, metaData, null, colspan, rowspan, true);
    }

    @Override
    public void printColumnValue(String cellProperty, Object value, ColumnMetaData metaData) {
        String printValue = this.applyDynamicHtmlEffect(metaData.getFormattedValue(value), (value != null ? value.toString() : null), metaData.getHTMLDynamicEffectRenderer());
        this.addCell(cellProperty, printValue, value, metaData, null, 1, 1, false);
    }

    @Override
    public void printDimensionLineValue(String cellProperty, int colspan, int rowspan, Object valor, DimensionMetaData metaData) {
        this.printColumnValue(metaData.getDefaultStyle() + " " + cellProperty, colspan, rowspan, valor, metaData);
    }

    @Override
    public void printMetricValue(String cellProperty, Double valor, MetricMetaData metaData) {
        String formattedValue = metaData.isUsePercent()
                ? this.getDecimalPlacesValue(valor, metaData.getDecimalPlacesNumber()) + "%"
                : this.getDecimalPlacesValue(valor, metaData.getDecimalPlacesNumber());
        ObjectNode cell = this.addCell(cellProperty, formattedValue, valor, metaData, null, 1, 1, false);
        if (metaData instanceof MetricCalculatedFunctionMetaData calculated) {
            // Marks AV/AH and other calculated analysis columns so the FE can
            // style them; the function also feeds future frontend alert evaluation.
            cell.put("calculated", true);
            cell.put("function", calculated.getFieldFunction());
        }
    }

    @Override
    public void printNumberValue(String cellProperty, Double valor, int decimalNumber) {
        this.addCell(cellProperty, this.getDecimalPlacesValue(valor, decimalNumber), valor, null, null, 1, 1, false);
    }

    @Override
    public void printSequenceField(DimensionMetaData dimensionMetaData, String sequence, int colspan, int rowspan) {
        this.addCell(CellProperty.CELL_PROPERTY_SEQUENCE, sequence, sequence, dimensionMetaData, CELL_KIND_SEQUENCE, colspan, rowspan, true);
    }

    @Override
    public void printSequenceField(String sequence) {
        this.addCell(CellProperty.CELL_PROPERTY_SEQUENCE, sequence, sequence, null, CELL_KIND_SEQUENCE, 1, 1, false);
    }

    @Override
    public void printPercentNumberValue(String name, Double value, int decimalNumber) {
        String valueToApply = this.getDecimalPlacesValue(value, decimalNumber) + "%";
        this.addCell(name, valueToApply, value, null, null, 1, 1, false);
    }

    @Override
    public void openHeadLine() {

    }

    @Override
    public void closeHeadLine() {

    }

    @Override
    public void openBodyLine() {

    }

    @Override
    public void closeBodyLine() {

    }

    /**
     * Builds one cell node.
     *
     * @param legacyProperty legacy class string coming from the cube builders;
     *                       used only to derive the semantic kind and the alert
     *                       sequence, never emitted as-is
     * @param formattedValue display value (may contain link HTML)
     * @param rawValue       unformatted value, when known
     * @param metaData       column metadata, when known
     * @param kind           explicit semantic kind, or null to derive it
     * @param withSpan       whether colspan/rowspan are emitted
     */
    private ObjectNode addCell(String legacyProperty, String formattedValue, Object rawValue, ColumnMetaData metaData,
                         String kind, int colspan, int rowspan, boolean withSpan) {
        reportBudget.outputCell(colspan, rowspan);
        reportBudget.outputText(formattedValue);

        ObjectNode jsonObject = this.mapper.createObjectNode();
        if (withSpan) {
            jsonObject.put("colspan", colspan);
            jsonObject.put("rowspan", rowspan);
        }
        jsonObject.put("value", formattedValue);
        jsonObject.put("kind", kind != null ? kind : resolveKind(legacyProperty));

        Integer alertSequence = resolveAlertSequence(legacyProperty);
        if (alertSequence != null) {
            jsonObject.put("alert", alertSequence);
        }
        addRawValue(jsonObject, rawValue);
        addFieldMetadata(jsonObject, metaData);
        this.cells.add(jsonObject);
        return jsonObject;
    }

    private static String resolveKind(String legacyProperty) {
        if (legacyProperty == null) {
            return CELL_KIND_VALUE;
        }
        if (legacyProperty.contains(CellProperty.CELL_PROPERTY_TOTAL_GENERAL)) {
            return CELL_KIND_TOTAL;
        }
        if (legacyProperty.contains(CellProperty.CELL_PROPERTY_TOTAL_PARTIAL_LINES)) {
            return CELL_KIND_PARTIAL_TOTAL;
        }
        if (legacyProperty.contains(CellProperty.CELL_PROPERTY_SEQUENCE)) {
            return CELL_KIND_SEQUENCE;
        }
        return CELL_KIND_VALUE;
    }

    private static Integer resolveAlertSequence(String legacyProperty) {
        if (legacyProperty == null) {
            return null;
        }
        Matcher matcher = ALERT_CLASS_PATTERN.matcher(legacyProperty);
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }

    private static void addRawValue(ObjectNode jsonObject, Object rawValue) {
        if (rawValue == null) {
            return;
        }
        if (rawValue instanceof Number number) {
            jsonObject.put("rawValue", number.doubleValue());
        } else {
            jsonObject.put("rawValue", rawValue.toString());
        }
    }

    private static void addFieldMetadata(ObjectNode jsonObject, ColumnMetaData metaData) {
        if (metaData == null) {
            return;
        }
        MetaDataField field = metaData.getMetadataField();
        if (field == null) {
            return;
        }
        if (field.getId() != null) {
            jsonObject.put("fieldId", field.getId());
        }
        if (field.getFieldType() != null) {
            jsonObject.put("fieldType", field.getFieldType());
        }
        if (field.getDataType() != null) {
            jsonObject.put("dataType", field.getDataType());
        }
    }

    private String getDecimalPlacesValue(Double valor, int decimalNumber) {
        NumberFormat numberInstance = NumberFormat.getInstance(Locale.GERMANY);
        numberInstance.setMinimumFractionDigits(decimalNumber);
        numberInstance.setMaximumFractionDigits(decimalNumber);
        return numberInstance.format(valor.doubleValue());
    }

    private ObjectNode getHeaderColumnContent(ColumnMetaData metaData, int colspan, int rowspan) {
        ObjectNode jsonObject = this.mapper.createObjectNode();

        jsonObject.put("colspan", colspan);
        jsonObject.put("rowspan", rowspan);
        jsonObject.put("html", this.getPrintValue(metaData));

        return jsonObject;
    }

    private String getPrintValue(ColumnMetaData metaData) {
        return this.applyHtmlEffect(metaData.getTitle(), metaData.getHTMLEffectRenderer());
    }

    private String applyHtmlEffect(Object value, MaskRenderer htmlDecoratorEffect) {
        return this.htmlEffectApplier.applyHtmlEffect(value, htmlDecoratorEffect);
    }

    private String applyDynamicHtmlEffect(Object printValue, String parameterValue, MaskLinkHTMLDynamicValueRenderer htmlDecoratorEffect) {
        return this.htmlEffectApplier.applyDynamicHtmlEffect(printValue, parameterValue, htmlDecoratorEffect);
    }
}
