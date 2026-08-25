package com.rikkeipay.assistant.dto;

public record BankingTransferRequest(
        String message,
        String userId,
        String department
) {}
