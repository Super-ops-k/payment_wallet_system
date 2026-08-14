package com.wallet.wallet.service;

import com.wallet.wallet.entity.*;
import com.wallet.wallet.repository.*;
import com.wallet.wallet.dto.TransferRequest;
import com.wallet.wallet.exception.WalletException;
import lombok.extern.slf4j.Slf4j; // Added
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j // SDE-2: Enables logging
@Service
public class WalletServiceImpl implements WalletService {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Override
    public Wallet getWallet(Long userId) {
        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException("Wallet not found for ID: " + userId));
    }

    @Override
    @Transactional
    public Wallet addMoney(Long userId, BigDecimal amount) {
        log.info("Attempting to add ₹{} to User ID: {}", amount, userId);
        
        Wallet wallet = walletRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new WalletException("Wallet not found for ID: " + userId));

        wallet.setBalance(wallet.getBalance().add(amount));
        
        transactionRepository.save(Transaction.builder()
                .receiverId(userId).amount(amount).type("ADD_MONEY")
                .status(TransactionStatus.SUCCESS).timestamp(LocalDateTime.now()).build());

        log.info("Successfully added funds. New balance for {}: ₹{}", userId, wallet.getBalance());
        return walletRepository.save(wallet);
    }

    @Override
    @Transactional
    public String transferMoney(TransferRequest request) {
        log.info("Transfer initiated: {} -> {} for amount ₹{}", 
                 request.getSenderId(), request.getReceiverId(), request.getAmount());

        // 1. Idempotency Check
        Optional<Transaction> existingTxn = transactionRepository
                .findByIdempotencyKey(request.getIdempotencyKey());
        
        if (existingTxn.isPresent()) {
            log.warn("Duplicate request detected for key: {}", request.getIdempotencyKey());
            return "DUPLICATE_REQUEST: TXN_" + existingTxn.get().getId() + " already processed.";
        }

        // 2. Pessimistic Locking & Validation
        Wallet sender = walletRepository.findByUserIdWithLock(request.getSenderId())
                .orElseThrow(() -> new WalletException("Sender wallet not found"));
        Wallet receiver = walletRepository.findByUserIdWithLock(request.getReceiverId())
                .orElseThrow(() -> new WalletException("Receiver wallet not found"));

        if (sender.getBalance().compareTo(request.getAmount()) < 0) {
            log.error("Transfer failed: User {} has insufficient funds.", request.getSenderId());
            throw new WalletException("Insufficient balance! Required: " + request.getAmount());
        }

        // 3. Update & Audit
        sender.setBalance(sender.getBalance().subtract(request.getAmount()));
        receiver.setBalance(receiver.getBalance().add(request.getAmount()));
        
        walletRepository.save(sender);
        walletRepository.save(receiver);

        Transaction txn = transactionRepository.save(Transaction.builder()
                .senderId(request.getSenderId()).receiverId(request.getReceiverId())
                .amount(request.getAmount()).idempotencyKey(request.getIdempotencyKey())
                .type("TRANSFER").status(TransactionStatus.SUCCESS).timestamp(LocalDateTime.now()).build());

        log.info("Transfer successful! Transaction ID: {}", txn.getId());
        return "TXN_SUCCESS ID: " + txn.getId();
    }

    @Override
    public Page<Transaction> getTransactionHistory(Long userId, int page, int size) {
        log.info("Fetching transaction history for user {} [Page: {}, Size: {}]", userId, page, size);
        return transactionRepository.findBySenderIdOrReceiverIdOrderByTimestampDesc(
                userId, userId, PageRequest.of(page, size));
    }
}