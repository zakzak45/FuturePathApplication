package com.futurepath.service;

import com.futurepath.entity.User;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class AccessControlService {

    public void requireAdmin(AuthenticatedUser actor) {
        if (actor != null && actor.role() == User.UserRole.ADMIN) {
            return;
        }
        throw new AccountAccessException("Only FuturePath staff can access all student documents.");
    }

    public void requireStudentOwnerOrAdmin(Long studentId, AuthenticatedUser actor) {
        if (actor == null) {
            throw new AccountAccessException("Sign in to access this student profile.");
        }
        if (actor.role() == User.UserRole.ADMIN
                || (actor.role() == User.UserRole.STUDENT && Objects.equals(actor.studentId(), studentId))) {
            return;
        }
        throw new AccountAccessException("You do not have access to this student profile.");
    }

    public void requireStudentOwner(Long studentId, AuthenticatedUser actor) {
        requireStudentOwner(studentId, actor,
                "You can only upload documents to your own student profile.");
    }

    public void requireStudentRequestOwner(Long studentId, AuthenticatedUser actor) {
        requireStudentOwner(studentId, actor,
                "You can only submit requests for your own student profile.");
    }

    private void requireStudentOwner(Long studentId, AuthenticatedUser actor, String message) {
        if (actor != null && actor.role() == User.UserRole.STUDENT && Objects.equals(actor.studentId(), studentId)) {
            return;
        }
        throw new AccountAccessException(message);
    }
}
