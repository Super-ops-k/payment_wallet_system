package com.wallet.wallet.controller;

import com.wallet.wallet.entity.*;
import com.wallet.wallet.dto.*;
import com.wallet.wallet.service.WalletService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private static final Logger logger = LoggerFactory.getLogger(WalletController.class);

    @Autowired
    private WalletService walletService;

    @GetMapping("/{userId}")
    public Wallet getWallet(@PathVariable Long userId) {
        return walletService.getWallet(userId);
    }

    @PostMapping("/add-money")
    public Wallet addMoney(@Valid @RequestBody WalletRequest request) {
        return walletService.addMoney(request.getUserId(), request.getAmount());
    }

    // --- SDE-2 Upgrade: Resilience & Fault Tolerance ---
    @PostMapping("/transfer")
    @RateLimiter(name = "walletTransfer", fallbackMethod = "transferRateLimitFallback")
    @CircuitBreaker(name = "walletTransfer", fallbackMethod = "transferCircuitBreakerFallback")
    public String transferMoney(@Valid @RequestBody TransferRequest request) {
        return walletService.transferMoney(request);
    }

    @GetMapping("/history/{userId}")
    public Page<Transaction> getHistory(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return walletService.getTransactionHistory(userId, page, size);
    }

    // ==========================================
    //          FALLBACK METHODS
    // ==========================================

    /**
     * Fallback for Rate Limiter: Triggered when a user sends too many requests.
     * Throws a 429 TOO MANY REQUESTS status.
     */
    public String transferRateLimitFallback(TransferRequest request, RequestNotPermitted ex) {
        logger.warn("🛑 Rate limit exceeded for transfer request from Sender ID: {}", request.getSenderId());
        
        // We use ResponseStatusException to return the correct HTTP code without changing your method signature
        throw new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS, 
                "Too many transfer requests detected. Please wait a moment and try again."
        );
    }

    /**
     * Fallback for Circuit Breaker: Triggered when the database or Kafka is down.
     * Throws a 503 SERVICE UNAVAILABLE status instead of crashing the server.
     */
    public String transferCircuitBreakerFallback(TransferRequest request, Exception ex) {
        logger.error("🔌 Circuit breaker triggered for transfer request from Sender ID: {}. Reason: {}", 
                request.getSenderId(), ex.getMessage());
        
        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, 
                "The transfer service is temporarily experiencing high load or downtime. Please try again later."
        );
    }
}