package com.rikkei.ragdefensive.service;

import com.rikkei.ragdefensive.dto.RetrievalResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Dịch vụ truy vấn RAG có lập trình phòng thủ chống ảo tưởng (hallucination).
 *
 * Cơ chế:
 *  - Chỉ giữ tài liệu có similarity >= similarityThreshold (cấu hình động, mặc định 0.75).
 *  - Giới hạn Top K = 3 để không quá tải Context Window của LLM.
 *  - Nếu sau khi lọc danh sách trống -> KHÔNG gọi LLM, trả về thông báo mặc định.
 */
@Service
public class RAGRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RAGRetrievalService.class);

    private static final String DEFAULT_MESSAGE =
            "Xin lỗi, thông tin bạn tìm kiếm không nằm trong tài liệu quy chế của chúng tôi.";

    private final VectorStore vectorStore;
    private final ChatModel chatModel;

    /** Ngưỡng tương đồng cấu hình động qua application.yml (mặc định 0.75). */
    @Value("${rag.similarity-threshold:0.75}")
    private double similarityThreshold;

    /** Số tài liệu tối đa lấy ra (mặc định 3). */
    @Value("${rag.top-k:3}")
    private int topK;

    public RAGRetrievalService(VectorStore vectorStore, ChatModel chatModel) {
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
    }

    public RetrievalResult query(String userQuestion) {
        // 1. Tìm kiếm tương đồng an toàn: đặt topK và ngưỡng ngay tại SearchRequest.
        SearchRequest request = SearchRequest.builder()
                .query(userQuestion)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build();

        List<Document> docs = vectorStore.similaritySearch(request);

        // 2. Lập trình phòng thủ: lọc lại một lần nữa ở tầng ứng dụng để chắc chắn.
        List<Document> filtered = (docs == null) ? List.of() : docs.stream()
                .filter(d -> d.getScore() != null && d.getScore() >= similarityThreshold)
                .limit(topK)
                .collect(Collectors.toList());

        // 3. Nếu trống -> CHẶN, không gọi LLM (tránh ảo tưởng).
        if (filtered.isEmpty()) {
            log.warn("[RAG-DEFENSE] Chan cau hoi ngoai le: khong tai lieu nao dat nguong {}. " +
                    "KHONG goi LLM. Question=\"{}\"", similarityThreshold, userQuestion);
            return new RetrievalResult(false, DEFAULT_MESSAGE, List.of());
        }

        // 4. Có tài liệu hợp lệ -> ghép context và gọi LLM.
        log.info("[RAG-DEFENSE] Tim thay {} tai lieu dat nguong {}. Goi LLM.",
                filtered.size(), similarityThreshold);

        String context = filtered.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n---\n"));

        String promptText = """
            Bạn là trợ lý tra cứu quy chế nội bộ. Chỉ trả lời DỰA TRÊN ngữ cảnh dưới đây,
            không bịa thông tin ngoài ngữ cảnh.

            === NGỮ CẢNH ===
            %s

            === CÂU HỎI ===
            %s
            """.formatted(context, userQuestion);

        String answer = chatModel.call(new Prompt(promptText))
                .getResult().getOutput().getText();

        List<String> references = filtered.stream()
                .map(Document::getText)
                .collect(Collectors.toList());

        return new RetrievalResult(true, answer, references);
    }
}
