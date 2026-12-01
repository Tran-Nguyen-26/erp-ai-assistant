package vn.edu.uet.erpai.erp.demo;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.uet.erpai.common.exception.BusinessException;
import vn.edu.uet.erpai.erp.model.ErpAccount;
import vn.edu.uet.erpai.erp.model.ErpEntityType;
import vn.edu.uet.erpai.erp.model.ErpPage;
import vn.edu.uet.erpai.erp.model.ErpPartnerRef;
import vn.edu.uet.erpai.erp.model.ErpVoucher;
import vn.edu.uet.erpai.erp.model.VoucherFilter;
import vn.edu.uet.erpai.erp.service.ErpQueryService;

/**
 * Thay ERP SQL Server bằng dữ liệu TỔNG HỢP trong bộ nhớ khi chạy profile {@code demo}, để thử toàn
 * bộ ứng dụng mà không cần DB công ty. Chỉ đọc; giả lập cả các truy vấn rule liên chứng từ (hóa đơn
 * trùng, đơn giá bất thường). Không bao giờ bật ở môi trường thật.
 */
@Service
@Primary
@Profile("demo")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // không mở transaction SQL Server
public class DemoErpQueryService extends ErpQueryService {

  private static final Logger log = LoggerFactory.getLogger(DemoErpQueryService.class);

  private final DemoErpData data;

  public DemoErpQueryService() {
    this(new DemoErpData(2026, LocalDate.now()));
  }

  DemoErpQueryService(DemoErpData data) {
    super(null, null, null);
    this.data = data;
    log.warn(
        "ERP ĐANG CHẠY CHẾ ĐỘ DEMO: dữ liệu chứng từ là dữ liệu tổng hợp, không phải dữ liệu thật");
  }

  // ---------- chứng từ ----------

  @Override
  public ErpVoucher getVoucher(ErpEntityType type, String companyId, String entityRef) {
    supported(type);
    var ref = entityRef == null ? "" : entityRef.split("@", 2)[0];
    return data.entries(type).stream()
        .map(DemoErpData.Entry::voucher)
        .filter(v -> v.ref().equalsIgnoreCase(ref))
        .findFirst()
        .map(v -> v.withCompanyId(companyId))
        .orElseThrow(
            () ->
                new BusinessException(
                    "ERP_VOUCHER_NOT_FOUND", "Không tìm thấy chứng từ", HttpStatus.NOT_FOUND));
  }

  @Override
  public ErpVoucher getSalesInvoice(String companyId, String entityRef) {
    return getVoucher(ErpEntityType.SALES_INVOICE, companyId, entityRef);
  }

  @Override
  public ErpVoucher getPurchaseInvoice(String companyId, String entityRef) {
    return getVoucher(ErpEntityType.PURCHASE_INVOICE, companyId, entityRef);
  }

  @Override
  public ErpVoucher getSimple(ErpEntityType type, String companyId, String entityRef) {
    return getVoucher(type, companyId, entityRef);
  }

  @Override
  public ErpPage<ErpVoucher> listVouchers(
      ErpEntityType type, String companyId, LocalDate from, LocalDate to, int page, int size) {
    return listVouchers(type, companyId, from, to, page, size, VoucherFilter.NONE);
  }

  @Override
  public ErpPage<ErpVoucher> listVouchers(
      ErpEntityType type,
      String companyId,
      LocalDate from,
      LocalDate to,
      int page,
      int size,
      VoucherFilter filter) {
    var all = inPeriod(type, companyId, from, to).stream().filter(v -> matches(v, filter)).toList();
    int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    int safePage = Math.max(page, 0);
    var items = all.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
    return new ErpPage<>(items, safePage, safeSize, all.size());
  }

  @Override
  public long countVouchers(ErpEntityType type, String companyId, LocalDate from, LocalDate to) {
    return inPeriod(type, companyId, from, to).size();
  }

  @Override
  public List<String> listVoucherIds(
      ErpEntityType type, String companyId, LocalDate from, LocalDate to, long offset, int size) {
    int safe = Math.min(Math.max(size, 1), MAX_ID_PAGE_SIZE);
    return inPeriod(type, companyId, from, to).stream()
        .skip(Math.max(offset, 0))
        .limit(safe)
        .map(ErpVoucher::ref)
        .toList();
  }

  @Override
  public ErpPage<ErpVoucher> listPurchaseInvoices(
      String companyId, LocalDate from, LocalDate to, int page, int size) {
    return listVouchers(ErpEntityType.PURCHASE_INVOICE, companyId, from, to, page, size);
  }

  @Override
  public long countPurchaseInvoices(String companyId, LocalDate from, LocalDate to) {
    return countVouchers(ErpEntityType.PURCHASE_INVOICE, companyId, from, to);
  }

  @Override
  public List<String> listPurchaseInvoiceIds(
      String companyId, LocalDate from, LocalDate to, long offset, int size) {
    return listVoucherIds(ErpEntityType.PURCHASE_INVOICE, companyId, from, to, offset, size);
  }

  // ---------- danh mục ----------

  @Override
  public Optional<ErpPartnerRef> findPartnerByTaxCode(String companyId, String taxCode) {
    if (taxCode == null || taxCode.isBlank()) {
      return Optional.empty();
    }
    return data.partners().stream().filter(p -> taxCode.strip().equals(p.taxCode())).findFirst();
  }

  @Override
  public List<ErpAccount> listAccounts(String companyId, int page, int size) {
    var all = DemoErpData.accounts();
    int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    return all.stream().skip((long) Math.max(page, 0) * safeSize).limit(safeSize).toList();
  }

