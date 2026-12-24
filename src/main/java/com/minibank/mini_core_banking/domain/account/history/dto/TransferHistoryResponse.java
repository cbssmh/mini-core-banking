package com.minibank.mini_core_banking.domain.account.history.dto;

import com.minibank.mini_core_banking.domain.account.history.TransferHistory;
import com.minibank.mini_core_banking.domain.account.history.TransferStatus;

import java.time.LocalDateTime;

/** Public view of a transfer. The idempotency key is deliberately left out. */
public record TransferHistoryResponse(
        Long id,
        Long fromAccountId,
        Long toAccountId,
        Long amount,
        TransferStatus status,
        String requestId,
        String errorCode,
        String failureReason,
        LocalDateTime transferredAt,
        LocalDateTime completedAt
) {
    public static TransferHistoryResponse from(TransferHistory history) {
        return new TransferHistoryResponse(
                history.getId(),
                history.getFromAccountId(),
                history.getToAccountId(),
                history.getAmount(),
                history.getStatus(),
                history.getRequestId(),
                history.getErrorCode(),
                history.getFailureReason(),
                history.getTransferredAt(),
                history.getCompletedAt()
        );
    }
}
