package vn.edu.uet.erpai.config;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.uet.erpai.AbstractPostgresIT;

/**
 * Template và transaction manager của ERP phải dùng datasource SQL Server (erpDataSource), KHÔNG
 * được rơi vào datasource @Primary của DB ứng dụng — Spring ưu tiên @Primary hơn khớp theo tên tham
 * số.
 */
@SpringBootTest
class ErpDataSourceWiringIT extends AbstractPostgresIT {

  @Autowired DataSource dataSource; // @Primary: DB ứng dụng

  @Autowired
  @Qualifier("erpDataSource")
  DataSource erpDataSource;

  @Autowired
  @Qualifier("erpJdbcTemplate")
  NamedParameterJdbcTemplate erpJdbcTemplate;

  @Autowired
  @Qualifier("erpTransactionManager")
  PlatformTransactionManager erpTransactionManager;

  @Test
  void erpBeansUseTheErpDataSourceNotTheApplicationDatabase() {
    assertThat(erpDataSource).isNotSameAs(dataSource);
    assertThat(erpJdbcTemplate.getJdbcTemplate().getDataSource()).isSameAs(erpDataSource);
    assertThat(((DataSourceTransactionManager) erpTransactionManager).getDataSource())
        .isSameAs(erpDataSource);
  }
}
