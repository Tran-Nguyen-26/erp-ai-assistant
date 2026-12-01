package vn.edu.uet.erpai.erp.demo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import vn.edu.uet.erpai.erp.model.ErpAccount;
import vn.edu.uet.erpai.erp.model.ErpEntityType;
import vn.edu.uet.erpai.erp.model.ErpInvoice;
import vn.edu.uet.erpai.erp.model.ErpJournalLine;
import vn.edu.uet.erpai.erp.model.ErpPartnerRef;
import vn.edu.uet.erpai.erp.model.ErpVoucher;

/**
 * Bộ dữ liệu ERP TỔNG HỢP cho chế độ demo (profile {@code demo}): đối tác, hàng hóa, danh mục tài
 * khoản và chứng từ của 8 loại, sinh xác định theo seed, KHÔNG lấy từ dữ liệu công ty. Khoảng 1/4
 * chứng từ được cài lỗi để thử rà soát, giải thích và đề xuất sửa.
 */
public final class DemoErpData {

  /** Lỗi cài sẵn và rule kỳ vọng phát hiện. */
  public enum Fault {
    BAD_TAX_CODE("FLD_TAX_CODE_FORMAT"),
    BLANK_VOUCHER_NO("FLD_REQUIRED_FIELDS"),
    FUTURE_DATE("FLD_DATE_IN_FUTURE"),
    PARENT_ACCOUNT("DOC_ACCOUNT_NOT_DETAIL"),
    UNKNOWN_ACCOUNT("REG_ACCOUNT_REGIME_MISMATCH"),
    DUPLICATE_INVOICE("XDOC_DUPLICATE_INVOICE"),
    PRICE_OUTLIER("ANM_UNIT_PRICE_OUTLIER");

    public final String ruleId;

    Fault(String ruleId) {
      this.ruleId = ruleId;
    }
  }

  public record Item(String id, String name, BigDecimal basePrice, String unit) {}

  /** Chứng từ kèm lỗi đã cài (null = sạch); dùng cho test. */
  public record Entry(ErpVoucher voucher, Fault fault) {}

  // Danh mục tài khoản rút gọn theo hệ thống tài khoản phổ biến (thông tin công khai).
  private static final String[][] ACCOUNTS = {
    {"111", "Tiền mặt", "0"},
    {"1111", "Tiền Việt Nam", "1"},
    {"112", "Tiền gửi ngân hàng", "0"},
    {"1121", "Tiền Việt Nam gửi ngân hàng", "1"},
    {"131", "Phải thu của khách hàng", "1"},
    {"133", "Thuế GTGT được khấu trừ", "0"},
    {"1331", "Thuế GTGT được khấu trừ của hàng hóa, dịch vụ", "1"},
    {"153", "Công cụ, dụng cụ", "1"},
    {"156", "Hàng hóa", "0"},
    {"1561", "Giá mua hàng hóa", "1"},
    {"331", "Phải trả cho người bán", "1"},
    {"333", "Thuế và các khoản phải nộp Nhà nước", "0"},
    {"3331", "Thuế GTGT phải nộp", "0"},
    {"33311", "Thuế GTGT đầu ra", "1"},
    {"511", "Doanh thu bán hàng và cung cấp dịch vụ", "0"},
    {"5111", "Doanh thu bán hàng hóa", "1"},
    {"521", "Các khoản giảm trừ doanh thu", "0"},
    {"5213", "Hàng bán bị trả lại", "1"},
    {"642", "Chi phí quản lý kinh doanh", "0"},
    {"6422", "Chi phí quản lý doanh nghiệp", "1"},
  };

  private static final String[] SUPPLIER_NAMES = {
    "Công ty TNHH Demo Văn Phòng Phẩm An Phát", "Công ty CP Demo Thiết Bị Bình Minh",
    "Công ty TNHH Demo Thương Mại Cát Tường", "Công ty CP Demo Vật Tư Đông Á",
  };
  private static final String[] CUSTOMER_NAMES = {
    "Công ty TNHH Demo Khách Hàng Hải Đăng", "Công ty CP Demo Phân Phối Kim Long",
    "Cửa hàng Demo Minh Châu", "Công ty TNHH Demo Dịch Vụ Lam Sơn",
  };
  private static final String[] BAD_TAX_CODES = {
    "12345", "01012345AB", "0101-234567", "01012345678901"
  };

