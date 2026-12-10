package com.msoft.mbi.data.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.filters.FiltersTree;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.api.dtos.filters.FiltersDTO;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.api.mapper.filters.FiltersMapper;
import com.msoft.mbi.data.api.mapper.indicators.IndicatorMapper;
import com.msoft.mbi.data.connection.ConnectionManager;
import com.msoft.mbi.data.repositories.TestRepository;
import com.msoft.mbi.data.services.BIIndService;
import com.msoft.mbi.data.services.BITenantService;
import com.msoft.mbi.data.services.TestService;
import com.msoft.mbi.model.BITenantEntity;
import com.msoft.mbi.model.support.DatabaseType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
@Service
public class TestServiceImpl implements TestService {

    private final TestRepository testRepository;
    private final ConnectionManager connectionManager;
    private final BIIndService indService;
    private final BITenantService tenantService;
    private final FiltersMapper filtersMapper;
    private final IndicatorMapper indicatorMapper;
    private final com.msoft.mbi.data.query.ReportExecutor reportExecutor;

    @Override
    public List<Object> getObjects() {

        JdbcTemplate jdbcTemplate = connectionManager.getNewConnection("b5b6a0d9-d627-4884-978a-ffde5ba0a149");

        try {
            return tabletest(jdbcTemplate);
        } catch (Exception ex) {
            return testRepository.getObjects();
        }
    }


    private List<Object> tabletest(JdbcTemplate jdbcTemplate) throws SQLException {
        DataSource dataSource = jdbcTemplate.getDataSource();
        String catalog = dataSource.getConnection().getCatalog();
        DatabaseMetaData databaseMetaData = dataSource.getConnection().getMetaData();
        String user = databaseMetaData.getUserName();

        List<Object> objects = new ArrayList<>();

        // new String[]{"TABLE"}
        String[] types = {"TABLE"};

        ResultSet result = databaseMetaData.getTables(catalog, null, "%", types);
        System.out.println("Lest see whats in...");
        while (result.next()) {
            String name = result.getString(3);
            objects.add(name);
            System.out.println(name);
        }

        return objects;
    }

    @Override
    public String getTable(Integer id) {
        try {
            IndicatorDTO dto = indService.getBIIndLogicDTO(id);
            Indicator indicator = indicatorMapper.dtoToIndicator(dto);
            return reportExecutor.execute(indicator,tenantService.findById(dto.getTenantId()),report -> report.getStringTable(true));
        } catch (BIException exception) { throw new IllegalStateException("Could not render report",exception); }
    }

    @Override
    public ObjectNode getJsonTable(Integer id) {
        try {
            IndicatorDTO dto = indService.getBIIndLogicDTO(id);
            Indicator indicator = indicatorMapper.dtoToIndicator(dto);
            return reportExecutor.execute(indicator,tenantService.findById(dto.getTenantId()),report -> report.getJsonTable(true));
        } catch (BIException exception) { throw new IllegalStateException("Could not render report",exception); }
    }

    @Override
    public String getJsonTree(Integer id) throws BIException {
        IndicatorDTO dto = this.indService.getBIIndLogicDTO(id);

        Indicator ind =  indicatorMapper.dtoToIndicator(dto);

        FiltersTree tree = new FiltersTree(ind.getFilters(), true);

        return tree.toString();

    }

    public FiltersDTO getFiltersDTO(Integer id) throws BIException {
        IndicatorDTO dto = this.indService.getBIIndLogicDTO(id);

        Indicator ind =  indicatorMapper.dtoToIndicator(dto);

        return filtersMapper.filterToDTO(ind.getFilters());

    }


}
