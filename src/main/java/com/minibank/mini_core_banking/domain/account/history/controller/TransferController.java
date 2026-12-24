package com.minibank.mini_core_banking.domain.account.history.controller;

import com.minibank.mini_core_banking.domain.account.history.TransferHistory;
import com.minibank.mini_core_banking.domain.account.history.dto.TransferHistoryResponse;
import com.minibank.mini_core_banking.domain.account.service.TransferHistoryQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TransferController {

    private final TransferHistoryQueryService transferHistoryQueryService;

    @GetMapping("/transfers")
    public List<TransferHistoryResponse> getTransfers() {
        return toResponses(transferHistoryQueryService.getTransfers());
    }

    @GetMapping("/transfers/account/{accountId}")
    public List<TransferHistoryResponse> getTransfersByAccount(@PathVariable Long accountId) {
        return toResponses(transferHistoryQueryService.getTransfersByAccount(accountId));
    }

    @GetMapping("/transfers/reconciliation/failed")
    public List<TransferHistoryResponse> getFailedTransfersForReconciliation() {
        return toResponses(transferHistoryQueryService.getFailedTransfersForReconciliation());
    }

    private List<TransferHistoryResponse> toResponses(List<TransferHistory> histories) {
        return histories.stream().map(TransferHistoryResponse::from).toList();
    }
}