  private final Random random;
  private final LocalDate today;
  private final List<ErpPartnerRef> suppliers = new ArrayList<>();
  private final List<ErpPartnerRef> customers = new ArrayList<>();
  private final List<Item> items = new ArrayList<>();
  private final Map<ErpEntityType, List<Entry>> entries = new EnumMap<>(ErpEntityType.class);
  private int seq;

  public DemoErpData(long seed, LocalDate today) {
    this.random = new Random(seed);
    this.today = today;
    for (int i = 0; i < SUPPLIER_NAMES.length; i++) {
      suppliers.add(
          new ErpPartnerRef(
              uuid("supplier-" + i), "NCC%02d".formatted(i + 1), SUPPLIER_NAMES[i], taxCode()));
    }
    for (int i = 0; i < CUSTOMER_NAMES.length; i++) {
      customers.add(
          new ErpPartnerRef(
              uuid("customer-" + i), "KH%02d".formatted(i + 1), CUSTOMER_NAMES[i], taxCode()));
    }
    String[][] goods = {
      {"Giấy A4 Demo (ram)", "75000", "Ram"}, {"Bút bi Demo (hộp)", "60000", "Hộp"},
      {"Mực in Demo", "450000", "Hộp"}, {"Bàn phím Demo", "350000", "Cái"},
      {"Chuột máy tính Demo", "180000", "Cái"}, {"Ghế văn phòng Demo", "1200000", "Cái"},
      {"Màn hình Demo 24 inch", "3200000", "Cái"}, {"Ổ cứng Demo 1TB", "1500000", "Cái"},
    };
    for (int i = 0; i < goods.length; i++) {
      items.add(new Item(uuid("item-" + i), goods[i][0], new BigDecimal(goods[i][1]), goods[i][2]));
    }
    for (var t : ErpEntityType.values()) {
      entries.put(t, new ArrayList<>());
    }
    generate();
  }

  public static List<ErpAccount> accounts() {
    var out = new ArrayList<ErpAccount>();
    for (var a : ACCOUNTS) {
      out.add(new ErpAccount(a[0], a[1], "1".equals(a[2]), true));
    }
    return out;
  }

  public List<Entry> entries(ErpEntityType type) {
    return entries.getOrDefault(type, List.of());
  }

  public List<ErpPartnerRef> partners() {
    var all = new ArrayList<>(suppliers);
    all.addAll(customers);
    return all;
  }

  // ---------- sinh dữ liệu ----------

