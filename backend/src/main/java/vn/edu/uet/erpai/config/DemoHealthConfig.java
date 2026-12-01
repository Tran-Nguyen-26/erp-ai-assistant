package vn.edu.uet.erpai.config;

import javax.sql.DataSource;
import org.springframework.boot.actuate.jdbc.DataSourceHealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Chế độ demo không có SQL Server: health "db" mặc định của Spring gộp cả datasource ERP nên luôn
 * DOWN. Bean tên "dbHealthContributor" thay thế bản tự động, chỉ kiểm tra DB ứng dụng.
 */
@Configuration
@Profile("demo")
public class DemoHealthConfig {

  @Bean("dbHealthContributor")
  public DataSourceHealthIndicator dbHealthContributor(DataSource dataSource) {
    return new DataSourceHealthIndicator(dataSource, "SELECT 1");
  }
}
