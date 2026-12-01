import { Injectable, Provider } from '@angular/core';
import { MatPaginatorIntl } from '@angular/material/paginator';

/** Nhãn phân trang tiếng Việt. */
@Injectable()
export class ViPaginatorIntl extends MatPaginatorIntl {
  override itemsPerPageLabel = 'Số dòng mỗi trang';
  override nextPageLabel = 'Trang sau';
  override previousPageLabel = 'Trang trước';
  override firstPageLabel = 'Trang đầu';
  override lastPageLabel = 'Trang cuối';
  override getRangeLabel = (page: number, pageSize: number, length: number): string => {
    if (length === 0) {
      return '0 bản ghi';
    }
    const start = page * pageSize + 1;
    const end = Math.min((page + 1) * pageSize, length);
    return `${start}–${end} / ${length.toLocaleString('vi-VN')} bản ghi`;
  };
}

/** Khai báo trong `providers` của từng màn có phân trang (màn tải lười) để không kéo module phân trang vào bundle ban đầu. */
export const VI_PAGINATOR: Provider = { provide: MatPaginatorIntl, useClass: ViPaginatorIntl };
