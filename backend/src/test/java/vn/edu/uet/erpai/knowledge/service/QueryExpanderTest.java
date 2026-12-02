package vn.edu.uet.erpai.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QueryExpanderTest {

  @Test
  void appendsFullFormOfAbbreviations() {
    var q = QueryExpander.expand("HĐ GTGT có MST sai thì sao");
    assertThat(q).startsWith("HĐ GTGT có MST sai thì sao");
    assertThat(q).contains("hóa đơn").contains("giá trị gia tăng").contains("mã số thuế");
  }

  @Test
  void leavesPlainQuestionUntouched() {
    var q = "Mã số thuế gồm bao nhiêu chữ số?";
    assertThat(QueryExpander.expand(q)).isEqualTo(q);
  }

  @Test
  void doesNotMatchInsideWords() {
    assertThat(QueryExpander.expand("tkhác vat1")).isEqualTo("tkhác vat1");
  }

  @Test
  void nullAndBlankPassThrough() {
    assertThat(QueryExpander.expand(null)).isNull();
    assertThat(QueryExpander.expand(" ")).isEqualTo(" ");
  }
}
