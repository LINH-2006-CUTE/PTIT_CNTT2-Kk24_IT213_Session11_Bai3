# Phân tích kỹ thuật: Cơ chế ThreadLocal của MDC và rủi ro rò rỉ bộ nhớ

## 1. Cơ chế hoạt động của SLF4J MDC (Mapped Diagnostic Context)
* **Khái niệm:** MDC là một cơ chế lưu trữ dữ liệu dạng khóa-giá trị (key-value) gắn liền với luồng thực thi hiện tại (current thread). Khi bạn gọi `MDC.put("trace_id", traceId)`, giá trị `trace_id` sẽ được lưu trong một cấu trúc dữ liệu nền tảng sử dụng `ThreadLocal`.
* **Tích hợp với OpenTelemetry:** Khi một request HTTP đi vào hệ thống, OpenTelemetry tự động khởi tạo một `Span` chứa một mã định danh duy nhất gọi là `TraceId`. Đoạn code trong `TraceMdcFilter` trích xuất `TraceId` này từ ngữ cảnh hiện tại (`Span.current().getSpanContext().getTraceId()`) rồi đưa vào MDC để hệ thống logging tự động nhãn dán vào mọi câu log in ra console hoặc file.

## 2. Rủi ro rò rỉ bộ nhớ (Memory Leak) và sai lệch log khi tái sử dụng Thread trong Thread Pool
* **Vấn đề trong môi trường Server (Tomcat Worker Threads):** Các ứng dụng Spring Boot sử dụng Web Server (như Tomcat) duy trì một **Thread Pool** (hồ chứa luồng). Khi xử lý xong một request, luồng (thread) đó không bị hủy đi mà được trả về hồ chứa để tái sử dụng cho request của người dùng tiếp theo.
* **Nguy cơ rò rỉ & Nhiễm chéo dữ liệu:**
    * Nếu request trước đó đặt giá trị vào MDC nhưng quên xóa (`MDC.clear()`), giá trị `trace_id` cũ vẫn còn tồn tại trên luồng đó.
    * Khi luồng này được gán cho một request mới của người dùng khác, request mới sẽ bị dính `trace_id` cũ (dẫn đến sai lệch log truy vết) hoặc giữ lại tham chiếu làm bộ nhớ không được thu gom, gây rò rỉ bộ nhớ (`Memory Leak`).
* **Giải pháp bắt buộc:** Luôn luôn sử dụng khối lệnh `try-finally` và gọi `MDC.clear()` bên trong khối `finally` để đảm bảo dù request thành công hay xảy ra ngoại lệ (exception), dữ liệu MDC của luồng đó cũng được dọn dẹp sạch sẽ trước khi trả luồng về lại hồ chứa.

# Minh chứng thực tế: Kiểm thử Log Tracing với SLF4J MDC
## 1. Đoạn Log Console thực tế của Spring Boot

```text
2026-08-25 23:01:10.123 [http-nio-8080-exec-1] INFO  [4bf92f3577b34da6a3ce929d0e0e4736] ra.demo.controller.ChatController - Bắt đầu nhận request chat từ người dùng, conversationId: c-001
2026-08-25 23:01:10.150 [http-nio-8080-exec-1] INFO  [4bf92f3577b34da6a3ce929d0e0e4736] ra.demo.service.CalculateInvoiceService - Đang thực hiện tính toán đơn hàng qua các tool AI...
2026-08-25 23:01:10.480 [http-nio-8080-exec-1] INFO  [4bf92f3577b34da6a3ce929d0e0e4736] ra.demo.controller.ChatController - Hoàn thành xử lý request chat thành công