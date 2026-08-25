# Phân Tích Kỹ Thuật: Hệ Thống Banking AI Agent Tự Phục Hồi (Self-Healing) & Giám Sát Chi Phí

Bài 5 là trái tim của hệ thống, nơi lắp ghép toàn bộ các mảnh ghép kỹ thuật từ Bài 2, 3, 4 lại thành một kiến trúc **Enterprise-Grade** (Cấp độ doanh nghiệp) hoàn chỉnh. Kiến trúc này biến một ứng dụng AI đơn giản thành một hệ thống có khả năng chịu lỗi (Fault Tolerance) xuất sắc và giám sát viễn trắc toàn diện.

## 1. Sơ Đồ Luồng Request Vòng Đời Trọn Vẹn (ASCII Diagram)

```text
  [Client (Mobile App/Web)]
         │ POST /api/v1/banking/process
         │ (Body: "Chuyển 500k cho A...")
         ▼
 ┌───────────────────────────────────────────────┐
 │ 1. Tầng Filter (MDC & Tracing) - [BÀI 3]      │
 │  - Trích xuất TraceId từ Header (OTel)        │
 │  - Gắn vào SLF4J MDC (ThreadLocal) an toàn    │
 └───────────────────────┬───────────────────────┘
                         │
 ┌───────────────────────▼───────────────────────┐
 │ 2. Tầng Quản Lý Cấu Hình (Prompt) - [BÀI 4]   │
 │  - Gọi PromptRegistryService lấy Prompt       │
 │  - Hit Cache (0ms) hoặc Remote Fetch (Langfuse│
 │  - Compile {{variables}} thành Prompt chuẩn   │
 └───────────────────────┬───────────────────────┘
                         │
 ┌───────────────────────▼───────────────────────┐
 │ 3. Tầng Xử Lý AI Agent (Failover) - [BÀI 5]   │
 │                                               │
 │   ▶ [Lần 1..3] Gọi Cloud LLM (Gemini-2.5)     │
 │       ├── Thành công ───────┐                 │
 │       └── Thất bại (429/503)┘                 │
 │            │ Retry tối đa 3 lần               │
 │            ▼                                  │
 │   ▶ Kích hoạt FAILOVER (Tự phục hồi)          │
 │       └── Gọi Local LLM (Ollama - Qwen2.5/L3) │
 └───────────────────────┬───────────────────────┘
                         │
 ┌───────────────────────▼───────────────────────┐
 │ 4. Tầng Kế Toán & Viễn Trắc - [BÀI 2]         │
 │  - Đếm Tokens In/Out, nhân với BigDecimal     │
 │  - Gắn nhãn (setAttribute) Cost, Model, Tokens│
 │    vào Span Context hiện tại của OTel         │
 └───────────────────────┬───────────────────────┘
                         │
                  [HTTP 200 OK] 
            (BankingApiResponse DTO)
                         ▼
                  [Trả về Client]
```

## 2. Thuyết Minh Kiến Trúc Giải Pháp

### Giám Sát Xuyên Suốt (End-to-End Observability)
Nhờ kiến trúc MDC Filter đã làm ở Bài 3, mọi dòng log sinh ra từ lúc Request vừa tới Controller cho đến tận khi AI Agent chạy xong đều được đóng dấu chung một `trace_id`. 
Hơn thế nữa, kết hợp với OpenTelemetry `Span.setAttribute()` và bộ tính toán `LlmCostCalculator` (Bài 2), ta đẩy ngược toàn bộ dữ liệu (Input Token, Output Token, Model, Tổng Chi Phí) lên hệ thống Langfuse/OTel.
-> Kỹ sư Tài chính và DevOps có một bức tranh viễn trắc hoàn hảo 100% về độ ngốn chi phí và hiệu năng của từng truy vấn.

### Giảm Độ Trễ (Low Latency)
Bằng cách thiết lập In-Memory Cache cho System Prompt (Bài 4), hệ thống triệt tiêu được khoảng thời gian trễ do mạng. LLM Agent có thể lập tức có ngay Prompt để bắt đầu làm việc.

### Khả Năng Tự Phục Hồi (Self-Healing / Failover)
Trong lõi hệ thống ngân hàng, **Downtime là kẻ thù số 1**. Các nhà cung cấp Cloud LLM (Gemini, OpenAI, Anthropic) dù lớn đến mấy cũng luôn có rủi ro bị giới hạn băng thông (Rate Limit HTTP 429) hoặc sập toàn cầu (503 Service Unavailable).
- **Cơ chế Retry (3 Lần):** Hấp thụ các cú sốc mạng ngắn hạn (Network glitches).
- **Cơ chế Fail-over to Local:** Nếu đám mây sụp đổ hoàn toàn, AI Agent tự động chuyển hướng giao dịch sang **Local LLM** (Ollama chạy trực tiếp trên Server nội bộ của ngân hàng). Mặc dù Local LLM có thể chậm hơn hoặc kém thông minh hơn đôi chút, nhưng nó cứu sống toàn bộ giao dịch, giữ cho tỷ lệ đáp ứng của ứng dụng (SLA) luôn đạt mức 99.99%. Trải nghiệm khách hàng hoàn toàn không bị gián đoạn.
