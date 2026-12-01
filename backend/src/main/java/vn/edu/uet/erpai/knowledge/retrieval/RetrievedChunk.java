package vn.edu.uet.erpai.knowledge.retrieval;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Một đoạn tài liệu truy xuất được. {@code vectorSimilarity} là độ tương đồng cosine với câu hỏi
 * (0..1, có thể null); chỉ dùng làm tín hiệu thay thế khi không có reranker (chế độ demo).
 */
public record RetrievedChunk(
    UUID chunkId,
    UUID documentId,
    String docNumber,
    String docTitle,
    String headingPath,
    String content,
    LocalDate effectiveFrom,
    double rrfScore,
    Double rerankScore,
    Double vectorSimilarity) {

  public RetrievedChunk(
      UUID chunkId,
      UUID documentId,
      String docNumber,
      String docTitle,
      String headingPath,
      String content,
      LocalDate effectiveFrom,
      double rrfScore,
      Double rerankScore) {
    this(
        chunkId,
        documentId,
        docNumber,
        docTitle,
        headingPath,
        content,
        effectiveFrom,
        rrfScore,
        rerankScore,
        null);
  }

  public RetrievedChunk withRerankScore(double score) {
    return new RetrievedChunk(
        chunkId,
        documentId,
        docNumber,
        docTitle,
        headingPath,
        content,
        effectiveFrom,
        rrfScore,
        score,
        vectorSimilarity);
  }
}