  private void generate() {
    // hóa đơn mua: mỗi NCC bán 2 mặt hàng cố định → đủ mẫu thống kê đơn giá cho
    // ANM_UNIT_PRICE_OUTLIER
    for (int i = 0; i < 70; i++) {
      var fault = pickFault(Fault.values());
      var supplier = suppliers.get(random.nextInt(suppliers.size()));
      int s = suppliers.indexOf(supplier);
      var lines = new ArrayList<ErpJournalLine>();
      for (int k = 0; k < 2; k++) {
        var item = items.get(s * 2 + k);
        boolean outlier = fault == Fault.PRICE_OUTLIER && k == 0;
        lines.add(goodsLine(k + 1, item, "1561", "331", "1331", outlier));
      }
      if (random.nextInt(3) == 0) {
        lines.add(
            serviceLine(
                lines.size() + 1, "Phí vận chuyển", "6422", "331", new BigDecimal("200000")));
      }
      add(
          ErpEntityType.PURCHASE_INVOICE,
          210,
          "MH",
          supplier,
          "Mua hàng của " + supplier.code(),
          lines,
          fault,
          true);
    }
    for (int i = 0; i < 40; i++) {
      var customer = customers.get(random.nextInt(customers.size()));
      var lines = new ArrayList<ErpJournalLine>();
      int n = 1 + random.nextInt(2);
      for (int k = 0; k < n; k++) {
        var item = items.get(random.nextInt(items.size()));
        lines.add(goodsLine(k + 1, item, "131", "5111", "33311", false));
      }
      add(
          ErpEntityType.SALES_INVOICE,
          320,
          "BH",
          customer,
          "Bán hàng cho " + customer.code(),
          lines,
          pickBasic(),
          true);
    }
    simple(ErpEntityType.PAYMENT, 111, "PC", true, "331", "1111", "Chi trả tiền hàng");
    simple(ErpEntityType.RECEIPT, 101, "PT", false, "1111", "131", "Thu tiền khách hàng");
    simple(ErpEntityType.BANK_DEBIT, 121, "UNC", true, "331", "1121", "Ủy nhiệm chi trả người bán");
    simple(ErpEntityType.BANK_CREDIT, 160, "BC", false, "1121", "131", "Khách hàng chuyển khoản");
    simple(ErpEntityType.PURCHASE_RETURN, 220, "TLM", true, "331", "1561", "Trả lại hàng mua");
    simple(ErpEntityType.SALES_RETURN, 330, "TLB", false, "5213", "131", "Hàng bán bị trả lại");
  }

  private void simple(
      ErpEntityType type,
      int typeId,
      String prefix,
      boolean supplier,
      String debit,
      String credit,
      String desc) {
    for (int i = 0; i < 20; i++) {
      var partner = (supplier ? suppliers : customers).get(random.nextInt(4));
      var amount = BigDecimal.valueOf(500_000L * (1 + random.nextInt(40)));
      var lines = List.of(serviceLine(1, desc, debit, credit, amount));
      add(
          type,
          typeId,
          prefix,
          partner,
          desc + " " + partner.code(),
          new ArrayList<>(lines),
          pickBasic(),
          false);
    }
  }

  private Fault pickBasic() {
    return pickFault(
        Fault.BAD_TAX_CODE,
        Fault.BLANK_VOUCHER_NO,
        Fault.FUTURE_DATE,
        Fault.PARENT_ACCOUNT,
        Fault.UNKNOWN_ACCOUNT);
  }

  private Fault pickFault(Fault... allowed) {
    return random.nextInt(4) == 0 ? allowed[random.nextInt(allowed.length)] : null;
  }

  private void add(
      ErpEntityType type,
      int typeId,
      String prefix,
      ErpPartnerRef partner,
      String desc,
      List<ErpJournalLine> lines,
      Fault fault,
      boolean withInvoice) {
    int n = ++seq;
    var ref = uuid(type + "-" + n);
    var date = today.minusDays(random.nextInt(90));
    var no = "%s%05d".formatted(prefix, n);
    if (fault != null) {
      partner = applyHeaderFault(fault, partner, lines);
      if (fault == Fault.BLANK_VOUCHER_NO) {
        no = "";
      } else if (fault == Fault.FUTURE_DATE) {
        date = today.plusDays(3 + random.nextInt(60));
      }
    }
    var total = BigDecimal.ZERO;
    var vat = BigDecimal.ZERO;
    for (var l : lines) {
      total = total.add(l.amount());
      vat = vat.add(l.vatAmount());
    }
    ErpInvoice invoice = null;
    if (withInvoice) {
      var series = "C26TDM";
      var invoiceNo = "%07d".formatted(1000 + n);
      if (fault == Fault.DUPLICATE_INVOICE) {
        var prev =
            entries.get(type).stream()
                .filter(e -> e.voucher().invoice() != null && e.voucher().partner() != null)
                .reduce((a, b) -> b);
        if (prev.isPresent()) {
          var pv = prev.get().voucher();
          partner = pv.partner();
          series = pv.invoice().invoiceSeries();
          invoiceNo = pv.invoice().invoiceNo();
        } else {
          fault = null; // chưa có hóa đơn nào để trùng
        }
      }
      boolean isSale = type == ErpEntityType.SALES_INVOICE;
      invoice =
          new ErpInvoice(
              "1",
              series,
              invoiceNo,
              date,
              isSale ? "0100000000" : partner.taxCode(),
              isSale ? "Công ty Demo (đơn vị sử dụng)" : partner.name(),
              total,
              vat,
              BigDecimal.ZERO,
              total.add(vat),
              random.nextBoolean() ? "BANK_TRANSFER" : "CASH");
    }
    var voucher =
        new ErpVoucher(
            ref,
            null,
            type,
            typeId,
            no,
            date,
            date,
            desc,
            partner,
            "VND",
            BigDecimal.ONE,
            withInvoice ? total.add(vat) : total,
            vat,
            BigDecimal.ZERO,
            true,
            lines,
            invoice);
    entries.get(type).add(new Entry(voucher, fault));
  }

