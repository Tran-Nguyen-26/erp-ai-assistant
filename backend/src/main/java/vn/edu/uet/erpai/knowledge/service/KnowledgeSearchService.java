package vn.edu.uet.erpai.knowledge.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.edu.uet.erpai.common.metrics.AppMetrics;
import vn.edu.uet.erpai.knowledge.retrieval.HybridRetriever;
import vn.edu.uet.erpai.knowledge.retrieval.RerankerClient;
import vn.edu.uet.erpai.knowledge.retrieval.RetrievalResult;
import vn.edu.uet.erpai.knowledge.retrieval.RetrievedChunk;

/**
 * API công khai để truy xuất tri thức: hybrid search → rerank → lọc theo ngưỡng. Nguyên tắc #4: nếu
 * điểm rerank cao nhất dưới {@code app.rag.min-score} thì {@code sufficient = false}.
 */
@Service
public class KnowledgeSearchService {

  private final HybridRetriever retriever;
  private final RerankerClient reranker;
  private final RagProperties props;

  private final AppMetrics metrics;

  public KnowledgeSearchService(
      HybridRetriever retriever, RerankerClient reranker, RagProperties props) {
    this(retriever, reranker, props, AppMetrics.noop());
  }

  public KnowledgeSearchService(
      HybridRetriever retriever, RerankerClient reranker, RagProperties props, AppMetrics metrics) {
    this(retriever, reranker, props, metrics, true, 0.57);
  }

  /**
   * @param rerankerEnabled false CHỈ dùng cho chế độ demo khi chưa chạy reranker: xếp hạng bằng
   *     điểm RRF chuẩn hóa về [0,1] (1 = đứng đầu cả tìm kiếm vector lẫn từ khóa) và so với {@code
   *     fallbackMinScore}. Chất lượng thấp hơn rerank; môi trường thật luôn bật reranker.
   */
  @Autowired
  public KnowledgeSearchService(
      HybridRetriever retriever,
      RerankerClient reranker,
      RagProperties props,
      AppMetrics metrics,
      @Value("${app.rag.reranker-enabled:true}") boolean rerankerEnabled,
      @Value("${app.rag.fallback-min-score:0.57}") double fallbackMinScore) {
    this.retriever = retriever;
    this.reranker = reranker;
    this.props = props;
    this.metrics = metrics;
    this.rerankerEnabled = rerankerEnabled;
    this.fallbackMinScore = fallbackMinScore;
    if (!rerankerEnabled) {
      log.warn("Reranker TẮT (chế độ demo): xếp hạng tri thức bằng điểm RRF, chất lượng thấp hơn");
    }
  }

  /**
   * Điểm khi không có reranker: ưu tiên độ tương đồng vector (phân biệt được câu hỏi ngoài kho,
   * điều mà điểm RRF theo thứ hạng không làm được); không có thì dùng RRF chuẩn hóa.
   */
  static double fallbackScore(RetrievedChunk c) {
    if (c.vectorSimilarity() != null) {
      return Math.max(0.0, Math.min(1.0, c.vectorSimilarity()));
    }
    return Math.min(1.0, c.rrfScore() / MAX_RRF);
  }

  /** Điểm RRF lớn nhất có thể (hạng 1 ở cả hai danh sách, k = 60 như trong HybridRetriever). */
  private static final double MAX_RRF = 2.0 / 61;

  private static final org.slf4j.Logger log =
      org.slf4j.LoggerFactory.getLogger(KnowledgeSearchService.class);

  private final boolean rerankerEnabled;
  private final double fallbackMinScore;

  public RetrievalResult search(String query, LocalDate asOf, Integer topK) {
    return metrics.time("rag.retrieval", () -> doSearch(query, asOf, topK));
  }

  private RetrievalResult doSearch(String rawQuery, LocalDate asOf, Integer topK) {
    var query = QueryExpander.expand(rawQuery);
    var candidates = retriever.retrieve(query, asOf == null ? LocalDate.now() : asOf);
    if (candidates.isEmpty()) {
      return new RetrievalResult(List.of(), 0.0, false);
    }
    var scores =
        rerankerEnabled
            ? reranker.rerank(query, candidates.stream().map(RetrievedChunk::content).toList())
            : candidates.stream().mapToDouble(KnowledgeSearchService::fallbackScore).toArray();
    double minScore = rerankerEnabled ? props.minScore() : fallbackMinScore;
    int limit = Math.min(topK == null ? props.topK() : topK, props.topK());
    var ranked =
        IntStream.range(0, candidates.size())
            .mapToObj(i -> candidates.get(i).withRerankScore(scores[i]))
            .sorted(Comparator.comparing(RetrievedChunk::rerankScore).reversed())
            .toList();
    double max = ranked.get(0).rerankScore();
    var kept = ranked.stream().filter(c -> c.rerankScore() >= minScore).limit(limit).toList();
    return new RetrievalResult(kept, max, !kept.isEmpty());
  }
}
