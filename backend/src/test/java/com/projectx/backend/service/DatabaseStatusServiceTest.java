package com.projectx.backend.service;

import com.projectx.backend.dto.DatabaseStatusResponse;
import com.projectx.backend.persistence.service.PlatformPersistenceService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class DatabaseStatusServiceTest {

    @Test
    void testGetDatabaseStatusWhenDataSourceAbsent() {
        @SuppressWarnings("unchecked")
        ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<Flyway> flywayProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<PlatformPersistenceService> persistenceProvider = mock(ObjectProvider.class);
        Environment env = mock(Environment.class);
        when(dsProvider.getIfAvailable()).thenReturn(null);
        when(persistenceProvider.getIfAvailable()).thenReturn(null);
        when(env.getActiveProfiles()).thenReturn(new String[]{});

        DatabaseStatusService service = new DatabaseStatusService(dsProvider, flywayProvider, persistenceProvider, env);
        DatabaseStatusResponse response = service.getDatabaseStatus();

        assertNotNull(response);
        assertFalse(response.isEnabled());
        assertFalse(response.isConnected());
        assertEquals("STANDBY", response.getStatus());
        assertEquals("JSON_FILE_STORAGE", response.getMode());
        assertEquals("default", response.getActiveProfile());
        assertEquals("NOT_CONFIGURED", response.getMigrationStatus());
        assertFalse(response.isDomainTablesAvailable());
        assertFalse(response.isPersistenceActive());
        assertEquals(0, response.getPendingRecoveryCount());
        assertNull(response.getLastSuccessfulWrite());
        assertNull(response.getLatestSnapshotDate());
        assertNotNull(response.getTimestamp());
    }

    @Test
    void testGetDatabaseStatusWhenDataSourceConnected() throws SQLException {
        @SuppressWarnings("unchecked")
        ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<Flyway> flywayProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<PlatformPersistenceService> persistenceProvider = mock(ObjectProvider.class);
        PlatformPersistenceService persistenceService = mock(PlatformPersistenceService.class);
        Environment env = mock(Environment.class);
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        Statement statement = mock(Statement.class);
        ResultSet resultSet = mock(ResultSet.class);
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService migrationInfoService = mock(MigrationInfoService.class);
        MigrationInfo migrationInfo = mock(MigrationInfo.class);

        when(dsProvider.getIfAvailable()).thenReturn(dataSource);
        when(persistenceProvider.getIfAvailable()).thenReturn(persistenceService);
        when(persistenceService.isPersistenceActive()).thenReturn(true);
        when(persistenceService.getPendingRecoveryCount()).thenReturn(0);

        when(flywayProvider.getIfAvailable()).thenReturn(flyway);
        when(flyway.info()).thenReturn(migrationInfoService);
        when(migrationInfoService.current()).thenReturn(migrationInfo);
        when(migrationInfo.getState()).thenReturn(MigrationState.SUCCESS);
        when(migrationInfo.getVersion()).thenReturn(MigrationVersion.fromVersion("3"));

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        when(connection.getMetaData()).thenReturn(metaData);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getLong(1)).thenReturn(3L);
        when(resultSet.getDate(1)).thenReturn(null);
        when(resultSet.getTimestamp(1)).thenReturn(null);

        when(metaData.getDatabaseProductName()).thenReturn("MySQL");
        when(metaData.getDatabaseProductVersion()).thenReturn("8.0.46");
        when(env.getActiveProfiles()).thenReturn(new String[]{"mysql"});
        when(env.getProperty("DB_NAME", "projectx_db")).thenReturn("projectx_db");

        DatabaseStatusService service = new DatabaseStatusService(dsProvider, flywayProvider, persistenceProvider, env);
        DatabaseStatusResponse response = service.getDatabaseStatus();

        assertNotNull(response);
        assertTrue(response.isEnabled());
        assertTrue(response.isConnected());
        assertEquals("UP", response.getStatus());
        assertEquals("MYSQL_DATABASE", response.getMode());
        assertEquals("mysql", response.getActiveProfile());
        assertEquals("projectx_db", response.getDatabaseName());
        assertEquals("SUCCESS", response.getMigrationStatus());
        assertEquals("3", response.getSchemaVersion());
        assertTrue(response.isDomainTablesAvailable());
        assertEquals(5, response.getTableCounts().size());
        assertTrue(response.isPersistenceActive());
        assertEquals(0, response.getPendingRecoveryCount());
        assertTrue(response.getDatabaseProduct().contains("MySQL 8.0.46"));
        assertTrue(response.getMessage().contains("successfully"));
    }

    @Test
    void testGetDatabaseStatusWhenDataSourceThrowsException() throws SQLException {
        @SuppressWarnings("unchecked")
        ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<Flyway> flywayProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<PlatformPersistenceService> persistenceProvider = mock(ObjectProvider.class);
        Environment env = mock(Environment.class);
        DataSource dataSource = mock(DataSource.class);

        when(dsProvider.getIfAvailable()).thenReturn(dataSource);
        when(persistenceProvider.getIfAvailable()).thenReturn(null);
        when(dataSource.getConnection()).thenThrow(new SQLException("Communications link failure"));
        when(env.getActiveProfiles()).thenReturn(new String[]{"mysql"});
        when(env.getProperty("DB_NAME", "projectx_db")).thenReturn("projectx_db");

        DatabaseStatusService service = new DatabaseStatusService(dsProvider, flywayProvider, persistenceProvider, env);
        DatabaseStatusResponse response = service.getDatabaseStatus();

        assertNotNull(response);
        assertTrue(response.isEnabled());
        assertFalse(response.isConnected());
        assertEquals("DOWN", response.getStatus());
        assertEquals("MYSQL_DATABASE", response.getMode());
        assertEquals("FAILED", response.getMigrationStatus());
        assertFalse(response.isDomainTablesAvailable());
        assertFalse(response.isPersistenceActive());
        assertEquals(0, response.getPendingRecoveryCount());
        assertTrue(response.getMessage().contains("Communications link failure"));
    }
}
