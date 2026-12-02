package vn.edu.uet.erpai.common.llm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kiểm tra sau khi sinh: mọi con số "đáng kể" (số tiền, mã chứng từ, số tài khoản dài…) trong câu
 * trả lời phải xuất hiện trong dữ liệu đã đưa cho LLM. Thuần túy, không gọi mô hình. Số không đối
 * chiếu được không bị coi là sai (có thể là phép tính hợp lệ) nhưng người dùng được cảnh báo.
 */
public final class AnswerGrounding {

  private static final Pattern NUMBER = Pattern.compile("\\d[\\d.,]*\\d|\\d");
  private static final Pattern CITATION = Pattern.compile("\\[\\d{1,3}]");
  private static final int MIN_DIGITS = 4;

  private AnswerGrounding() {}

  /** Các số trong {@code answer} (đã chuẩn hóa về chuỗi chữ số) không có trong {@code sources}. */
  public static List<String> ungroundedNumbers(String answer, String... sources) {
    if (answer == null || answer.isBlank()) {
      return List.of();
    }
    var known = new HashSet<String>();
    for (var s : sources) {
      known.addAll(significant(s));
    }
    var out = new ArrayList<String>();
    for (var token : rawTokens(CITATION.matcher(answer).replaceAll(" "))) {
      var digits = digits(token);
      if (isSignificant(digits) && !known.contains(digits) && !out.contains(token)) {
        out.add(token);
      }
    }
    return out;
  }

  private static Set<String> significant(String text) {
    var set = new LinkedHashSet<String>();
    if (text != null) {
      for (var t : rawTokens(text)) {
        var d = digits(t);
        if (isSignificant(d)) set.add(d);
      }
    }
    return set;
  }

  private static List<String> rawTokens(String text) {
    var out = new ArrayList<String>();
    var m = NUMBER.matcher(text);
    while (m.find()) {
      out.add(m.group());
    }
    return out;
  }

  private static String digits(String token) {
    return token.replaceAll("\\D", "");
  }

  /** Đủ dài để là số tiền/mã; bỏ năm (1900–2100) vì xuất hiện trong số hiệu văn bản, ngày tháng. */
  private static boolean isSignificant(String digits) {
    if (digits.length() < MIN_DIGITS) return false;
    if (digits.length() == 4) {
      int y = Integer.parseInt(digits);
      return y < 1900 || y > 2100;
    }
    return true;
  }

  /** Câu cảnh báo gắn cuối câu trả lời; rỗng nếu không có số nào cần cảnh báo. */
  public static String warning(List<String> ungrounded) {
    if (ungrounded.isEmpty()) return "";
    var shown = ungrounded.size() > 5 ? ungrounded.subList(0, 5) : ungrounded;
    return "\n\n⚠ Các số sau chưa đối chiếu được với dữ liệu hệ thống, vui lòng kiểm tra lại: "
        + String.join(", ", shown)
        + (ungrounded.size() > 5 ? "…" : "");
  }
}
