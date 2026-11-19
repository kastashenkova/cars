package org.example.config;

import java.util.concurrent.TimeUnit;
import org.example.service.CarService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CacheMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(CacheMaintenanceScheduler.class);
    private final CacheManager cacheManager;
    private final CarService carService;

    public CacheMaintenanceScheduler(CacheManager cacheManager, CarService carService) {
        this.cacheManager = cacheManager;
        this.carService = carService;
    }

    @Scheduled(fixedDelay = 15, timeUnit = TimeUnit.SECONDS)
    public void performNightlyCacheMaintenance() {
        log.info("Initiating the scheduled cleanup and warming of the analytics cache");

        var summaryCache = cacheManager.getCache("car_summaries");
        if (summaryCache != null) {
            summaryCache.clear();
        }

        var summary = carService.getSummary();
        log.info("Diagnostic summary collected: {}", summary);
    }
}
