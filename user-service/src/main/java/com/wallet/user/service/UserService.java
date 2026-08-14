package com.wallet.user.service;

import com.wallet.user.entity.User;

public interface UserService {
    User registerUser(User user);
    User loginUser(String username, String password);
    void deleteUser(Long userId);
}