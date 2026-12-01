package vn.edu.uet.erpai.eval;

import java.util.List;

/** Kết quả đánh giá truy xuất RAG. Hit@k/MRR chỉ tính trên câu hỏi có đáp án trong kho. */
public record RagEvalReport(
    int questions,
    int answerable,
    double hitAt1,
    double hitAt3,
    double hitAt5,
    double mrr,
    int unanswerable,
    double refusalRate,
    long p50Millis,
    long p95Millis,
    List<Row> rows) {

  /**
   * Chi tiết từng câu: để chỉnh ngưỡng "không đủ căn cứ" có cơ sở. {@code firstRelevantRank} 0 =
   * không có.
   */
  public record Row(
      String question,
      boolean answerable,
      boolean sufficient,
      double maxScore,
      int firstRelevantRank,
      int returned) {}
}
