package com.rikkeipay.assistant.controller;

import com.rikkeipay.assistant.dto.BankingApiResponse;
import com.rikkeipay.assistant.dto.BankingTransferRequest;
import com.rikkeipay.assistant.service.BankingAgentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/banking")
public class BankingAgentController {

    private static final Logger log = LoggerFactory.getLogger(BankingAgentController.class);
    private final BankingAgentService bankingAgentService;

    public BankingAgentController(BankingAgentService bankingAgentService) {
        this.bankingAgentService = bankingAgentService;
    }

    @PostMapping("/process")
    public ResponseEntity<BankingApiResponse> processBankingTransaction(@RequestBody BankingTransferRequest request) {
        long startTime = System.currentTimeMillis();

        // 1. Tự động lấy nhãn trace_id đã được MDC Filter (Bài 3) gán vào context
        String traceId = MDC.get("trace_id");
        if (traceId == null) {
            traceId = "mock-trace-" + System.currentTimeMillis();
        }
        
        log.info("Nhận yêu cầu bóc tách chuyển khoản: \"{}\"", request.message());

        // 2. Xử lý giao dịch qua AI Agent (Bao gồm Retry, Failover, tính Cost từ Bài 2, 4)
        BankingAgentService.AgentExecutionResult agentResult = bankingAgentService.processTransfer(request);

        long latencyMs = System.currentTimeMillis() - startTime;

        // 3. Đóng gói kết quả trả về
        BankingApiResponse response = new BankingApiResponse(
                agentResult.details(),
                traceId,
                latencyMs,
                agentResult.cost(),
                agentResult.modelUsed()
        );

        log.info("Trả về kết quả giao dịch. HTTP 200 OK. Latency: {}ms", latencyMs);
        return ResponseEntity.ok(response);
    }
}
