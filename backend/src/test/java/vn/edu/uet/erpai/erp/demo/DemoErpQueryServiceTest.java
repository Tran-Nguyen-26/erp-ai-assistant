package vn.edu.uet.erpai.erp.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import vn.edu.uet.erpai.common.exception.BusinessException;
import vn.edu.uet.erpai.erp.model.ErpAccount;
import vn.edu.uet.erpai.erp.model.ErpEntityType;
import vn.edu.uet.erpai.erp.model.VoucherFilter;
import vn.edu.uet.erpai.erp.service.ErpQueryService;
import vn.edu.uet.erpai.rule.definition.RuleLoader;
import vn.edu.uet.erpai.rule.engine.RuleEngine;
import vn.edu.uet.erpai.rule.engine.RuleReferenceData;
import vn.edu.uet.erpai.rule.engine.SpelRuleEvaluator;
import vn.edu.uet.erpai.rule.engine.SqlRuleEvaluator;

class DemoErpQueryServiceTest {

  // ngày thật: rule FLD_DATE_IN_FUTURE so với hôm nay, đặt ngày cố định sẽ hỏng theo thời gian
  private static final LocalDate TODAY = LocalDate.now();
  private static final String COMPANY = "DEMO";

  private final DemoErpData data = new DemoErpData(2026, TODAY);
  private final DemoErpQueryService erp = new DemoErpQueryService(data);

  private RuleEngine engine() {
    var spel = new SpelRuleEvaluator();
    return new RuleEngine(new RuleLoader(), spel, new SqlRuleEvaluator(erp, spel));
  }

  private static RuleReferenceData reference() {
    var accounts = DemoErpData.accounts();
    return new RuleReferenceData(
        accounts.stream().map(ErpAccount::accountNumber).collect(Collectors.toSet()),
        accounts.stream()
            .filter(ErpAccount::isDetail)
            .map(ErpAccount::accountNumber)
            .collect(Collectors.toSet()),
        accounts.stream()
            .collect(Collectors.toMap(ErpAccount::accountNumber, ErpAccount::accountName)));
  }

  @Test
  void everySupportedTypeHasVouchersAndListingPagesAndFilters() {
    for (var type : ErpQueryService.SUPPORTED_TYPES) {
      long n = erp.countVouchers(type, COMPANY, TODAY.minusDays(89), TODAY);
      assertThat(n).as(type.name()).isPositive();
      var page = erp.listVouchers(type, COMPANY, TODAY.minusDays(89), TODAY, 0, 5);
      assertThat(page.items()).hasSizeLessThanOrEqualTo(5);
      assertThat(page.items())
          .allMatch(v -> COMPANY.equals(v.companyId()) && v.entityType() == type);
      assertThat(erp.listVoucherIds(type, COMPANY, TODAY.minusDays(89), TODAY, 0, 1000))
          .hasSize((int) n);
    }
    var first =
        erp.listVouchers(ErpEntityType.PURCHASE_INVOICE, COMPANY, TODAY.minusDays(89), TODAY, 0, 1)
            .items()
            .get(0);
    assertThat(erp.getVoucher(ErpEntityType.PURCHASE_INVOICE, COMPANY, first.ref()).voucherNo())
        .isEqualTo(first.voucherNo());
    var byNo =
        erp.listVouchers(
            ErpEntityType.PURCHASE_INVOICE,
            COMPANY,
            TODAY.minusDays(89),
            TODAY,
            0,
            100,
            new VoucherFilter(first.voucherNo().isBlank() ? "MH" : first.voucherNo(), ""));
    assertThat(byNo.items()).isNotEmpty();
    assertThatThrownBy(() -> erp.getVoucher(ErpEntityType.PAYMENT, COMPANY, first.ref()))
        .isInstanceOf(BusinessException.class);
    assertThatThrownBy(
            () -> erp.countVouchers(ErpEntityType.PAYMENT, COMPANY, TODAY, TODAY.minusDays(1)))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void generationIsDeterministicAndSynthetic() {
    var again = new DemoErpData(2026, TODAY);
    assertThat(again.entries(ErpEntityType.PAYMENT)).isEqualTo(data.entries(ErpEntityType.PAYMENT));
    assertThat(data.partners()).allMatch(p -> p.name().contains("Demo"));
  }

  @Test
  void everyInjectedFaultIsDetectedByItsRuleAndCleanVouchersStayCleanExceptDuplicateTargets() {
    var engine = engine();
    var reference = reference();
    var missed = new HashMap<String, Integer>();
    var unexpected = new HashMap<String, Integer>();
    var faultCounts = new HashMap<DemoErpData.Fault, Integer>();
    for (var type : ErpQueryService.SUPPORTED_TYPES) {
      for (var entry : data.entries(type)) {
        var v = entry.voucher().withCompanyId(COMPANY);
        var found = new HashSet<String>();
        engine.evaluate(v, engine.rules(), () -> reference).forEach(r -> found.add(r.ruleId()));
        if (entry.fault() != null) {
          faultCounts.merge(entry.fault(), 1, Integer::sum);
          if (!found.contains(entry.fault().ruleId))
            missed.merge(entry.fault().ruleId, 1, Integer::sum);
          found.remove(entry.fault().ruleId);
        }
        // hóa đơn gốc bị một chứng từ khác nhập trùng cũng bị báo trùng (đúng nghiệp vụ)
        found.remove("XDOC_DUPLICATE_INVOICE");
        found.forEach(id -> unexpected.merge(id, 1, Integer::sum));
      }
    }
    assertThat(missed).as("lỗi cài sẵn bị bỏ sót").isEmpty();
    assertThat(unexpected).as("vi phạm ngoài dự kiến trên chứng từ sạch").isEmpty();
    assertThat(faultCounts.keySet())
        .as("mọi loại lỗi đều có mặt trong bộ demo")
        .containsExactlyInAnyOrder(DemoErpData.Fault.values());
  }

  @Test
  void unknownRuleQueriesReturnNothingAndInvalidRefsAreRejected() {
    assertThat(erp.queryRule("rule-payment-exceeds-debt", Map.of())).isEmpty();
    assertThatThrownBy(() -> erp.queryRule("../secret", Map.of()))
        .isInstanceOf(BusinessException.class);
  }
}
