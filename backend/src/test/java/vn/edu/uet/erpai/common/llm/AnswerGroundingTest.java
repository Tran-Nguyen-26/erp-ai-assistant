package vn.edu.uet.erpai.common.llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnswerGroundingTest {

  private static final String SOURCE =
      "Số chứng từ: PC00012. Tổng tiền 10.500.000 đồng, MST 0101234567, ngày 2026-11-15.";

  @Test
  void numbersPresentInSourceAreGrounded() {
    var answer = "Phiếu PC00012 có số tiền 10.500.000 đồng của MST 0101234567 [1].";
    assertThat(AnswerGrounding.ungroundedNumbers(answer, SOURCE)).isEmpty();
  }

  @Test
  void differentFormattingOfSameAmountIsStillGrounded() {
    assertThat(AnswerGrounding.ungroundedNumbers("Tổng 10500000 đồng", SOURCE)).isEmpty();
  }

  @Test
  void inventedAmountIsReported() {
    var result = AnswerGrounding.ungroundedNumbers("Số tiền đúng phải là 12.300.000 đồng", SOURCE);
    assertThat(result).containsExactly("12.300.000");
    assertThat(AnswerGrounding.warning(result)).contains("12.300.000").contains("kiểm tra lại");
  }

  @Test
  void shortNumbersYearsAndCitationMarkersAreIgnored() {
    var answer = "Theo Điều 12 [3], thuế suất 10%, năm 2016 và 2026 [12].";
    assertThat(AnswerGrounding.ungroundedNumbers(answer, SOURCE)).isEmpty();
  }

  @Test
  void emptyAnswerOrNoNumbersGivesNoWarning() {
    assertThat(AnswerGrounding.ungroundedNumbers(null, SOURCE)).isEmpty();
    assertThat(AnswerGrounding.warning(java.util.List.of())).isEmpty();
  }
}
