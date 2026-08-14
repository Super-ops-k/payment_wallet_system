package com.wallet.user.controller;

import com.wallet.user.entity.User;
import com.wallet.user.service.UserService;

import com.wallet.user.dto.LoginRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    // We talk to the Service, not the Repo!
    @Autowired
    private UserService userService;

    @PostMapping("/register")
    public User registerUser(@RequestBody User user) {
        // The Service will handle the BCrypt encryption
        return userService.registerUser(user);
    }
    @PostMapping("/login")
    public User login(@RequestBody LoginRequest loginRequest) {
        return userService.loginUser(loginRequest.getUsername(), loginRequest.getPassword());
    }
}