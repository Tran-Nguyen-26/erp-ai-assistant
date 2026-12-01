import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/http-error';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatProgressBarModule],
  template: `
    <div class="wrap">
      <section class="intro">
        <div class="brand"><span class="logo">AI</span> ERP AI Assistant</div>
        <h2>Trợ lý rà soát chứng từ và hỗ trợ nhập liệu kế toán</h2>
        <ul>
          <li>Kiểm tra chứng từ tự động bằng bộ quy tắc</li>
          <li>Giải thích sai sót kèm trích dẫn căn cứ</li>
          <li>Đề xuất sửa được kiểm chứng, có người duyệt</li>
          <li>Dữ liệu xử lý tại chỗ, không rời hệ thống</li>
        </ul>
      </section>
      <form class="box" (ngSubmit)="submit()">
        <h1>Đăng nhập</h1>
        <p class="muted">Sử dụng tài khoản được cấp để tiếp tục</p>
        <mat-form-field appearance="outline">
          <mat-label>Tên đăng nhập</mat-label>
          <input matInput name="username" [(ngModel)]="username" autocomplete="username" required />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Mật khẩu</mat-label>
          <input
            matInput
            type="password"
            name="password"
            [(ngModel)]="password"
            autocomplete="current-password"
            required
          />
        </mat-form-field>
        @if (error()) {
          <p class="err" role="alert">{{ error() }}</p>
        }
        @if (busy()) {
          <mat-progress-bar mode="indeterminate" />
        }
        <button mat-flat-button type="submit" [disabled]="busy() || !username || !password">
          Đăng nhập
        </button>
      </form>
    </div>
  `,
  styles: [
    `
      .wrap {
        min-height: 100vh;
        display: grid;
        grid-template-columns: minmax(0, 1.1fr) minmax(340px, 0.9fr);
        background: var(--erp-surface);
      }
      .intro {
        background: linear-gradient(155deg, #0b2f52 0%, #0f3b66 45%, #0b6bcb 100%);
        color: #dce9f6;
        padding: 56px 64px;
        display: flex;
        flex-direction: column;
        justify-content: center;
        gap: 18px;
      }
      .brand {
        display: flex;
        align-items: center;
        gap: 10px;
        font-size: 18px;
        font-weight: 600;
        color: #fff;
      }
      .logo {
        width: 36px;
        height: 36px;
        border-radius: 8px;
        background: #0b6bcb;
        display: grid;
        place-items: center;
        font-size: 14px;
        box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.25);
      }
      .intro h2 {
        font-size: 26px;
        line-height: 1.35;
        color: #fff;
        margin: 8px 0;
        max-width: 520px;
      }
      .intro ul {
        margin: 0;
        padding-left: 18px;
        line-height: 2;
      }
      .box {
        align-self: center;
        justify-self: center;
        width: min(360px, calc(100% - 32px));
        display: flex;
        flex-direction: column;
        gap: 4px;
        padding: 24px 0;
      }
      h1 {
        margin: 0;
        font-size: 22px;
        font-weight: 600;
        color: var(--erp-grid-head-text);
      }
      .muted {
        margin: 2px 0 18px;
      }
      button {
        height: 40px;
      }
      .err {
        color: var(--erp-err-fg);
        background: var(--erp-err-bg);
        border-radius: 4px;
        padding: 8px 10px;
        margin: 0 0 8px;
      }
      @media (max-width: 760px) {
        .wrap {
          grid-template-columns: 1fr;
        }
        .intro {
          padding: 28px 20px;
        }
        .intro h2 {
          font-size: 20px;
        }
      }
    `,
  ],
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected username = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected submit(): void {
    this.busy.set(true);
    this.error.set('');
    this.auth.login(this.username, this.password).subscribe({
      next: () => void this.router.navigate(['/']),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
