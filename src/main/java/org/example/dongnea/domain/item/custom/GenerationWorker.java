package org.example.dongnea.domain.item.custom;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.common.s3.S3Uploader;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "custom.worker.enabled", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
class GenerationWorker {
    private final CustomItemService service;
    private final CustomImageClient images;
    private final S3Uploader storage;
    private final ObjectMapper json;

    @Scheduled(fixedDelay = 1500)
    public void run() {
        service.claim().ifPresent(job -> {
            String url = null;
            if (!job.expired()) {
                try {
                    var order = json.readValue(job.orderJson(), CustomDtos.Order.class);
                    url = storage.uploadCustomImage(images.generate(order));
                } catch (RuntimeException failure) {
                    log.warn("Custom image job {} failed ({})", job.id(), failure.getClass().getSimpleName());
                }
            }
            String obsolete = service.finish(job, url);
            if (obsolete != null) storage.delete(obsolete);
        });
    }
}
