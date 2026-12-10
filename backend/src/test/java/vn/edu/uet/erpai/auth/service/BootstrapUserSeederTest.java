package vn.edu.uet.erpai.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import vn.edu.uet.erpai.auth.domain.AppUser;
import vn.edu.uet.erpai.common.security.Role;

class BootstrapUserSeederTest {

  private final AuthService auth = mock(AuthService.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

  private BootstrapUserSeeder seeder(String company, String adminPassword) {
    return new BootstrapUserSeeder(auth, events, company, adminPassword, "", "");
  }

  @Test
  void createsOnlyRolesWithPassword() {
    when(auth.createUser(any(), any(), any(), any(), any())).thenReturn(mock(AppUser.class));

    seeder("C1", "mat-khau-du-dai-123").run(null);

    verify(auth).createUser("admin", "mat-khau-du-dai-123", "Quản trị viên", Role.ADMIN, "C1");
    verify(auth, never()).existsByUsername("chief");
  }

  @Test
  void doesNothingWithoutPasswordOrWhenUserExists() {
    seeder("C1", "").run(null);
    when(auth.existsByUsername("admin")).thenReturn(true);
    seeder("C1", "mat-khau-du-dai-123").run(null);

    verify(auth, never()).createUser(any(), any(), any(), any(), any());
  }

  @Test
  void rejectsShortPasswordAndMissingCompany() {
    assertThatThrownBy(() -> seeder("C1", "ngan").run(null))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> seeder("", "mat-khau-du-dai-123").run(null))
        .isInstanceOf(IllegalStateException.class);
  }
}
