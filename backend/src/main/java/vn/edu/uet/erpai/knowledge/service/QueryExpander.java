package vn.edu.uet.erpai.knowledge.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Mở rộng câu hỏi ngắn/viết tắt trước khi truy xuất: nối thêm dạng đầy đủ của từ viết tắt kế toán
 * (giữ nguyên câu gốc). Quy tắc tất định, không gọi LLM nên không tốn thêm độ trễ trên máy CPU. Chỉ
 * gồm từ viết tắt không mơ hồ.
 */
public final class QueryExpander {

  private static final Map<Pattern, String> RULES = new LinkedHashMap<>();

  static {
    add("hđgtgt", "hóa đơn giá trị gia tăng");
    add("hđ", "hóa đơn");
    add("gtgt", "giá trị gia tăng");
    add("vat", "thuế giá trị gia tăng");
    add("tndn", "thuế thu nhập doanh nghiệp");
    add("tncn", "thuế thu nhập cá nhân");
    add("mst", "mã số thuế");
    add("tscđ", "tài sản cố định");
    add("tscd", "tài sản cố định");
    add("ccdc", "công cụ dụng cụ");
    add("nvl", "nguyên vật liệu");
    add("ncc", "nhà cung cấp");
    add("tk", "tài khoản");
    add("ctừ", "chứng từ");
  }

  private QueryExpander() {}

  private static void add(String abbr, String full) {
    RULES.put(
        Pattern.compile(
            "(?<![\\p{L}\\p{N}])" + Pattern.quote(abbr) + "(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
        full);
  }

  public static String expand(String query) {
    if (query == null || query.isBlank()) {
      return query;
    }
    var lower = query.toLowerCase();
    var extra = new StringBuilder();
    for (var e : RULES.entrySet()) {
      if (e.getKey().matcher(query).find() && !lower.contains(e.getValue())) {
        extra.append(' ').append(e.getValue());
      }
    }
    return extra.isEmpty() ? query : query.strip() + " (" + extra.toString().strip() + ")";
  }
}
