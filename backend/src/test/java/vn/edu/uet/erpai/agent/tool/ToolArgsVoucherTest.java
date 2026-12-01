package vn.edu.uet.erpai.agent.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import vn.edu.uet.erpai.common.exception.BusinessException;
import vn.edu.uet.erpai.erp.demo.DemoErpQueryService;
import vn.edu.uet.erpai.erp.model.ErpEntityType;

class ToolArgsVoucherTest {

  private static final String COMPANY = "DEMO";
  private final DemoErpQueryService erp = new DemoErpQueryService();

  private String firstNo(ErpEntityType type) {
    return erp
        .listVouchers(type, COMPANY, LocalDate.now().minusDays(89), LocalDate.now(), 0, 50)
        .items()
        .stream()
        .filter(v -> v.voucherNo() != null && !v.voucherNo().isBlank())
        .findFirst()
        .orElseThrow()
        .voucherNo();
  }

  @Test
  void voucherNumberIsResolvedEvenWhenTheModelGuessesTheWrongType() {
    var no = firstNo(ErpEntityType.PURCHASE_INVOICE);
    // model đoán sai loại (SALES_INVOICE) như quan sát thực tế → vẫn dò ra hóa đơn mua hàng
    var v =
        ToolArgs.voucher(
            erp, COMPANY, Map.of("entityRef", no, "entityType", "SALES_INVOICE"), "entityRef");
    assertThat(v.voucherNo()).isEqualTo(no);
    assertThat(v.entityType()).isEqualTo(ErpEntityType.PURCHASE_INVOICE);
    // không nêu loại, chữ thường
    assertThat(
            ToolArgs.voucher(erp, COMPANY, Map.of("entityRef", no.toLowerCase()), "entityRef")
                .voucherNo())
        .isEqualTo(no);
    // số của loại khác (phiếu chi)
    var pc = firstNo(ErpEntityType.PAYMENT);
    assertThat(ToolArgs.voucher(erp, COMPANY, Map.of("voucherRef", pc), "voucherRef").entityType())
        .isEqualTo(ErpEntityType.PAYMENT);
  }

  @Test
  void guidStillWorksAndUnknownNumbersAreReportedClearly() {
    var v =
        erp.listVouchers(
                ErpEntityType.PAYMENT,
                COMPANY,
                LocalDate.now().minusDays(89),
                LocalDate.now(),
                0,
                1)
            .items()
            .get(0);
    assertThat(
            ToolArgs.voucher(
                    erp,
                    COMPANY,
                    Map.of("entityRef", v.ref(), "entityType", "PAYMENT"),
                    "entityRef")
                .ref())
        .isEqualTo(v.ref());
    assertThatThrownBy(
            () -> ToolArgs.voucher(erp, COMPANY, Map.of("entityRef", "MH99999"), "entityRef"))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("MH99999");
    // khớp chính xác, không nhận khớp một phần ("MH0001" không được trả về MH00011)
    assertThatThrownBy(
            () -> ToolArgs.voucher(erp, COMPANY, Map.of("entityRef", "MH0001"), "entityRef"))
        .isInstanceOf(BusinessException.class);
  }
}
