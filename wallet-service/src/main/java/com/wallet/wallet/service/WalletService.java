package com.wallet.wallet.service;

import com.wallet.wallet.entity.Wallet;
import com.wallet.wallet.entity.Transaction;
import com.wallet.wallet.dto.TransferRequest;
import org.springframework.data.domain.Page;
import java.math.BigDecimal;

public interface WalletService {
    Wallet getWallet(Long userId);

    Wallet addMoney(Long userId, BigDecimal amount);
    
    // SDE-2: Accepts a DTO for scalability and idempotency
    String transferMoney(TransferRequest request);

    // SDE-2: Returns a Page instead of a List to prevent OOM errors
    Page<Transaction> getTransactionHistory(Long userId, int page, int size);
}