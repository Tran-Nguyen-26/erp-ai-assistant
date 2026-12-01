import { Component, OnInit, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { AdminApiService } from '../../core/api/admin-api.service';
import { errorMessage } from '../../core/http-error';
import { DashboardStats } from '../../core/models/admin.model';
import { IconComponent } from '../../shared/icon.component';
import { SeverityChipComponent } from '../../shared/severity-chip.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [SeverityChipComponent, IconComponent],
  template: `
    <div class="page">
      <h1>Bảng điều khiển</h1>
      @if (s(); as s) {
        <div class="kpis">
          <div class="kpi">
            <div class="ico err"><app-icon name="alert" [size]="22" /></div>
            <div>
              <div class="label">Vi phạm đang mở</div>
              <div class="value">{{ s.violations.open }}</div>
              <div class="sub">
                Tổng {{ s.violations.total }} · đã xử lý {{ s.violations.resolved }}
              </div>
            </div>
          </div>
          <div class="kpi">
            <div class="ico warn"><app-icon name="clock" [size]="22" /></div>
            <div>
              <div class="label">Đề xuất chờ duyệt</div>
              <div class="value">{{ s.proposals.pending }}</div>
              <div class="sub">Chấp nhận {{ pct(s.proposals.acceptanceRate) }}</div>
            </div>
          </div>
          <div class="kpi">
            <div class="ico info"><app-icon name="spark" [size]="22" /></div>
            <div>
              <div class="label">Giải thích bởi AI</div>
              <div class="value">{{ s.ai.explanations }}</div>
              <div class="sub">
                Có căn cứ {{ pct(s.ai.supportedRate) }} · TB {{ seconds(s.ai.avgLatencyMs) }}
              </div>
            </div>
          </div>
          <div class="kpi">
            <div class="ico ok"><app-icon name="entry" [size]="22" /></div>
            <div>
              <div class="label">Phiếu nhập liệu</div>
              <div class="value">{{ s.entry.drafts }}</div>
              <div class="sub">Đã xác nhận {{ s.entry.confirmed }}</div>
            </div>
          </div>
        </div>

        <div class="cols">
          <div class="card">
            <h3>Vi phạm theo mức độ</h3>
            @for (e of sev(s); track e[0]) {
              <div class="bar-row">
                <app-severity-chip [severity]="e[0]" />
                <div class="bar">
                  <span [class]="e[0]" [style.width.%]="share(e[1], s.violations.total)"></span>
                </div>
                <strong class="num">{{ e[1] }}</strong>
              </div>
            } @empty {
              <span class="muted">Chưa có dữ liệu.</span>
            }
          </div>
          <div class="card">
            <h3>Quy tắc vi phạm nhiều nhất</h3>
            <table>
              <thead>
                <tr>
                  <th>Quy tắc</th>
                  <th class="num">Số lần</th>
                </tr>
              </thead>
              <tbody>
                @for (r of s.topRules; track r.ruleId) {
                  <tr>
                    <td>
                      {{ r.name }}<br /><span class="muted">{{ r.ruleId }}</span>
                    </td>
                    <td class="num">
                      <strong>{{ r.count }}</strong>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="2" class="muted">Chưa có dữ liệu.</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }
    </div>
  `,
  styles: [
    `
      .kpis {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
        gap: 14px;
        margin-bottom: 14px;
      }
      .kpi {
        background: var(--erp-surface);
        border: 1px solid var(--erp-border);
        border-radius: 6px;
        padding: 16px;
        display: flex;
        gap: 14px;
        align-items: flex-start;
      }
      .ico {
        width: 44px;
        height: 44px;
        border-radius: 8px;
        display: grid;
        place-items: center;
        flex: none;
      }
      .ico.err {
        background: var(--erp-err-bg);
        color: var(--erp-err-fg);
      }
      .ico.warn {
        background: var(--erp-warn-bg);
        color: var(--erp-warn-fg);
      }
      .ico.info {
        background: var(--erp-info-bg);
        color: var(--erp-info-fg);
      }
      .ico.ok {
        background: #e6f4ea;
        color: var(--erp-ok);
      }
      .label {
        color: var(--erp-text-2);
        font-size: 12.5px;
      }
      .value {
        font-size: 26px;
        font-weight: 600;
        color: var(--erp-grid-head-text);
        line-height: 1.3;
      }
      .sub {
        font-size: 12px;
        color: var(--erp-text-3);
      }
      .cols {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
        gap: 14px;
      }
      .bar-row {
        display: grid;
        grid-template-columns: 90px 1fr 48px;
        align-items: center;
        gap: 10px;
        margin: 8px 0;
      }
      .bar {
        height: 10px;
        background: #edf1f5;
        border-radius: 5px;
        overflow: hidden;
      }
      .bar span {
        display: block;
        height: 100%;
        border-radius: 5px;
      }
      .bar .ERROR {
        background: #d93025;
      }
      .bar .WARNING {
        background: #f2a600;
      }
      .bar .INFO {
        background: #1a73e8;
      }
    `,
  ],
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly snack = inject(MatSnackBar);
  protected readonly s = signal<DashboardStats | null>(null);

  ngOnInit(): void {
    this.api.stats().subscribe({
      next: (s) => this.s.set(s),
      error: (e) => this.snack.open(errorMessage(e), 'Đóng', { duration: 5000 }),
    });
  }

  protected sev(s: DashboardStats): [string, number][] {
    const order = ['ERROR', 'WARNING', 'INFO'];
    return Object.entries(s.violations.bySeverity).sort(
      (a, b) => order.indexOf(a[0]) - order.indexOf(b[0]),
    );
  }
  protected pct(v: number): string {
    return `${Math.round(v * 100)}%`;
  }

  protected share(n: number, total: number): number {
    return total > 0 ? Math.round((n * 100) / total) : 0;
  }

  protected seconds(ms: number): string {
    return ms ? (ms / 1000).toFixed(0) + ' giây' : '—';
  }
}
