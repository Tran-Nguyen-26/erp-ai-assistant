import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from './core/auth.service';
import { Role } from './core/models/auth.model';
import { IconComponent } from './shared/icon.component';

interface NavItem {
  label: string;
  path: string;
  icon: string;
  roles?: Role[];
}

interface NavGroup {
  title: string;
  items: NavItem[];
}

export const GROUPS: NavGroup[] = [
  {
    title: 'Tổng quan',
    items: [{ label: 'Bảng điều khiển', path: '/admin/dashboard', icon: 'dashboard' }],
  },
  {
    title: 'Nghiệp vụ',
    items: [
      { label: 'Chứng từ', path: '/vouchers', icon: 'voucher' },
      { label: 'Rà soát vi phạm', path: '/review', icon: 'review' },
      { label: 'Rà soát hàng loạt', path: '/jobs', icon: 'jobs' },
      { label: 'Nhập liệu hóa đơn', path: '/entry', icon: 'entry' },
      { label: 'Duyệt đề xuất', path: '/approval', icon: 'approve' },
    ],
  },
  {
    title: 'Trợ lý AI',
    items: [{ label: 'Hỏi đáp kế toán', path: '/assistant', icon: 'chat' }],
  },
  {
    title: 'Quản trị',
    items: [
      { label: 'Kho tri thức', path: '/admin/knowledge', icon: 'book' },
      { label: 'Quy tắc kiểm tra', path: '/admin/rules', icon: 'rule', roles: ['ADMIN'] },
      {
        label: 'Nhật ký hệ thống',
        path: '/admin/audit',
        icon: 'history',
        roles: ['CHIEF_ACCOUNTANT', 'ADMIN'],
      },
    ],
  },
];

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, IconComponent],
  template: `
    @if (auth.user(); as user) {
      <div class="shell" [class.collapsed]="collapsed()">
        <aside class="side" aria-label="Menu chính">
          <div class="brand">
            <span class="logo"><app-icon name="spark" [size]="20" /></span>
            <span class="brand-text">ERP <b>AI</b> Assistant</span>
          </div>
          <nav>
            @for (g of groups(); track g.title) {
              <div class="group">{{ g.title }}</div>
              @for (item of g.items; track item.path) {
                <a
                  class="nav-item"
                  [routerLink]="item.path"
                  routerLinkActive="active"
                  [attr.title]="collapsed() ? item.label : null"
                >
                  <app-icon [name]="item.icon" />
                  <span class="label">{{ item.label }}</span>
                </a>
              }
            }
          </nav>
        </aside>

        <div class="main">
          <header class="topbar">
            <button
              class="icon-btn"
              type="button"
              (click)="collapsed.set(!collapsed())"
              aria-label="Thu gọn menu"
            >
              <app-icon name="menu" [size]="20" />
            </button>
            <div class="crumb">
              <span class="muted">{{ currentGroup() }}</span>
              @if (currentGroup()) {
                <span class="sep">/</span>
              }
              <strong>{{ currentTitle() }}</strong>
            </div>
            <span class="grow"></span>
            <div class="user">
              <span class="avatar">{{ initials(user.fullName) }}</span>
              <span class="user-text">
                <span class="name">{{ user.fullName }}</span>
                <span class="role">{{ roleLabel(user.role) }}</span>
              </span>
            </div>
            <button class="icon-btn" type="button" (click)="auth.logout()" title="Đăng xuất">
              <app-icon name="logout" [size]="20" />
            </button>
          </header>
          <main class="content">
            <router-outlet />
          </main>
        </div>
      </div>
    } @else {
      <router-outlet />
    }
  `,
  styles: [
    `
      .shell {
        display: grid;
        grid-template-columns: var(--erp-side-w) 1fr;
        min-height: 100vh;
        transition: grid-template-columns 0.15s ease;
      }
      .shell.collapsed {
        grid-template-columns: 60px 1fr;
      }
      .side {
        background: var(--erp-side-bg);
        color: var(--erp-side-fg);
        position: sticky;
        top: 0;
        height: 100vh;
        overflow-y: auto;
        display: flex;
        flex-direction: column;
      }
      .brand {
        height: 52px;
        display: flex;
        align-items: center;
        gap: 10px;
        padding: 0 16px;
        background: var(--erp-side-brand);
        font-size: 15px;
        white-space: nowrap;
        color: #fff;
      }
      .logo {
        width: 28px;
        height: 28px;
        border-radius: 6px;
        display: grid;
        place-items: center;
        background: var(--erp-primary);
        flex: none;
      }
      .brand b {
        color: #8fd0ff;
      }
      nav {
        padding: 8px 0 16px;
      }
      .group {
        font-size: 11px;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        opacity: 0.55;
        padding: 14px 18px 6px;
        white-space: nowrap;
      }
      .nav-item {
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 9px 18px;
        color: inherit;
        text-decoration: none;
        font-size: 13.5px;
        border-left: 3px solid transparent;
        white-space: nowrap;
      }
      .nav-item:hover {
        background: var(--erp-side-hover);
      }
      .nav-item.active {
        background: var(--erp-side-active);
        border-left-color: #8fd0ff;
        color: #fff;
        font-weight: 500;
      }
      .collapsed .brand-text,
      .collapsed .label,
      .collapsed .group {
        display: none;
      }
      .collapsed .brand,
      .collapsed .nav-item {
        justify-content: center;
        padding-left: 0;
        padding-right: 0;
      }
      .main {
        min-width: 0;
        display: flex;
        flex-direction: column;
      }
      .topbar {
        height: 52px;
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 0 16px;
        background: var(--erp-surface);
        border-bottom: 1px solid var(--erp-border);
        position: sticky;
        top: 0;
        z-index: 10;
      }
      .icon-btn {
        border: 0;
        background: transparent;
        color: var(--erp-text-2);
        width: 36px;
        height: 36px;
        border-radius: 6px;
        display: grid;
        place-items: center;
        cursor: pointer;
      }
      .icon-btn:hover {
        background: var(--erp-hover);
        color: var(--erp-primary);
      }
      .crumb {
        font-size: 14px;
        display: flex;
        gap: 6px;
        align-items: center;
        min-width: 0;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .sep {
        color: var(--erp-text-3);
      }
      .user {
        display: flex;
        align-items: center;
        gap: 10px;
      }
      .avatar {
        width: 32px;
        height: 32px;
        border-radius: 50%;
        background: var(--erp-primary-soft);
        color: var(--erp-primary);
        display: grid;
        place-items: center;
        font-weight: 600;
        font-size: 13px;
      }
      .user-text {
        display: flex;
        flex-direction: column;
        line-height: 1.2;
      }
      .name {
        font-size: 13px;
        font-weight: 500;
      }
      .role {
        font-size: 11.5px;
        color: var(--erp-text-3);
      }
      .content {
        flex: 1;
        min-width: 0;
      }
      @media (max-width: 760px) {
        .shell,
        .shell.collapsed {
          grid-template-columns: 1fr;
        }
        .side {
          position: static;
          height: auto;
        }
        .shell:not(.collapsed) nav {
          display: none;
        }
        .user-text {
          display: none;
        }
      }
    `,
  ],
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly collapsed = signal(false);

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => e.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );

  protected readonly groups = computed(() => {
    const role = this.auth.user()?.role;
    return GROUPS.map((g) => ({
      ...g,
      items: g.items.filter((i) => !i.roles || (role && i.roles.includes(role))),
    })).filter((g) => g.items.length > 0);
  });

  private readonly current = computed(() => {
    const path = this.url().split('?')[0];
    for (const g of GROUPS) {
      const item = [...g.items]
        .sort((a, b) => b.path.length - a.path.length)
        .find((i) => path === i.path || path.startsWith(i.path + '/'));
      if (item) {
        return { group: g.title, title: item.label };
      }
    }
    return { group: '', title: '' };
  });
  protected readonly currentGroup = computed(() => this.current().group);
  protected readonly currentTitle = computed(() => this.current().title);

  protected initials(name: string): string {
    const parts = (name ?? '').trim().split(/\s+/);
    return (
      (parts[0]?.[0] ?? '') + (parts.length > 1 ? parts[parts.length - 1][0] : '')
    ).toUpperCase();
  }

  protected roleLabel(role: Role): string {
    return { ACCOUNTANT: 'Kế toán viên', CHIEF_ACCOUNTANT: 'Kế toán trưởng', ADMIN: 'Quản trị' }[
      role
    ];
  }
}