  /** Áp lỗi lên đối tác hoặc dòng đầu tiên; trả về đối tác (có thể đã đổi MST). */
  private ErpPartnerRef applyHeaderFault(
      Fault fault, ErpPartnerRef partner, List<ErpJournalLine> lines) {
    return switch (fault) {
      case BAD_TAX_CODE ->
          new ErpPartnerRef(
              partner.id(),
              partner.code(),
              partner.name(),
              BAD_TAX_CODES[random.nextInt(BAD_TAX_CODES.length)]);
      case PARENT_ACCOUNT -> {
        lines.set(0, withDebit(lines.get(0), parentOf(lines.get(0).debitAccount())));
        yield partner;
      }
      case UNKNOWN_ACCOUNT -> {
        lines.set(0, withDebit(lines.get(0), "9999"));
        yield partner;
      }
      default -> partner; // các lỗi còn lại xử lý ở nơi khác
    };
  }

  private ErpJournalLine goodsLine(
      int no, Item item, String debit, String credit, String vatAccount, boolean outlier) {
    var qty = BigDecimal.valueOf(1 + random.nextInt(20));
    var factor =
        outlier ? new BigDecimal("4") : BigDecimal.valueOf(0.95 + random.nextDouble() * 0.10);
    var price = item.basePrice().multiply(factor).setScale(0, RoundingMode.HALF_UP);
    var amount = price.multiply(qty);
    var vat =
        amount.multiply(BigDecimal.TEN).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    return new ErpJournalLine(
        no,
        item.name(),
        debit,
        credit,
        amount,
        amount,
        item.id(),
        qty,
        price,
        BigDecimal.TEN,
        vat,
        vatAccount);
  }

  private static ErpJournalLine serviceLine(
      int no, String desc, String debit, String credit, BigDecimal amount) {
    return new ErpJournalLine(
        no,
        desc,
        debit,
        credit,
        amount,
        amount,
        null,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        null);
  }

  private static ErpJournalLine withDebit(ErpJournalLine l, String debit) {
    return new ErpJournalLine(
        l.lineNo(),
        l.description(),
        debit,
        l.creditAccount(),
        l.amount(),
        l.amountOriginal(),
        l.materialGoodsId(),
        l.quantity(),
        l.unitPrice(),
        l.vatRate(),
        l.vatAmount(),
        l.vatAccount());
  }

  /** Tài khoản cha (không chi tiết) của một tài khoản chi tiết; tài khoản không có cha → "156". */
  private static String parentOf(String account) {
    for (var a : ACCOUNTS) {
      if (!"1".equals(a[2]) && account.startsWith(a[0]) && !account.equals(a[0])) {
        return a[0];
      }
    }
    return "156";
  }

  private String taxCode() {
    var sb = new StringBuilder("0");
    for (int i = 0; i < 9; i++) sb.append(random.nextInt(10));
    return sb.toString();
  }

  static String uuid(String key) {
    return UUID.nameUUIDFromBytes(("erpai-demo:" + key).getBytes(StandardCharsets.UTF_8))
        .toString();
  }
}
