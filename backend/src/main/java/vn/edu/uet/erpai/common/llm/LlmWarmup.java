package vn.edu.uet.erpai.common.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Nạp sẵn mô hình vào RAM khi ứng dụng khởi động ({@code app.ai.warmup=true}), chạy nền: lỗi chỉ
 * ghi log, không ảnh hưởng khởi động.
 */
@Component
public class LlmWarmup {

  private static final Logger log = LoggerFactory.getLogger(LlmWarmup.class);

  private final LlmClient llm;
  private final boolean enabled;

  public LlmWarmup(LlmClient llm, @Value("${app.ai.warmup:false}") boolean enabled) {
    this.llm = llm;
    this.enabled = enabled;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onReady() {
    if (!enabled) {
      return;
    }
    Thread.ofVirtual()
        .name("llm-warmup")
        .start(
            () -> {
              long start = System.nanoTime();
              try {
                llm.warmUp();
                log.info(
                    "Đã nạp sẵn mô hình {} ({} ms)",
                    llm.modelName(),
                    (System.nanoTime() - start) / 1_000_000);
              } catch (RuntimeException e) {
                log.warn("Không nạp sẵn được mô hình: {}", e.toString());
              }
            });
  }
}
