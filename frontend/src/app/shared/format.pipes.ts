import { Pipe, PipeTransform } from '@angular/core';

/** Số tiền kiểu Việt Nam: 6327384.00 → "6.327.384" (giữ phần lẻ nếu khác 0). Nhận số hoặc chuỗi decimal. */
@Pipe({ name: 'vnMoney', standalone: true })
export class VnMoneyPipe implements PipeTransform {
  transform(value: string | number | null | undefined): string {
    if (value === null || value === undefined || value === '') {
      return '';
    }
    const n = typeof value === 'number' ? value : Number(value);
    if (Number.isNaN(n)) {
      return String(value);
    }
    return n.toLocaleString('vi-VN', { maximumFractionDigits: 2 });
  }
}

/** Ngày yyyy-MM-dd (hoặc ISO có giờ) → dd/MM/yyyy. */
@Pipe({ name: 'vnDate', standalone: true })
export class VnDatePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) {
      return '';
    }
    const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
    return m ? `${m[3]}/${m[2]}/${m[1]}` : value;
  }
}

const STATUS: Record<string, string> = {
  OPEN: 'Mở',
  EXPLAINED: 'Đã giải thích',
  PROPOSED: 'Có đề xuất',
  RESOLVED_PENDING_ERP: 'Chờ sửa trên ERP',
  RESOLVED: 'Đã xử lý',
  DISMISSED: 'Bỏ qua',
  PENDING: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
  APPLIED: 'Đã áp dụng',
  SUPERSEDED: 'Bị thay thế',
  EXPORTED: 'Đã xuất phiếu',
  QUEUED: 'Đang chờ',
  RUNNING: 'Đang chạy',
  COMPLETED: 'Hoàn tất',
  FAILED: 'Lỗi',
  CANCELLED: 'Đã hủy',
  DRAFT: 'Nháp',
  CONFIRMED: 'Đã xác nhận',
  READY: 'Sẵn sàng',
  INGESTING: 'Đang nạp',
  ARCHIVED: 'Lưu trữ',
};

/** Nhãn tiếng Việt cho mã trạng thái; mã lạ giữ nguyên. */
@Pipe({ name: 'statusLabel', standalone: true })
export class StatusLabelPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return value ? (STATUS[value] ?? value) : '';
  }
}

export const STATUS_LABELS = STATUS;
