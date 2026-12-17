package com.msoft.mbi.data.api.data.htmlbuilder;

import com.msoft.mbi.cube.multi.metadata.MetaDataField;
import com.msoft.mbi.cube.multi.metadata.HTMLLineMask;
import com.msoft.mbi.cube.multi.renderers.linkHTML.LinkHTMLColumnSVG;
import com.msoft.mbi.cube.multi.renderers.linkHTML.LinkHTMLDynamicText;
import com.msoft.mbi.data.api.data.indicator.Field;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class HtmlHelper {

    public static void createDimensionLineMask(Field dimensionField, MetaDataField dimensionCube, Indicator indicator) {
        if (dimensionField == null || dimensionCube == null) {
            return;
        }

        if (dimensionField.isNavigable()) {
            addSVGLinkToDimensionCube(dimensionCube, dimensionField, "mais", "btMais vect-plus-sign", "Drill Down", 14, 14);
        } else if (dimensionField.isNavigableUpwards()) {
            addSVGLinkToDimensionCube(dimensionCube, dimensionField, "menos", "btMenos vect-minus-sign", "Drill Up", 14, 14);
        }

        String image = dimensionField.getNickname() + dimensionField.getFieldId();
        String svgClass = (indicator.getFilters().getDimensionFilter() != null && indicator.checkFilters(indicator.getFilters().getDimensionFilter(), dimensionField)) ?
                "btFiltro vect-filter-yellow" : "btFiltro vect-filter-silver";
        addSVGLinkToDimensionCube(dimensionCube, dimensionField, image, svgClass, "Filtrar Dimensão", 18, 18);

        if (dimensionField.isNavigableUpwards()) {
            createHTMLDrillDownMask(dimensionField, dimensionCube, indicator.getCode());
        }
    }

    public static void createHTMLDrillDownMask(Field dimensionField, MetaDataField dimensionCube, Integer indicatorCode) {
        if (dimensionField == null || dimensionCube == null) {
            return;
        }

        LinkHTMLDynamicText htmlDynamicText = new LinkHTMLDynamicText("data-dimension-value");
        htmlDynamicText.addParameter("data-code-col", String.valueOf(dimensionField.getFieldId()));
        htmlDynamicText.addParameter("data-code-indicator", String.valueOf(indicatorCode));

        HTMLLineMask mascaraLinkHTML = new HTMLLineMask("drilldownFiltro", HTMLLineMask.DYNAMIC_TYPE, htmlDynamicText);
        dimensionCube.addHTMLLineMask(mascaraLinkHTML);
    }

    private static void addSVGLinkToDimensionCube(MetaDataField dimensionCube, Field dimensionField, String id, String svgClass, String svgTitle, int width, int height) {
        LinkHTMLColumnSVG svgHTML = new LinkHTMLColumnSVG(id, svgClass, svgTitle, height, width);
        svgHTML.addParameter("data-code-col", String.valueOf(dimensionField.getFieldId()));
        HTMLLineMask mascaraLinkHTML = new HTMLLineMask("drilldown", HTMLLineMask.VALUE_TYPE_AFTER, svgHTML);
        dimensionCube.addHTMLLineMask(mascaraLinkHTML);
    }

    public static void configureSorting(MetaDataField metaDataField) {
        LinkHTMLColumnSVG svgHTML = new LinkHTMLColumnSVG("desc", "btOrdena vect-sort-down", "Ordenar de forma decrescente", 14, 14);
        // configure svgHTML
        metaDataField.addHTMLLineMask(new HTMLLineMask("ordenacao", HTMLLineMask.VALUE_TYPE_AFTER, svgHTML));

        svgHTML = new LinkHTMLColumnSVG("asc", "btOrdena vect-sort-up", "Ordenar de forma crescente", 14, 14);
        // configure svgHTML
        metaDataField.addHTMLLineMask(new HTMLLineMask("ordenacao", HTMLLineMask.VALUE_TYPE_AFTER, svgHTML));
    }

}
