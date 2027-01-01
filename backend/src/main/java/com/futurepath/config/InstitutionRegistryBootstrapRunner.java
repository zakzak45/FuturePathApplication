package com.futurepath.config;

import com.futurepath.service.ApplicationCycleService;
import com.futurepath.service.InstitutionRegistryImportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after the existing DataInitializer:
 * 1. Imports the TVET and private institution registry in phases and logs the summary.
 * 2. Backfills legacy flat institution/course dates into application cycles once.
 * Startup never fails because of import or backfill problems.
 */
@Component
@Order(20)
@RequiredArgsConstructor
@Slf4j
public class InstitutionRegistryBootstrapRunner implements CommandLineRunner {

    private final InstitutionRegistryImportService registryImportService;
    private final ApplicationCycleService applicationCycleService;

    @Override
    public void run(String... args) {
        try {
            registryImportService.importRegistry();
        } catch (RuntimeException exception) {
            log.error("Institution registry import failed: {}", exception.getMessage());
        }
        try {
            int backfilled = applicationCycleService.backfillLegacy();
            log.info("Legacy application date backfill created {} cycle record(s).", backfilled);
        } catch (RuntimeException exception) {
            log.error("Legacy application date backfill failed: {}", exception.getMessage());
        }
    }
}
