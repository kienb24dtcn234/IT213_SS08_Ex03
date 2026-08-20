package com.rikkei.ragdefensive.dto;

import java.util.List;

/**
 * Kết quả trả về cho client sau khi truy vấn RAG phòng thủ.
 *
 * @param answered  true nếu tìm được tài liệu đạt ngưỡng và (tùy chọn) đã gọi LLM;
 *                  false nếu bị chặn do không có tài liệu liên quan.
 * @param message   nội dung trả về (câu trả lời hoặc thông báo mặc định).
 * @param references danh sách trích đoạn tài liệu tham chiếu (rỗng khi bị chặn).
 */
public record RetrievalResult(
        boolean answered,
        String message,
        List<String> references
) {}
