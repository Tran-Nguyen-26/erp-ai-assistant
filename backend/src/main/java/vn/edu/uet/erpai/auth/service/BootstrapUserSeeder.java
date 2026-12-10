package vn.edu.uet.erpai.auth.service;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.edu.uet.erpai.audit.service.ActorType;
import vn.edu.uet.erpai.audit.service.AuditEvent;
import vn.edu.uet.erpai.common.security.Role;

/**
 * Tạo tài khoản đầu tiên cho môi trường KHÔNG phải dev. Chỉ tạo vai trò nào có đặt mật khẩu qua cấu
 * hình ({@code app.bootstrap.*-password}) và chưa tồn tại; không bao giờ ghi đè hay log mật khẩu.
 */
@Component
@Profile("!dev")
public class BootstrapUserSeeder implements ApplicationRunner {

  static final int MIN_PASSWORD = 12;
  private static final Logger log = LoggerFactory.getLogger(BootstrapUserSeeder.class);

  private final AuthService authService;
  private final ApplicationEventPublisher events;
  private final String companyId;
  private final String adminPassword;
  private final String chiefPassword;
  private final String accountantPassword;

  public BootstrapUserSeeder(
      AuthService authService,
      ApplicationEventPublisher events,
      @Value("${app.erp.default-company-id:}") String companyId,
      @Value("${app.bootstrap.admin-password:}") String adminPassword,
      @Value("${app.bootstrap.chief-password:}") String chiefPassword,
      @Value("${app.bootstrap.accountant-password:}") String accountantPassword) {
    this.authService = authService;
    this.events = events;
    this.companyId = companyId;
    this.adminPassword = adminPassword;
    this.chiefPassword = chiefPassword;
    this.accountantPassword = accountantPassword;
  }

  @Override
  public void run(ApplicationArguments args) {
    create("admin", adminPassword, "Quản trị viên", Role.ADMIN);
    create("chief", chiefPassword, "Kế toán trưởng", Role.CHIEF_ACCOUNTANT);
    create("accountant", accountantPassword, "Kế toán viên", Role.ACCOUNTANT);
  }

  private void create(String username, String password, String fullName, Role role) {
    if (password.isBlank() || authService.existsByUsername(username)) {
      return;
    }
    if (password.length() < MIN_PASSWORD) {
      throw new IllegalStateException(
          "Mật khẩu khởi tạo của '" + username + "' phải có ít nhất " + MIN_PASSWORD + " ký tự");
    }
    if (companyId.isBlank()) {
      throw new IllegalStateException(
          "Thiếu ERP_DEFAULT_COMPANY_ID: không biết gán tài khoản cho công ty nào");
    }
    var user = authService.createUser(username, password, fullName, role, companyId);
    events.publishEvent(
        new AuditEvent(
            ActorType.SYSTEM,
            "bootstrap",
            companyId,
            "USER_CREATED",
            "app_user",
            String.valueOf(user.getId()),
            Map.of("role", role.name())));
    log.info("Đã tạo tài khoản khởi tạo '{}' ({})", username, role);
  }
}
