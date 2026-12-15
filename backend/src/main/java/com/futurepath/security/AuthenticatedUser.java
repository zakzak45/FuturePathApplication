package com.futurepath.security;

import com.futurepath.entity.User;

public record AuthenticatedUser(Long userId, String email, User.UserRole role, Long studentId) {}
