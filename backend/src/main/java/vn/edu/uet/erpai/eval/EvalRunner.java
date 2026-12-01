package vn.edu.uet.erpai.eval;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.edu.uet.erpai.knowledge.service.KnowledgeSearchService;
import vn.edu.uet.erpai.rule.engine.RuleEngine;

/**
 * Chạy bằng: {@code ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,eval}. Đánh giá rule trên
 * chứng từ tổng hợp có nhãn, và (nếu có bộ câu hỏi) đánh giá truy xuất RAG trên kho tri thức đã
 * nạp. Báo cáo → eval/reports/.
 */
@Component
@Profile("eval")
public class EvalRunner implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(EvalRunner.class);

  private final RuleEngine engine;
  private final KnowledgeSearchService knowledge;
  private final ObjectMapper mapper;
  // String (không phải Path): Spring không chấp nhận ".." khi đổi chuỗi cấu hình sang Path
  private final String ragDatasetPath;

  public EvalRunner(
      RuleEngine engine,
      KnowledgeSearchService knowledge,
      ObjectMapper mapper,
      @Value("${app.eval.rag-dataset:../eval/datasets/rag-questions.json}") String ragDatasetPath) {
    this.engine = engine;
    this.knowledge = knowledge;
    this.mapper = mapper.copy().registerModule(new JavaTimeModule());
    this.ragDatasetPath = ragDatasetPath;
  }

  @Override
  public void run(String... args) throws Exception {
    var cases = new SyntheticVoucherFactory(42).generate(1000, 0.3);
    var report = new RuleEvalRunner(engine).run(cases);
    var file = EvalReportWriter.write(report, Path.of("../eval/reports"));
    log.info(
        "Đánh giá rule: {} chứng từ, {} ms, F1 tổng {} → {}",
        report.vouchers(),
        report.elapsedMillis(),
        String.format("%.3f", report.overall().f1()),
        file);

    var dataset = Path.of(ragDatasetPath);
    if (!Files.exists(dataset)) {
      log.info("Bỏ qua đánh giá RAG: chưa có bộ câu hỏi {}", dataset);
      return;
    }
    var questions = mapper.readValue(dataset.toFile(), new TypeReference<List<RagQuestion>>() {});
    var rag = new RagEvalRunner((q, asOf) -> knowledge.search(q, asOf, null)).run(questions);
    log.info(
        "Đánh giá RAG: {} câu, Hit@1 {} Hit@3 {} MRR {}, từ chối đúng {} → {}",
        rag.questions(),
        String.format("%.3f", rag.hitAt1()),
        String.format("%.3f", rag.hitAt3()),
        String.format("%.3f", rag.mrr()),
        String.format("%.3f", rag.refusalRate()),
        EvalReportWriter.write(rag, Path.of("../eval/reports")));
  }
}