  // ---------- rule liên chứng từ (giả lập cùng ngữ nghĩa với file SQL) ----------

  @Override
  public List<Map<String, Object>> queryRule(String sqlRef, Map<String, Object> params) {
    if (sqlRef == null || !sqlRef.matches("^rule-[a-z0-9-]+$")) {
      throw new BusinessException("ERP_SQL_REF_INVALID", "sqlRef không hợp lệ");
    }
    return switch (sqlRef) {
      case "rule-duplicate-invoice" -> duplicateInvoice(params);
      case "rule-unit-price-outlier" -> unitPriceOutlier(params);
      default -> List.of(); // rule đang tắt / chưa giả lập: không báo
    };
  }

  private List<Map<String, Object>> duplicateInvoice(Map<String, Object> p) {
    var out = new ArrayList<Map<String, Object>>();
    for (var e : data.entries(ErpEntityType.PURCHASE_INVOICE)) {
      var v = e.voucher();
      var inv = v.invoice();
      if (inv == null || v.ref().equals(p.get("entityRef"))) continue;
      if (eq(inv.sellerTaxCode(), p.get("sellerTaxCode"))
          && eq(inv.invoiceSeries(), p.get("invoiceSeries"))
          && eq(inv.invoiceNo(), p.get("invoiceNo"))) {
        out.add(Map.of("ref", v.ref(), "voucherNo", v.voucherNo(), "voucherDate", v.voucherDate()));
      }
    }
    return out.stream().limit(5).toList();
  }

  /**
   * Cùng NCC + mặt hàng trong kỳ nhìn lại: |đơn giá − TB| > k·độ lệch chuẩn, khi đủ minSamples mẫu.
   */
  private List<Map<String, Object>> unitPriceOutlier(Map<String, Object> p) {
    var price = number(p.get("unitPrice"));
    if (price == null || p.get("materialGoodsId") == null) return List.of();
    var since = p.get("sinceDate") instanceof java.sql.Date d ? d.toLocalDate() : null;
    var samples = new ArrayList<BigDecimal>();
    for (var e : data.entries(ErpEntityType.PURCHASE_INVOICE)) {
      var v = e.voucher();
      if (v.ref().equals(p.get("entityRef"))
          || v.partner() == null
          || !eq(v.partner().id(), p.get("partnerId"))) continue;
      if (since != null && v.voucherDate().isBefore(since)) continue;
      for (var l : v.lines()) {
        if (eq(l.materialGoodsId(), p.get("materialGoodsId"))
            && l.unitPrice() != null
            && l.unitPrice().signum() > 0) {
          samples.add(l.unitPrice());
        }
      }
    }
    var minSamples = number(p.get("minSamples"));
    if (samples.size() < (minSamples == null ? 5 : minSamples.intValue())) return List.of();
    var mc = MathContext.DECIMAL64;
    var n = BigDecimal.valueOf(samples.size());
    var avg = samples.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(n, mc);
    var variance =
        samples.stream()
            .map(x -> x.subtract(avg).pow(2))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(n, mc);
    var std = variance.sqrt(mc);
    var k = number(p.get("k"));
    if (price.subtract(avg).abs().compareTo(std.multiply(k == null ? BigDecimal.valueOf(3) : k))
        <= 0) return List.of();
    return List.of(
        Map.of("avgPrice", avg.setScale(0, java.math.RoundingMode.HALF_UP), "n", samples.size()));
  }

  // ---------- tiện ích ----------

  private List<ErpVoucher> inPeriod(
      ErpEntityType type, String companyId, LocalDate from, LocalDate to) {
    supported(type);
    if (from == null || to == null || from.isAfter(to)) {
      throw new BusinessException("ERP_INVALID_PERIOD", "Khoảng ngày không hợp lệ");
    }
    return data.entries(type).stream()
        .map(DemoErpData.Entry::voucher)
        .filter(v -> !v.voucherDate().isBefore(from) && !v.voucherDate().isAfter(to))
        .sorted(
            Comparator.comparing(ErpVoucher::voucherDate).reversed().thenComparing(ErpVoucher::ref))
        .map(v -> v.withCompanyId(companyId))
        .toList();
  }

  private static boolean matches(ErpVoucher v, VoucherFilter f) {
    if (!f.partnerTaxCode().isEmpty()
        && (v.partner() == null || !f.partnerTaxCode().equals(v.partner().taxCode()))) {
      return false;
    }
    if (f.q().isEmpty()) return true;
    var q = f.q().toLowerCase(Locale.ROOT);
    return contains(v.voucherNo(), q)
        || contains(v.description(), q)
        || (v.partner() != null && contains(v.partner().name(), q));
  }

  private static boolean contains(String s, String q) {
    return s != null && s.toLowerCase(Locale.ROOT).contains(q);
  }

  private static boolean eq(String a, Object b) {
    return a != null && b != null && a.equalsIgnoreCase(String.valueOf(b));
  }

  private static BigDecimal number(Object o) {
    return o instanceof BigDecimal b
        ? b
        : o instanceof Number n ? new BigDecimal(n.toString()) : null;
  }

  private static void supported(ErpEntityType type) {
    if (!SUPPORTED_TYPES.contains(type)) {
      throw new BusinessException(
          "RULE_ENTITY_TYPE_UNSUPPORTED", "Chưa hỗ trợ loại chứng từ " + type);
    }
  }
}
