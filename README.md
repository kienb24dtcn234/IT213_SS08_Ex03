# Bài 3: Tối Ưu Truy Vấn RAG Phòng Thủ & Tránh Ảo Tưởng

Spring Boot + Spring AI + pgvector. `RAGRetrievalService` tìm kiếm tài liệu tương đồng an toàn, lập trình phòng thủ để chặn câu hỏi ngoài lề, không gọi LLM khi không có tài liệu liên quan.

## Cấu trúc

```
rag-defensive-retrieval/
├── pom.xml
└── src/main/
    ├── java/com/rikkei/ragdefensive/
    │   ├── RagDefensiveApplication.java
    │   ├── service/RAGRetrievalService.java   # Logic phòng thủ (threshold, topK, chặn LLM)
    │   ├── controller/RAGController.java       # POST /api/v1/rag/query
    │   └── dto/RetrievalResult.java
    └── resources/application.yml               # rag.similarity-threshold, rag.top-k
```

## Cơ chế phòng thủ (theo đề bài)

| Yêu cầu | Cách triển khai |
|---------|-----------------|
| Chỉ giữ tài liệu similarity >= threshold (động, vd 0.75) | `@Value("${rag.similarity-threshold:0.75}")` + `SearchRequest.similarityThreshold()` + lọc lại tầng app |
| Top K = 3 tránh quá tải Context Window | `@Value("${rag.top-k:3}")` + `SearchRequest.topK()` + `.limit(topK)` |
| Danh sách trống -> không gọi LLM, trả thông báo mặc định | `if (filtered.isEmpty()) return RetrievalResult(false, DEFAULT_MESSAGE, [])` |

## Chạy

```bash
export OPENROUTER_API_KEY="sk-or-..."
export DB_PASSWORD="..."
mvn spring-boot:run
```

## Test câu hỏi ngoài lề (bị chặn)

```bash
curl -X POST "http://localhost:8080/api/v1/rag/query" \
  -H "Content-Type: application/json" \
  -d '{"question": "Làm thế nào để học Java?"}'
```

Response mong đợi (không gọi LLM):

```json
{
  "answered": false,
  "message": "Xin lỗi, thông tin bạn tìm kiếm không nằm trong tài liệu quy chế của chúng tôi.",
  "references": []
}
```

Log console minh chứng:

```
WARN  c.r.r.service.RAGRetrievalService : [RAG-DEFENSE] Chan cau hoi ngoai le: khong tai lieu nao dat nguong 0.75. KHONG goi LLM. Question="Làm thế nào để học Java?"
```

---

## Phân tích các phép đo khoảng cách vector trong pgvector

| Phép đo | Toán tử pgvector | Bản chất | Đặc điểm |
|---------|------------------|----------|----------|
| **Cosine Similarity / Distance** | `<=>` | Đo **góc** giữa hai vector, bỏ qua độ dài (magnitude) | Distance = 1 − cosine. Càng gần 0 càng tương đồng |
| **L2 (Euclidean) Distance** | `<->` | Đo **khoảng cách hình học thẳng** giữa hai điểm | Nhạy cảm với độ dài vector; chịu ảnh hưởng bởi magnitude |
| **Dot Product (Inner Product)** | `<#>` | Tích vô hướng (pgvector trả về **âm** của dot product) | Kết hợp cả hướng lẫn độ lớn |

**Vì sao Cosine Similarity phù hợp nhất cho tìm kiếm ngữ nghĩa văn bản:**

1. **Chỉ quan tâm hướng, không quan tâm độ dài.** Trong không gian embedding, *ý nghĩa* của văn bản được mã hóa bởi **hướng** của vector, không phải độ dài. Một đoạn văn dài và một câu ngắn cùng chủ đề sẽ có hướng gần nhau nhưng magnitude khác nhau. Cosine loại bỏ ảnh hưởng của độ dài nên đo đúng "mức độ cùng chủ đề".

2. **L2 bị nhiễu bởi độ dài.** Hai văn bản cùng nghĩa nhưng độ dài khác nhau có thể cho khoảng cách L2 lớn, dẫn đến đánh giá sai là "không liên quan".

3. **Dot Product bị lệch bởi magnitude.** Vector có norm lớn dễ cho dot product cao dù không thực sự tương đồng về hướng, gây thiên lệch kết quả. (Chỉ khi vector đã được chuẩn hóa về norm = 1 thì cosine và dot product tương đương.)

→ Với embedding văn bản, **Cosine** cho kết quả ổn định và đúng ngữ nghĩa nhất, nên là lựa chọn mặc định (`distance-type: COSINE`).

## Nộp bài
- Mã nguồn `RAGRetrievalService` (trong `src/main/java/.../service`).
- Bài phân tích 3 phép đo (mục trên).
- Đẩy project lên GitHub, nộp link repo riêng.
- Dán log console chứng minh chặn thành công câu hỏi ngoài lề (không gọi LLM).
