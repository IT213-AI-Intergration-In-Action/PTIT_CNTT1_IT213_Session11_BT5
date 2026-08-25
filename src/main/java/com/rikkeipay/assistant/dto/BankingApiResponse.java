package com.rikkeipay.assistant.dto;

public record BankingApiResponse(
        TransactionDetails result,
        String traceId,
        long latencyMs,
        String cost,
        String modelUsed
) {}
