package vn.edu.uet.erpai.erp.service;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Health "erpDb": chỉ chạy SELECT 1 trên SQL Server. Không có ở chế độ demo (ERP giả lập, không SQL
 * Server).
 */
@Component("erpDb")
@org.springframework.context.annotation.Profile("!demo")
public class ErpHealthIndicator implements HealthIndicator {

  private final NamedParameterJdbcTemplate erpJdbcTemplate;

  public ErpHealthIndicator(
      @org.springframework.beans.factory.annotation.Qualifier("erpJdbcTemplate")
          NamedParameterJdbcTemplate erpJdbcTemplate) {
    this.erpJdbcTemplate = erpJdbcTemplate;
  }

  @Override
  public Health health() {
    try {
      erpJdbcTemplate.getJdbcTemplate().queryForObject("SELECT 1", Integer.class);
      return Health.up().build();
    } catch (Exception e) {
      return Health.down().withDetail("error", e.getClass().getSimpleName()).build();
    }
  }
}
