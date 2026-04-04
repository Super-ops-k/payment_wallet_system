package com.wallet.wallet.controller;

import com.wallet.wallet.entity.*;
import com.wallet.wallet.dto.*;
import com.wallet.wallet.service.WalletService;
import jakarta.validation.Valid; // Added
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    @Autowired
    private WalletService walletService;

    @PostMapping("/add-money")
    public Wallet addMoney(@Valid @RequestBody WalletRequest request) {
        return walletService.addMoney(request.getUserId(), request.getAmount());
    }

    @PostMapping("/transfer")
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
}