package com.hms.modules.pricing.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;

/** Full-chain smoke test, independent of unrelated application source compilation. */
@Tag("optional-e2e")
class RadiologyMigrationChainTest {
    @Test void migratesAllAvailableVersionsOnDisposablePostgres() {
        String url=System.getProperty("hms.test.jdbc-url");
        Assumptions.assumeTrue(url!=null,"Disposable loopback PostgreSQL is required");
        if(url==null) return;
        if(!url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):[0-9]+/hms_test(_[A-Za-z0-9]+)*(\\?.*)?")) throw new IllegalArgumentException("Disposable loopback database required");
        String schema="radiology_chain_"+UUID.randomUUID().toString().replace("-","");
        var dataSource=new DriverManagerDataSource(url+"?currentSchema="+schema,
                System.getProperty("hms.test.jdbc-user","hms_test"),
                System.getProperty("hms.test.jdbc-password",""));
        Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).load().migrate();
    }
}
